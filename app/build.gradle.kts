plugins {
    id("com.android.application")
}

android {
    namespace = "de.techtimo.gpxfix"
    compileSdk = 37

    defaultConfig {
        applicationId = "de.techtimo.gpxfix"
        minSdk = 29
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("androidx.core:core:1.20.0")

    testImplementation("junit:junit:4.13.2")
    // Gleiche Parser-Familie wie android.util.Xml, damit die Tests ohne Gerät laufen.
    testImplementation("net.sf.kxml:kxml2:2.3.0")
}
