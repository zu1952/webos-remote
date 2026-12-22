import java.io.FileInputStream
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        FileInputStream(file).use(::load)
    }
}

fun releaseConfigValue(key: String): String? =
    System.getenv(key)?.takeIf { it.isNotBlank() }
        ?: localProps.getProperty(key)?.takeIf { it.isNotBlank() }

val versionPropsFile = rootProject.file("version.properties")
val versionProps = Properties().apply {
    if (versionPropsFile.exists()) {
        FileInputStream(versionPropsFile).use(::load)
    }
}
val appVersionName = versionProps.getProperty("VERSION_NAME")?.trim()?.takeIf { it.isNotEmpty() } ?: "0.2.0"
val baseVersionCode = versionProps.getProperty("VERSION_CODE")?.trim()?.toIntOrNull() ?: 3
val requestedTasks = gradle.startParameter.taskNames
val shouldBumpVersion = !project.hasProperty("noBumpVersion") &&
    requestedTasks.any { task ->
        val shortName = task.substringAfterLast(':')
        shortName.startsWith("assemble", ignoreCase = true) ||
            shortName.startsWith("install", ignoreCase = true) ||
            shortName.startsWith("bundle", ignoreCase = true)
    }
val resolvedVersionCode = if (shouldBumpVersion) {
    val nextCode = baseVersionCode + 1
    versionPropsFile.writeText(
        "VERSION_NAME=$appVersionName\nVERSION_CODE=$nextCode\n",
        Charsets.UTF_8
    )
    logger.lifecycle("Android versionCode bumped: $baseVersionCode -> $nextCode (versionName=$appVersionName)")
    nextCode
} else {
    baseVersionCode
}

android {
    namespace = "com.remotecontrol.tv"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.zu1952.webosremote"
        minSdk = 26
        targetSdk = 35
        versionCode = resolvedVersionCode
        versionName = appVersionName
        resValue("string", "app_name", "webOS Remote")
        buildConfigField("String", "BRAND_NAME", "\"\"")
        buildConfigField("String", "APP_DISPLAY_NAME", "\"webOS Remote\"")
        buildConfigField("String", "WEBOS_APP_ID", "\"dev.zu1952.webosremote\"")
        buildConfigField("String", "WEBOS_VENDOR_ID", "\"dev.zu1952\"")
        buildConfigField("String", "SUPPORT_WHATSAPP_PHONE", "\"\"")
        buildConfigField("String", "SUPPORT_WEBSITE_URL", "\"\"")
        buildConfigField("String", "WARRANTY_URL", "\"\"")
        buildConfigField("String", "PRIVACY_POLICY_URL", "\"\"")
        buildConfigField("String", "SUPPORTED_SERIES", "\"webOS Hub\"")
        buildConfigField("boolean", "IS_BRANDED_OEM", "false")
        buildConfigField("long", "PRIMARY_ACCENT_HEX", "0xFF38BDF8L")
        buildConfigField("long", "SECONDARY_ACCENT_HEX", "0xFF818CF8L")
        val admobAppId = releaseConfigValue("ADMOB_APP_ID") ?: "ca-app-pub-3940256099942544~3347511713"
        val admobBannerUnitId = releaseConfigValue("ADMOB_BANNER_UNIT_ID") ?: "ca-app-pub-3940256099942544/6300978111"
        manifestPlaceholders["admobAppId"] = admobAppId
        buildConfigField("String", "ADMOB_BANNER_UNIT_ID", "\"$admobBannerUnitId\"")
    }

    val releaseStorePath = releaseConfigValue("RELEASE_STORE_FILE")
    val releaseStoreFileObj = releaseStorePath?.let { file(it) }?.takeIf { it.exists() }
    val releaseStorePassword = releaseConfigValue("RELEASE_STORE_PASSWORD")
    val releaseKeyAlias = releaseConfigValue("RELEASE_KEY_ALIAS")
    val releaseKeyPassword = releaseConfigValue("RELEASE_KEY_PASSWORD")
    val hasReleaseSigning = releaseStoreFileObj != null &&
        releaseStorePassword != null &&
        releaseKeyAlias != null &&
        releaseKeyPassword != null

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseStoreFileObj
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.10.1")

    implementation(platform("androidx.compose:compose-bom:2025.05.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("com.android.billingclient:billing-ktx:7.1.1")
    implementation("com.google.android.gms:play-services-ads:23.6.0")
    implementation("androidx.media:media:1.7.0")

    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
}
