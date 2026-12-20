plugins {
    id("com.android.library")
}

android {
    namespace = "com.example.islandlyrics.hiddenapi"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        minSdk = 35
    }

    val previewJvmTarget = providers.gradleProperty("composePreviewJvmTarget").orNull
    compileOptions {
        if (!previewJvmTarget.isNullOrBlank()) {
            val targetVersion = JavaVersion.toVersion(previewJvmTarget.trim())
            sourceCompatibility = targetVersion
            targetCompatibility = targetVersion
        } else {
            sourceCompatibility = JavaVersion.VERSION_26
            targetCompatibility = JavaVersion.VERSION_27
        }
    }
}
