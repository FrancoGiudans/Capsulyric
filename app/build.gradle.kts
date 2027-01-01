plugins {
    id("com.android.application")
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.aboutlibraries)
    id("io.github.ben-manes.versions") version "0.67.0"
}

apply(from = rootProject.file("gradle/scripts/versioning.gradle"))
apply(from = rootProject.file("gradle/scripts/signing.gradle"))
apply(from = rootProject.file("gradle/scripts/android-app.gradle"))

android.sourceSets {
    getByName("test").java.srcDir("src/sharedTest/java")
    getByName("androidTest").java.srcDir("src/sharedTest/java")
}

// Override license metadata for libraries whose POM/license data is not
// resolved correctly by aboutlibraries (JitPack artifacts with hashed
// license ids). Overrides live in app/config/libraries/*.json.
aboutLibraries {
    collect {
        configPath = file("config")
    }
}

dependencies {
    compileOnly(project(":hidden-api"))
    implementation(libs.`super`.lyric.api)
    implementation(libs.lyric.getter.api)
    implementation(libs.lyricon.subscriber)
    implementation(libs.focus.api)
    implementation(libs.core.ktx)  // Upgraded for Android 16 NotificationCompat support
    implementation(libs.documentfile)
    implementation(libs.media)
    implementation(libs.material)
    implementation(platform(libs.kotlin.bom))
    implementation(libs.kotlin.stdlib)

    // Compose
    implementation(platform(libs.compose.bom))
    implementation(libs.activity.compose)
    implementation(libs.ui)
    implementation(libs.ui.graphics)
    implementation(libs.ui.tooling.preview)
    implementation(libs.material3)
    implementation(libs.material.icons.extended)
    implementation(libs.compose.runtime.livedata)
    implementation(libs.lifecycle.viewmodel.compose)

    // Palette for album art color extraction (Monet-style)
    implementation(libs.palette.ktx)

    // Network for debug lyric API
    implementation(libs.okhttp)

    // Kotlin Coroutines for concurrent API calls
    implementation(libs.kotlinx.coroutines.android)

    // Markdown
    implementation(libs.markwon.core)
    implementation(libs.markwon.ext.tables)
    implementation(libs.markwon.ext.strikethrough)
    implementation(libs.markwon.ext.tasklist)
    implementation(libs.markwon.html)
    implementation(libs.coil)
    implementation(libs.coil.network.okhttp)

    // Miuix UI
    implementation(libs.miuix.ui)
    implementation(libs.miuix.icons.symbol)
    implementation(libs.miuix.preference)
    implementation(libs.miuix.material)
    implementation(libs.miuix.blur)
    implementation(libs.miuix.glass)
    implementation(libs.miuix.nav)
    implementation(libs.navigationevent.compose)
    implementation(libs.aboutlibraries.compose.m3)

    // Shizuku
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)
    implementation(libs.hiddenapibypass)

    debugImplementation(libs.ui.tooling)
    testImplementation(libs.junit)
    // Exercise real checkpoint/profile JSON rather than Android's mockable JSON stubs.
    testImplementation("org.json:json:20260814")
    androidTestImplementation(libs.android.test.runner)
    androidTestImplementation(libs.junit)
}
