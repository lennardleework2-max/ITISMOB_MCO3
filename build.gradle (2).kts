import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.gms.google-services")
}

// Google Maps key: put  MAPS_API_KEY=AIza...  in local.properties (never commit it)
val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

android {
    namespace = "com.trashtotreasure.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.trashtotreasure.app"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "2.0"

        manifestPlaceholders["MAPS_API_KEY"] = localProps.getProperty("MAPS_API_KEY", "")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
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
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.fragment:fragment-ktx:1.8.2")

    // Firebase. The BoM picks matching versions for every Firebase library.
    // 33.7.0 is the last BoM line that still ships the -ktx libraries and
    // works with our Kotlin 1.9.24; don't bump it without upgrading Kotlin.
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-auth-ktx")
    implementation("com.google.firebase:firebase-firestore-ktx")
    implementation("com.google.firebase:firebase-storage-ktx")          // Part 2: photo uploads

    // Part 2: in-app camera, AI check, image loading
    val cameraxVersion = "1.3.4"                                         // 1.4+ needs compileSdk 35
    implementation("androidx.camera:camera-core:$cameraxVersion")
    implementation("androidx.camera:camera-camera2:$cameraxVersion")
    implementation("androidx.camera:camera-lifecycle:$cameraxVersion")
    implementation("androidx.camera:camera-view:$cameraxVersion")
    implementation("com.google.mlkit:image-labeling:17.0.9")             // bundled model, works offline
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation("io.coil-kt:coil:2.7.0")                              // thumbnails + Storage URLs (Parts 2 and 3)

    // Part 3: maps, location, background reminders
    implementation("com.google.android.gms:play-services-maps:19.0.0")
    implementation("com.google.android.gms:play-services-location:21.3.0")
    implementation("androidx.work:work-runtime-ktx:2.9.1")              // 2.10+ needs compileSdk 35

    // Unit tests for the plain logic in data/AppLogic.kt (run: right-click app/src/test > Run Tests)
    testImplementation("junit:junit:4.13.2")
}
