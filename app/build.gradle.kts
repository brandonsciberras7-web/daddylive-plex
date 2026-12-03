plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.example.daddylivetv"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.example.daddylivetv"
        minSdk = 23
        targetSdk = 28 // WebView TV compatibility; review before publishing.
        versionCode = 1
        versionName = "1.0"
    }
}
