package com.ledgerai.core.backup

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.Base64
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

private val Context.webDavDataStore by preferencesDataStore(name = "ledger_webdav")

data class WebDavConfig(
    val baseUrl: String = JIANGUOYUN_DAV_URL,
    val username: String = "",
    val password: String = "",
    val remoteDir: String = "/LedgerAI/",
    val autoBackup: Boolean = true,
) {
    val configured: Boolean = baseUrl.isNotBlank() && username.isNotBlank() && password.isNotBlank()
    val normalizedDir: String = remoteDir.trim().ifBlank { "/LedgerAI/" }.let {
        "/" + it.trim('/').plus("/")
    }
    val currentBackupPath: String = normalizedDir + BackupFileStore.CURRENT_FILE_NAME
}

data class WebDavSyncConflict(
    val hasConflict: Boolean = false,
    val localModifiedAt: Long? = null,
    val remoteModifiedAt: Long? = null,
    val localJson: String? = null,
    val remoteJson: String? = null,
    val localSummary: String = "",
    val remoteSummary: String = "",
)

data class WebDavSyncState(
    val configured: Boolean = false,
    val canUpload: Boolean = false,
    val canDownload: Boolean = false,
    val baseUrl: String = JIANGUOYUN_DAV_URL,
    val username: String = "",
    val remoteDir: String = "/LedgerAI/",
    val autoBackup: Boolean = true,
    val currentBackupPath: String = "/LedgerAI/${BackupFileStore.CURRENT_FILE_NAME}",
    val lastSyncedAtMillis: Long? = null,
    val conflict: WebDavSyncConflict = WebDavSyncConflict(),
    val message: String = "填写账号和应用密码后可同步。",
)

class WebDavPreferences(private val context: Context) {
    private val baseUrlKey = stringPreferencesKey("base_url")
    private val usernameKey = stringPreferencesKey("username")
    private val passwordKey = stringPreferencesKey("password")
    private val remoteDirKey = stringPreferencesKey("remote_dir")
    private val autoBackupKey = booleanPreferencesKey("auto_backup")

    val config: Flow<WebDavConfig> = context.webDavDataStore.data.map { prefs ->
        WebDavConfig(
            baseUrl = prefs[baseUrlKey] ?: JIANGUOYUN_DAV_URL,
            username = prefs[usernameKey].orEmpty(),
            password = prefs[passwordKey].orEmpty(),
            remoteDir = prefs[remoteDirKey] ?: "/LedgerAI/",
            autoBackup = prefs[autoBackupKey] ?: true,
        )
    }

    suspend fun configOnce(): WebDavConfig = config.first()

    suspend fun save(config: WebDavConfig) {
        context.webDavDataStore.edit { prefs ->
            prefs[baseUrlKey] = config.baseUrl.trim()
            prefs[usernameKey] = config.username.trim()
            prefs[passwordKey] = config.password
            prefs[remoteDirKey] = config.normalizedDir
            prefs[autoBackupKey] = config.autoBackup
        }
    }

    suspend fun clear() {
        context.webDavDataStore.edit { it.clear() }
    }
}

const val JIANGUOYUN_DAV_URL = "https://dav.jianguoyun.com/dav/"

