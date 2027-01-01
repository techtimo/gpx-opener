plugins { id("com.android.application") }
android {
    namespace = "stub"
    compileSdk = 37
    defaultConfig { minSdk = 29; targetSdk = 34; versionCode = 1; versionName = "1" }
    flavorDimensions += "a"
    productFlavors {
        create("alpha") { applicationId = "stub.alpha"; manifestPlaceholders["label"] = "Alpha Karten"; manifestPlaceholders["path"] = ".*" }
        create("beta") { applicationId = "stub.beta"; manifestPlaceholders["label"] = "Beta Karten"; manifestPlaceholders["path"] = ".*\\.gpx" }
    }
}
