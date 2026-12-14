plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "es.dashcams.gasolineras"
    compileSdk = 36

    defaultConfig {
        applicationId = "es.dashcams.gasolineras"
        minSdk = 26
        targetSdk = 36 // Android 16: lo exige Google Play
        versionCode = 9
        versionName = "1.0"
    }

    signingConfigs {
        // Clave fija de pruebas: así cada APK nuevo se instala encima del anterior sin desinstalar.
        getByName("debug") {
            storeFile = rootProject.file("keystore/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        // Clave de subida a Google Play. No está en el repositorio: GitHub la recibe de los
        // secretos FIRMA_KEYSTORE_BASE64, FIRMA_PASSWORD y FIRMA_ALIAS (ver .github/workflows/build.yml).
        val releaseStore = System.getenv("FIRMA_KEYSTORE_PATH")
        if (releaseStore != null && file(releaseStore).exists()) {
            create("release") {
                storeFile = file(releaseStore)
                storePassword = System.getenv("FIRMA_PASSWORD")
                keyAlias = System.getenv("FIRMA_ALIAS") ?: "gasolineras"
                keyPassword = System.getenv("FIRMA_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            signingConfig = signingConfigs.findByName("release")
            // R8: optimiza el código (Google Play lo pide) y quita recursos que no se usan
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    buildTypes {
        // Igual que la de Google Play (R8 y recursos reducidos) pero firmada con la clave de pruebas,
        // para probar en el emulador exactamente lo que se publica (también con los datos de ejemplo).
        create("comprobacion") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            isDebuggable = true
            matchingFallbacks += listOf("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    // Iconos de la botonera (gasolinera, ruta, calculadora). R8 quita los que no se usan en la versión de Play
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Mapa: carga las teselas WMTS del IGN directamente, sin clave
    implementation("org.osmdroid:osmdroid-android:6.1.20")

    // Ubicación (solo aproximada y solo al pulsar el botón)
    implementation("com.google.android.gms:play-services-location:21.3.0")

    // Avisos de precio y widget, sin servidor: todo en el móvil
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("androidx.glance:glance-appwidget:1.1.1")

    // Android Auto
    implementation("androidx.car.app:app:1.4.0")

    testImplementation("junit:junit:4.13.2")
}
