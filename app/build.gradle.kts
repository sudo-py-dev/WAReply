plugins {
    alias(libs.plugins.android)
    alias(libs.plugins.compose)
}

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
    }
    buildFeatures { compose = true }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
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
    implementation(libs.activity)
    implementation(libs.core)
    implementation(libs.re2j)
    testImplementation(libs.junit)
}
