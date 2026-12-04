plugins {
    alias(libs.plugins.android)
    alias(libs.plugins.compose)
    alias(libs.plugins.serialization)
}

val isolatedFakeChat = providers.gradleProperty("isolatedFakeChat").map(String::toBoolean).orElse(false)

android {
    namespace = "com.wareply.app"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    defaultConfig {
        applicationId = "com.wareply.app"
        minSdk = 28
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0-alpha.1"
        buildConfigField("boolean", "ISOLATED_FAKE_CHAT", "false")
        manifestPlaceholders["appLabel"] = "@string/app_name"
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
    // The in-app language picker needs every supported translation available offline.
    bundle {
        language { enableSplit = false }
    }
    flavorDimensions += "distribution"
    productFlavors {
        // GitHub releases: the only build with internet access, used to check GitHub for updates.
        create("github") {
            dimension = "distribution"
            isDefault = true
            buildConfigField("boolean", "IN_APP_UPDATES", "true")
            buildConfigField("boolean", "WEB_REPLY", "true")
        }
        // F-Droid and Play: no internet access; the store handles updates.
        create("fdroid") {
            dimension = "distribution"
            buildConfigField("boolean", "IN_APP_UPDATES", "false")
            buildConfigField("boolean", "WEB_REPLY", "false")
        }
        create("play") {
            dimension = "distribution"
            buildConfigField("boolean", "IN_APP_UPDATES", "false")
            buildConfigField("boolean", "WEB_REPLY", "false")
        }
    }
    val keystorePassword =
        providers.environmentVariable("WAREPLY_KEYSTORE_PASSWORD").orNull
            ?: rootProject.file("keystore.password").takeIf { it.exists() }?.readText()?.trim()
    signingConfigs {
        if (keystorePassword != null) {
            create("release") {
                storeFile = rootProject.file("release.keystore")
                storePassword = keystorePassword
                keyAlias = "key0"
                keyPassword = keystorePassword
            }
        }
    }
    buildTypes {
        debug {
            // Debug builds answer only the built-in fake chat, never real WhatsApp messages, so
            // they can be tested on a personal phone without replying to anyone.
            buildConfigField("boolean", "FAKE_CHAT", "true")
            if (isolatedFakeChat.get()) {
                applicationIdSuffix = ".fakechat"
                buildConfigField("boolean", "ISOLATED_FAKE_CHAT", "true")
                manifestPlaceholders["appLabel"] = "WAReply Fake Chat Test"
            }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            buildConfigField("boolean", "FAKE_CHAT", "false")
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

dependencies {
    implementation(platform(libs.bom))
    implementation(libs.material)
    implementation(libs.icons)
    implementation(libs.activity)
    implementation(libs.core)
    implementation(libs.viewmodel)
    implementation(libs.lifecycle.compose)
    implementation(libs.serialization)
    implementation(libs.re2j)
    testImplementation(libs.junit)
}
