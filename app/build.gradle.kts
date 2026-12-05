plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
}

import java.util.Properties

// Release signing: a gitignored keystore.properties at the repo root (storeFile, storePassword,
// keyAlias, keyPassword), or the ANDROID_KEYSTORE_FILE / _PASSWORD / ANDROID_KEY_ALIAS /
// ANDROID_KEY_PASSWORD environment variables in CI. Always sign with the same key: Android refuses
// to update an app signed with another one, and uninstalling it would erase its data.
val keystorePropertiesFile = rootProject.layout.projectDirectory.file("keystore.properties")
val keystoreProperties: Provider<Properties> =
    if (keystorePropertiesFile.asFile.exists()) {
        providers.fileContents(keystorePropertiesFile).asText.map { text -> Properties().apply { load(text.reader()) } }
    } else {
        providers.provider { Properties() }
    }

fun signingValue(property: String, env: String): String? =
    keystoreProperties.get().getProperty(property)?.takeIf { it.isNotBlank() }
        ?: providers.environmentVariable(env).orNull?.takeIf { it.isNotBlank() }

val releaseStoreFile = signingValue("storeFile", "ANDROID_KEYSTORE_FILE")
val releaseStorePassword = signingValue("storePassword", "ANDROID_KEYSTORE_PASSWORD")
val releaseKeyAlias = signingValue("keyAlias", "ANDROID_KEY_ALIAS")
val releaseKeyPassword = signingValue("keyPassword", "ANDROID_KEY_PASSWORD")
val hasReleaseSigning =
    listOf(releaseStoreFile, releaseStorePassword, releaseKeyAlias, releaseKeyPassword).all { it != null }

// CI can pass -PversionName / -PversionCode; local builds keep the defaults.
val versionNameOverride = findProperty("versionName") as String?
val versionCodeOverride = (findProperty("versionCode") as String?)?.toIntOrNull()

android {
    namespace = "fr.clementherve.memoire"
    compileSdk {
        version = release(36)
    }

    defaultConfig {
        applicationId = "fr.clementherve.memoire"
        minSdk = 26
        targetSdk = 36
        versionCode = versionCodeOverride ?: 1
        versionName = versionNameOverride ?: "0.0.1"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            // Without a release key, fall back to the debug key so the APK still installs.
            signingConfig = signingConfigs.getByName(if (hasReleaseSigning) "release" else "debug")
            optimization {
                enable = true
            }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.work.runtime.ktx)

    testImplementation(libs.junit)
}
