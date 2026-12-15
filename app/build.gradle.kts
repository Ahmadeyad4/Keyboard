plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// رقم الإصدار = رقم تشغيل GitHub Actions (يزيد تلقائياً مع كل push)
val runNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1

android {
    namespace = "com.lightkb.keyboard"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.lightkb.keyboard"
        minSdk = 25
        targetSdk = 34
        versionCode = runNumber
        versionName = "1.$runNumber"
        val key = System.getenv("GIPHY_KEY") ?: (project.findProperty("GIPHY_KEY") as String?) ?: ""
        buildConfigField("String", "GIPHY_KEY", "\"$key\"")
        // مستودع GitHub (owner/repo): يجي تلقائياً من Actions
        val repo = System.getenv("GITHUB_REPOSITORY") ?: (project.findProperty("GITHUB_REPO") as String?) ?: ""
        buildConfigField("String", "GITHUB_REPO", "\"$repo\"")
    }

    buildFeatures { buildConfig = true }

    signingConfigs {
        create("release") {
            storeFile = file("release.jks")
            storePassword = "lightkb123"
            keyAlias = "lightkb"
            keyPassword = "lightkb123"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("release")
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
