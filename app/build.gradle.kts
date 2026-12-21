plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "fr.tactime"
    compileSdk = 35

    defaultConfig {
        applicationId = "fr.tactime"
        minSdk = 26
        targetSdk = 35
        versionCode = 6
        versionName = "1.4.0"
    }

    // Signature release : fournie par variables d'environnement (CI). Sans elles, la release est signée
    // avec la clé de debug afin de rester installable pour des essais personnels.
    val ksPath = System.getenv("TACTIME_KEYSTORE_PATH")
    signingConfigs {
        if (ksPath != null) {
            create("tactimeRelease") {
                storeFile = file(ksPath)
                storePassword = System.getenv("TACTIME_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("TACTIME_KEY_ALIAS")
                keyPassword = System.getenv("TACTIME_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (ksPath != null) signingConfigs.getByName("tactimeRelease")
                            else signingConfigs.getByName("debug")
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }

    // Les contrôles « lint » ne doivent pas bloquer la fabrication de l'APK (alarmes exactes, API récentes...).
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    testImplementation("junit:junit:4.13.2")
}
