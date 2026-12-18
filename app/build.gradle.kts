plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// In CI questi valori arrivano dal workflow. In locale restano vuoti e
// la build usa la firma di debug.
val keystoreFile: String? = System.getenv("KEYSTORE_FILE")
val buildNumber: Int = (System.getenv("VERSION_CODE") ?: "1").toInt()

android {
    namespace = "it.paolofarina.cards"
    compileSdk = 35

    defaultConfig {
        applicationId = "it.paolofarina.cards"
        minSdk = 26
        targetSdk = 35
        versionCode = buildNumber
        versionName = "0.1.$buildNumber"
    }

    signingConfigs {
        keystoreFile?.let { path ->
            create("release") {
                storeFile = file(path)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS") ?: "cards"
                keyPassword = System.getenv("KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
                ?: signingConfigs.getByName("debug")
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
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.3")
    // Già presente come dipendenza di activity-compose; dichiarata perché
    // usiamo direttamente FileProvider per condividere il file delle tessere.
    implementation("androidx.core:core:1.13.1")

    // Unica libreria esterna: scansione (fotocamera) e generazione dei codici.
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
    implementation("com.google.zxing:core:3.5.3")
}
