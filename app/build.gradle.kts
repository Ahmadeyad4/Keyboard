plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.lightkb.keyboard"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.lightkb.keyboard"
        minSdk = 25
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
        // مفتاح GIPHY (مجاني) - من متغير بيئة أو gradle.properties
        val key = System.getenv("GIPHY_KEY") ?: (project.findProperty("GIPHY_KEY") as String?) ?: ""
        buildConfigField("String", "GIPHY_KEY", "\"$key\"")
    }

    buildFeatures { buildConfig = true }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // توقيع debug حتى ينثبت الـ APK مباشرة. بدله بمفتاحك قبل النشر.
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
}
