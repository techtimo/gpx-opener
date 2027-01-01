plugins {
    id("com.android.application")
}

android {
    namespace = "de.techtimo.gpxopener"
    compileSdk = 37

    defaultConfig {
        applicationId = "de.techtimo.gpxopener"
        minSdk = 29
        targetSdk = 37
        versionCode = 5
        versionName = "1.3.1"
    }

    // Ohne KEYSTORE_FILE entsteht wie bisher ein unsigniertes Release-APK.
    val keystore = providers.environmentVariable("KEYSTORE_FILE").orNull?.takeIf { it.isNotBlank() }
    if (keystore != null) {
        signingConfigs.create("release") {
            storeFile = file(keystore)
            storePassword = providers.environmentVariable("KEYSTORE_PASSWORD").get()
            keyAlias = providers.environmentVariable("KEY_ALIAS").get()
            // PKCS12, der keytool-Standard, kennt nur ein gemeinsames Passwort.
            keyPassword = storePassword
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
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
