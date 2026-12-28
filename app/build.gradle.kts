plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// رقم الإصدار = رقم تشغيل GitHub Actions (يزيد تلقائياً مع كل push)
val runNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
// ملف البناء الجديد بدأ الترقيم من 1، فالإزاحة تبقي versionCode أعلى من v105 حتى يثبت فوقه
val versionNumber = runNumber + 200

android {
    namespace = "com.lightkb.keyboard"
    compileSdk = 34
    ndkVersion = "26.1.10909125"

    defaultConfig {
        applicationId = "com.lightkb.keyboard"
        minSdk = 25
        targetSdk = 34
        versionCode = versionNumber
        versionName = "1.$versionNumber"
        val key = System.getenv("GIPHY_KEY") ?: (project.findProperty("GIPHY_KEY") as String?) ?: ""
        buildConfigField("String", "GIPHY_KEY", "\"$key\"")
        // مستودع GitHub (owner/repo): يجي تلقائياً من Actions
        val repo = System.getenv("GITHUB_REPOSITORY") ?: (project.findProperty("GITHUB_REPO") as String?) ?: ""
        buildConfigField("String", "GITHUB_REPO", "\"$repo\"")
        // TinyASR الأصلي مبني لـ arm64 بس: الأجهزة 32-bit ما راح يثبت عليها هذا البناء.
        // إذا ردنا نرجعها، نبني libtinyasr.a لـ armeabi-v7a هم ونضيفها هنا.
        ndk { abiFilters += listOf("arm64-v8a") }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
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
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