class WebDavBackupSync(
    private val preferences: WebDavPreferences,
) {
    private val client: OkHttpClient by lazy(LazyThreadSafetyMode.NONE) {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }
    private var lastSyncedAtMillis: Long? = null

    suspend fun state(): WebDavSyncState {
        val config = preferences.configOnce()
        return config.toState()
    }

    suspend fun saveConfig(config: WebDavConfig): WebDavSyncState {
        preferences.save(config)
        return state().copy(message = if (config.configured) "坚果云配置已保存。" else "还需要填写用户名和应用密码。")
    }

    suspend fun setAutoBackup(enabled: Boolean): WebDavSyncState {
        val config = preferences.configOnce().copy(autoBackup = enabled)
        preferences.save(config)
        return state().copy(message = if (enabled) "坚果云自动备份已开启。" else "坚果云自动备份已关闭。")
    }

    suspend fun clearConfig(): WebDavSyncState {
        preferences.clear()
        lastSyncedAtMillis = null
        return state().copy(message = "已清空账号，保留坚果云默认地址。")
    }

    suspend fun testConnection(): WebDavSyncState {
        val config = requireConfig()
        return testConnection(config)
    }

    suspend fun testConnection(config: WebDavConfig): WebDavSyncState {
        require(config.configured) { "请先填写坚果云用户名和应用密码" }
        ensureDirectory(config)
        propfind(config, config.normalizedDir)
        return config.toState("坚果云连接正常。")
    }

    suspend fun uploadCurrentBackup(json: String): WebDavSyncState {
        val config = requireConfig()
        return uploadCurrentBackup(config, json)
    }

    suspend fun uploadCurrentBackup(config: WebDavConfig, json: String): WebDavSyncState {
        require(config.configured) { "请先填写坚果云用户名和应用密码" }
        ensureDirectory(config)
        backupRemoteCurrentIfExists(config)
        putText(config, config.currentBackupPath, json)
        lastSyncedAtMillis = System.currentTimeMillis()
        return config.toState("已上传到坚果云：${config.currentBackupPath}")
    }

    suspend fun downloadCurrentBackup(): String {
        val config = requireConfig()
        return getText(config, config.currentBackupPath).also {
            lastSyncedAtMillis = System.currentTimeMillis()
        }
    }

    /**
     * 检测本地与云端是否存在冲突。
     * 比较两地备份的 schemaVersion + 导出时间戳，不同则存在冲突。
     */
    suspend fun detectConflict(localJson: String?): WebDavSyncConflict {
        if (localJson == null) return WebDavSyncConflict()
        val config = requireConfig()
        val remoteJson = runCatching { getText(config, config.currentBackupPath) }.getOrNull()
        if (remoteJson == null) return WebDavSyncConflict()

        val localBackup = runCatching { LedgerBackupJson.decode(localJson) }.getOrNull()
        val remoteBackup = runCatching { LedgerBackupJson.decode(remoteJson) }.getOrNull()
        if (localBackup == null || remoteBackup == null) return WebDavSyncConflict()

        val localMod = localBackup.exportedAtMillis
        val remoteMod = remoteBackup.exportedAtMillis

        // 相同则无冲突
        if (localMod == remoteMod) return WebDavSyncConflict()

        return WebDavSyncConflict(
            hasConflict = true,
            localModifiedAt = localMod,
            remoteModifiedAt = remoteMod,
            localJson = localJson,
            remoteJson = remoteJson,
            localSummary = "本地: ${localBackup.transactions.size}笔账单, ${localBackup.categories.size}个分类",
            remoteSummary = "云端: ${remoteBackup.transactions.size}笔账单, ${remoteBackup.categories.size}个分类",
        )
    }

    private suspend fun requireConfig(): WebDavConfig =
        preferences.configOnce().also { require(it.configured) { "请先填写坚果云用户名和应用密码" } }

    private fun WebDavConfig.toState(message: String? = null): WebDavSyncState =
        WebDavSyncState(
            configured = configured,
            canUpload = configured,
            canDownload = configured,
            baseUrl = baseUrl,
            username = username,
            remoteDir = normalizedDir,
            autoBackup = autoBackup,
            currentBackupPath = currentBackupPath,
            lastSyncedAtMillis = lastSyncedAtMillis,
            message = message ?: if (configured) "坚果云已配置。" else "填写账号和应用密码后可同步。",
        )

    private suspend fun ensureDirectory(config: WebDavConfig) {
        val parts = config.normalizedDir.trim('/').split('/').filter { it.isNotBlank() }
        var path = "/"
        for (part in parts) {
            path += "$part/"
            mkcol(config, path)
        }
    }

    private suspend fun backupRemoteCurrentIfExists(config: WebDavConfig) {
        val oldJson = runCatching { getText(config, config.currentBackupPath) }.getOrNull() ?: return
        val backupDir = config.normalizedDir + "backups/"
        runCatching { ensureDirectory(config.copy(remoteDir = backupDir)) }
        val fileName = "ledgerai-cloud-before-${backupNameFormatter.format(Instant.now())}.ledgerai.json"
        runCatching { putText(config, backupDir + fileName, oldJson) }
    }

    private suspend fun propfind(config: WebDavConfig, path: String) =
        request(config, "PROPFIND", path, allowCodes = setOf(200, 207, 301, 302), headers = mapOf("Depth" to "0"))

    private suspend fun mkcol(config: WebDavConfig, path: String) {
        val code = request(config, "MKCOL", path, allowCodes = setOf(200, 201, 204, 301, 302, 405, 409))
        if (code == 301 || code == 302 || code == 405 || code == 409) {
            // Parent may already be in place on providers that reject root-level MKCOL races.
            return
        }
    }

    private suspend fun putText(config: WebDavConfig, path: String, body: String) = withContext(Dispatchers.IO) {
        val response = rawRequest(
            config = config,
            method = "PUT",
            path = path,
            headers = mapOf("Content-Type" to "application/json; charset=utf-8"),
            body = body,
        )
        val code = response.code
        if (code !in 200..299 && code != 204) {
            error("WebDAV 上传失败：HTTP $code ${response.body}")
        }
    }

    private suspend fun getText(config: WebDavConfig, path: String): String = withContext(Dispatchers.IO) {
        val response = rawRequest(config, "GET", path)
        val code = response.code
        if (code !in 200..299) {
            error("WebDAV 下载失败：HTTP $code ${response.body}")
        }
        response.body
    }

    private suspend fun request(
        config: WebDavConfig,
        method: String,
        path: String,
        allowCodes: Set<Int> = setOf(200, 201, 204, 207),
        headers: Map<String, String> = emptyMap(),
    ): Int = withContext(Dispatchers.IO) {
        val response = rawRequest(config, method, path, headers)
        val code = response.code
        if (code !in allowCodes) {
            error("WebDAV 请求失败：$method HTTP $code ${response.body}")
        }
        code
    }

    private fun rawRequest(
        config: WebDavConfig,
        method: String,
        path: String,
        headers: Map<String, String> = emptyMap(),
        body: String? = null,
    ): WebDavHttpResponse {
        val url = config.baseUrl.trimEnd('/') + "/" + path.trimStart('/').encodeWebDavPath()
        require(url.startsWith("https://", ignoreCase = true)) { "仅支持 HTTPS WebDAV 地址" }
        val mediaType = headers["Content-Type"]?.toMediaType()
        val requestBody = body?.toRequestBody(mediaType)
        val request = Request.Builder()
            .url(url)
            .method(method, requestBody)
            .header("Authorization", "Basic ${"${config.username}:${config.password}".base64()}")
            .header("Accept", "*/*")
            .apply { headers.forEach { (name, value) -> header(name, value) } }
            .build()
        client.newCall(request).execute().use { response ->
            Log.d("LedgerWebDav", "$method $path -> HTTP ${response.code}")
            return WebDavHttpResponse(
                code = response.code,
                body = response.body?.string().orEmpty(),
            )
        }
    }
}

private data class WebDavHttpResponse(
    val code: Int,
    val body: String,
)

private val backupNameFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
    .withZone(ZoneId.systemDefault())

private fun String.base64(): String =
    Base64.getEncoder().encodeToString(toByteArray(Charsets.UTF_8))

private fun String.encodeWebDavPath(): String =
    split('/').joinToString("/") { segment ->
        java.net.URLEncoder.encode(segment, Charsets.UTF_8.name()).replace("+", "%20")
    }
