plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val keystore = System.getenv("KEYSTORE_FILE")

android {
    namespace = "vn.manhinhkhoa"
    compileSdk = 35
    defaultConfig {
        applicationId = "vn.manhinhkhoa"
        minSdk = 28
        targetSdk = 34
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionName = "1.0"
    }
    signingConfigs {
        if (!keystore.isNullOrEmpty()) create("release") {
            storeFile = file(keystore)
            storePassword = System.getenv("KEYSTORE_PASSWORD")
            keyAlias = System.getenv("KEY_ALIAS")
            keyPassword = System.getenv("KEYSTORE_PASSWORD")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            // Chưa có khóa riêng thì ký tạm bằng khóa debug để cài được.
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
