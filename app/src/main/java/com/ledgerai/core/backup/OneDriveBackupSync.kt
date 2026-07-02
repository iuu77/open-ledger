package com.ledgerai.core.backup

import android.app.Activity
import android.content.Context
import com.ledgerai.BuildConfig
import com.ledgerai.R
import com.microsoft.identity.client.AuthenticationCallback
import com.microsoft.identity.client.IAccount
import com.microsoft.identity.client.IAuthenticationResult
import com.microsoft.identity.client.IPublicClientApplication
import com.microsoft.identity.client.ISingleAccountPublicClientApplication
import com.microsoft.identity.client.PublicClientApplication
import com.microsoft.identity.client.SilentAuthenticationCallback
import com.microsoft.identity.client.exception.MsalException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume

data class OneDriveSyncConfig(
    val clientId: String = BuildConfig.ONEDRIVE_CLIENT_ID,
    val currentBackupFileName: String = BackupFileStore.CURRENT_FILE_NAME,
    val backupFolderName: String = "backups",
    val scopes: List<String> = listOf(
        "User.Read",
        "Files.ReadWrite.AppFolder",
        "offline_access",
    ),
) {
    val configured: Boolean = clientId.isNotBlank()
    val currentBackupPath: String = "LedgerAI/$currentBackupFileName"
    val backupHistoryPath: String = "LedgerAI/$backupFolderName/"
}

data class OneDriveSyncState(
    val configured: Boolean,
    val signedIn: Boolean = false,
    val canUpload: Boolean = false,
    val canDownload: Boolean = false,
    val currentBackupPath: String,
    val scopes: List<String>,
    val accountName: String? = null,
    val lastSyncedAtMillis: Long? = null,
    val message: String,
)

