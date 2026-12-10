plugins {
    alias(libs.plugins.android)
    alias(libs.plugins.compose)
    alias(libs.plugins.serialization)
}

/**
 * The Android version code, derived from the version name so every release is higher than the last
 * and the updater never sees an equal code. Keep in step with VersionCode.of in the app; a unit
 * test fails when they differ. Format: major * 1000000 + minor * 10000 + patch * 100 + stage, where
 * stage is 99 for a release, or alpha 0, beta 33, rc 66 plus the pre-release number (up to 32).
 */
fun versionCodeOf(name: String): Int {
    val match = Regex("""(\d{1,3})\.(\d{1,2})\.(\d{1,2})(?:-([A-Za-z]+)(?:\.(\d{1,2}))?)?""").matchEntire(name)
        ?: error("Unsupported versionName $name")
    val (major, minor, patch, stage, number) = match.destructured
    val offset = when (stage) {
        "" -> 99
        "alpha" -> 0
        "beta" -> 33
        "rc" -> 66
        else -> error("Unsupported pre-release stage $stage in $name")
    } + if (stage.isEmpty()) 0 else (number.toIntOrNull() ?: 0).coerceAtMost(32)
    return major.toInt() * 1_000_000 + minor.toInt() * 10_000 + patch.toInt() * 100 + offset
}

val isolatedFakeChat = providers.gradleProperty("isolatedFakeChat").map(String::toBoolean).orElse(false)

android {
    lint {
        warningsAsErrors = true
    }
    namespace = "com.wareply.app"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    defaultConfig {
        applicationId = "com.wareply.app"
        minSdk = 28
        targetSdk = 37
        val appVersion = "0.1.4-alpha.1"
        versionName = appVersion
        versionCode = versionCodeOf(appVersion)
        buildConfigField("boolean", "ISOLATED_FAKE_CHAT", "false")
        manifestPlaceholders["appLabel"] = "@string/app_name"
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
    // Ship only the app's own languages (res/xml/app_locales.xml). Libraries bring strings for dozens
    // more; without them, library texts fall back to English like the rest of the app.
    androidResources {
        localeFilters += listOf("en", "iw", "ar")
    }
    // The in-app language picker needs every supported translation available offline.
    bundle {
        language { enableSplit = false }
    }
    flavorDimensions += "distribution"
    productFlavors {
        // Every build has online replies. Only the GitHub build checks GitHub for updates and installs
        // them; F-Droid and Play leave updates to their store. Voice input uses Android's speech
        // recognizer in every build: F-Droid only its on-device mode, so audio never leaves the phone;
        // GitHub and Play the phone's default speech service, which may send audio to its provider.
        create("github") {
            dimension = "distribution"
            isDefault = true
            buildConfigField("boolean", "IN_APP_UPDATES", "true")
            buildConfigField("boolean", "ON_DEVICE_SPEECH", "false")
        }
        create("fdroid") {
            dimension = "distribution"
            buildConfigField("boolean", "IN_APP_UPDATES", "false")
            buildConfigField("boolean", "ON_DEVICE_SPEECH", "true")
        }
        create("play") {
            dimension = "distribution"
            buildConfigField("boolean", "IN_APP_UPDATES", "false")
            buildConfigField("boolean", "ON_DEVICE_SPEECH", "false")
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
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            buildConfigField("boolean", "FAKE_CHAT", "false")
            signingConfigs.findByName("release")?.let { signingConfig = it }
            // No git commit file in the APK: it adds nothing for users and F-Droid rebuilds from source anyway.
            vcsInfo.include = false
        }
    }
    packaging {
        // Stripping this prebuilt AndroidX library depends on whether the machine has an NDK, so F-Droid's
        // build could differ from ours. Ship it as supplied, like AnyRemote, to keep builds reproducible.
        jniLibs.keepDebugSymbols += "**/libandroidx.graphics.path.so"
        resources {
            // Library version lists, Kotlin reflection data (no kotlin-reflect here) and the coroutine
            // debug agent are not used at runtime. Library license texts stay.
            excludes += listOf(
                "/META-INF/*.version",
                "/META-INF/{AL2.0,LGPL2.1}",
                "/kotlin/**",
                "/DebugProbesKt.bin",
                "/kotlin-tooling-metadata.json",
            )
        }
    }
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

kotlin {
    compilerOptions {
        allWarningsAsErrors.set(true)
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
