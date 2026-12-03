// Top-level build file
plugins {
    id("com.android.application") version "8.5.2" apply false
    id("org.jetbrains.kotlin.android") version "1.9.24" apply false
    id("org.jetbrains.kotlin.kapt") version "1.9.24" apply false
    // Reads app/google-services.json so the app can talk to our Firebase project
    id("com.google.gms.google-services") version "4.4.2" apply false
}