class OneDriveBackupSync(
    private val context: Context,
    private val config: OneDriveSyncConfig = OneDriveSyncConfig(),
) {
    private var application: ISingleAccountPublicClientApplication? = null
    private var account: IAccount? = null
    private var lastSyncedAtMillis: Long? = null

    fun state(): OneDriveSyncState {
        val current = account
        return when {
            !config.configured -> OneDriveSyncState(
                configured = false,
                currentBackupPath = config.currentBackupPath,
                scopes = config.scopes,
                message = "未配置 Microsoft clientId。",
            )
            current == null -> OneDriveSyncState(
                configured = true,
                signedIn = false,
                currentBackupPath = config.currentBackupPath,
                scopes = config.scopes,
                message = "OneDrive 已配置，登录后可上传/下载明文 JSON 备份。",
            )
            else -> OneDriveSyncState(
                configured = true,
                signedIn = true,
                canUpload = true,
                canDownload = true,
                currentBackupPath = config.currentBackupPath,
                scopes = config.scopes,
                accountName = current.username,
                lastSyncedAtMillis = lastSyncedAtMillis,
                message = "已登录 OneDrive：${current.username.orEmpty()}",
            )
        }
    }

    suspend fun refreshState(): OneDriveSyncState {
        if (!config.configured) return state()
        runCatching { loadAccount() }
        return state()
    }

    suspend fun signIn(activity: Activity): OneDriveSyncState {
        require(config.configured) { "OneDrive clientId 尚未配置" }
        val app = getApplication()
        val result = suspendCancellableCoroutine<Result<IAuthenticationResult>> { continuation ->
            app.signIn(
                activity,
                null,
                config.scopes.toTypedArray(),
                object : AuthenticationCallback {
                    override fun onSuccess(authenticationResult: IAuthenticationResult) {
                        continuation.resume(Result.success(authenticationResult))
                    }

                    override fun onError(exception: MsalException) {
                        continuation.resume(Result.failure(exception))
                    }

                    override fun onCancel() {
                        continuation.resume(Result.failure(CancellationException("已取消 OneDrive 登录")))
                    }
                },
            )
        }.getOrThrow()
        account = result.account
        return state()
    }

    suspend fun signOut(): OneDriveSyncState {
        getApplication().signOutSuspend()
        account = null
        return state()
    }

    suspend fun uploadCurrentBackup(json: String): OneDriveSyncState {
        val token = acquireToken()
        val escapedName = config.currentBackupFileName.encodeGraphPathSegment()
        val url = "https://graph.microsoft.com/v1.0/me/drive/special/approot:/$escapedName:/content"
        putText(url, token, json)
        lastSyncedAtMillis = System.currentTimeMillis()
        return state().copy(message = "已上传到 OneDrive：${config.currentBackupPath}")
    }

    suspend fun downloadCurrentBackup(): String {
        val token = acquireToken()
        val escapedName = config.currentBackupFileName.encodeGraphPathSegment()
        val url = "https://graph.microsoft.com/v1.0/me/drive/special/approot:/$escapedName:/content"
        return getText(url, token).also {
            lastSyncedAtMillis = System.currentTimeMillis()
        }
    }

    private suspend fun acquireToken(): String {
        require(config.configured) { "OneDrive clientId 尚未配置" }
        val current = loadAccount() ?: error("请先登录 OneDrive")
        val app = getApplication()
        val result = suspendCancellableCoroutine<Result<IAuthenticationResult>> { continuation ->
            app.acquireTokenSilentAsync(
                config.scopes.toTypedArray(),
                current.authority,
                object : SilentAuthenticationCallback {
                    override fun onSuccess(authenticationResult: IAuthenticationResult) {
                        continuation.resume(Result.success(authenticationResult))
                    }

                    override fun onError(exception: MsalException) {
                        continuation.resume(Result.failure(exception))
                    }
                },
            )
        }.getOrThrow()
        account = result.account
        return result.accessToken
    }

    private suspend fun loadAccount(): IAccount? {
        val app = getApplication()
        val result = suspendCancellableCoroutine<Result<IAccount?>> { continuation ->
            app.getCurrentAccountAsync(object : ISingleAccountPublicClientApplication.CurrentAccountCallback {
                override fun onAccountLoaded(activeAccount: IAccount?) {
                    continuation.resume(Result.success(activeAccount))
                }

                override fun onAccountChanged(priorAccount: IAccount?, currentAccount: IAccount?) {
                    account = currentAccount
                }

                override fun onError(exception: MsalException) {
                    continuation.resume(Result.failure(exception))
                }
            })
        }.getOrThrow()
        account = result
        return result
    }

    private suspend fun getApplication(): ISingleAccountPublicClientApplication {
        application?.let { return it }
        val created = suspendCancellableCoroutine<Result<ISingleAccountPublicClientApplication>> { continuation ->
            PublicClientApplication.createSingleAccountPublicClientApplication(
                context,
                R.raw.msal_auth_config,
                object : IPublicClientApplication.ISingleAccountApplicationCreatedListener {
                    override fun onCreated(application: ISingleAccountPublicClientApplication) {
                        continuation.resume(Result.success(application))
                    }

                    override fun onError(exception: MsalException) {
                        continuation.resume(Result.failure(exception))
                    }
                },
            )
        }.getOrThrow()
        application = created
        return created
    }

    private suspend fun ISingleAccountPublicClientApplication.signOutSuspend() {
        suspendCancellableCoroutine<Result<Unit>> { continuation ->
            signOut(object : ISingleAccountPublicClientApplication.SignOutCallback {
                override fun onSignOut() {
                    continuation.resume(Result.success(Unit))
                }

                override fun onError(exception: MsalException) {
                    continuation.resume(Result.failure(exception))
                }
            })
        }.getOrThrow()
    }

    private suspend fun putText(url: String, token: String, body: String) = withContext(Dispatchers.IO) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "PUT"
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            doOutput = true
        }
        OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { it.write(body) }
        val code = connection.responseCode
        if (code !in 200..299) {
            error("OneDrive 上传失败：HTTP $code ${connection.errorStream?.readBytes()?.toString(Charsets.UTF_8).orEmpty()}")
        }
        connection.disconnect()
    }

    private suspend fun getText(url: String, token: String): String = withContext(Dispatchers.IO) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Authorization", "Bearer $token")
        }
        val code = connection.responseCode
        if (code !in 200..299) {
            error("OneDrive 下载失败：HTTP $code ${connection.errorStream?.readBytes()?.toString(Charsets.UTF_8).orEmpty()}")
        }
        connection.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
            .also { connection.disconnect() }
    }

    private fun String.encodeGraphPathSegment(): String =
        split('/').joinToString("/") { segment ->
            java.net.URLEncoder.encode(segment, Charsets.UTF_8.name()).replace("+", "%20")
        }
}

private class CancellationException(message: String) : RuntimeException(message)
