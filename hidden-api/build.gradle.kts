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

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_26
        targetCompatibility = JavaVersion.VERSION_27
    }
}
