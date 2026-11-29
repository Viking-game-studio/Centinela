plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.zonasegura"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.zonasegura"
        minSdk = 26
        targetSdk = 34
        versionCode = 14
        versionName = "3.6"
    }

    // Clave propia de Centinela (NO compartir este archivo ni subirlo a un repositorio público).
    // Si se pierde, las actualizaciones ya no se instalan encima de la versión anterior.
    signingConfigs {
        create("centinela") {
            storeFile = file("centinela.keystore")
            storePassword = "9HBsxQSHtamz72xeoIIXHA7k"
            keyAlias = "centinela"
            keyPassword = "9HBsxQSHtamz72xeoIIXHA7k"
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("centinela")
            isDebuggable = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("org.osmdroid:osmdroid-android:6.1.18")
    implementation("com.google.mlkit:text-recognition:16.0.1")
}
