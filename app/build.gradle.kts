plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

import java.util.Properties

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use(::load)
}
val oneDriveClientIdProvider = providers.environmentVariable("ONEDRIVE_CLIENT_ID")
    .orElse(providers.gradleProperty("ONEDRIVE_CLIENT_ID"))
    .orElse(localProperties.getProperty("ONEDRIVE_CLIENT_ID") ?: "")
val oneDriveClientId = oneDriveClientIdProvider.get()
fun quotedBuildConfig(value: String): String = "\"${value.replace("\\", "\\\\").replace("\"", "\\\"")}\""

val sourceMsalAuthConfig = layout.projectDirectory.file("src/main/res/raw/msal_auth_config.json")
val shouldGenerateMsalAuthConfig = !sourceMsalAuthConfig.asFile.exists()
val generatedMsalResDir = layout.buildDirectory.dir("generated/res/msal")
if (shouldGenerateMsalAuthConfig) {
    tasks.register("generateMsalAuthConfig") {
        inputs.property("oneDriveClientId", oneDriveClientIdProvider)
        outputs.dir(generatedMsalResDir)
        doLast {
            val rawDir = generatedMsalResDir.get().asFile.resolve("raw")
            rawDir.mkdirs()
            rawDir.resolve("msal_auth_config.json").writeText(
                """
                {
                  "client_id": "$oneDriveClientId",
                  "redirect_uri": "msauth://com.ledgerai/4UV27n3dmdg9p90T5hIsdNzfrd0%3D",
                  "broker_redirect_uri_registered": true,
                  "account_mode": "SINGLE",
                  "authorities": [
                    {
                      "type": "AAD",
                      "audience": {
                        "type": "AzureADandPersonalMicrosoftAccount",
                        "tenant_id": "common"
                      }
                    }
                  ]
                }
                """.trimIndent(),
                Charsets.UTF_8,
            )
        }
    }
}

android {
    namespace = "com.ledgerai"
    compileSdk = 35

    buildFeatures {
        compose = true
        buildConfig = true
    }

    defaultConfig {
        applicationId = "com.ledgerai"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        buildConfigField("String", "ONEDRIVE_CLIENT_ID", quotedBuildConfig(oneDriveClientId))

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        javaCompileOptions {
            annotationProcessorOptions {
                arguments += mapOf("room.schemaLocation" to "$projectDir/schemas")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    sourceSets {
        getByName("androidTest").assets.srcDir("$projectDir/schemas")
        if (shouldGenerateMsalAuthConfig) {
            getByName("main").res.srcDir(generatedMsalResDir)
        }
    }
}

if (shouldGenerateMsalAuthConfig) {
    tasks.matching { it.name.startsWith("pre") && it.name.endsWith("Build") }.configureEach {
        dependsOn("generateMsalAuthConfig")
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.mpandroidchart)
    implementation(libs.kizitonwose.calendar.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.msal)
    implementation(libs.okhttp)
    ksp(libs.androidx.room.compiler)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.json)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
}
