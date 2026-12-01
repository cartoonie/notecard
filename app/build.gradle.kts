plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "dev.ethan.notecard"
    compileSdk = 34

    defaultConfig {
        applicationId = "dev.ethan.notecard"
        minSdk = 30
        targetSdk = 34
        versionCode = 3
        versionName = "4.2"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
