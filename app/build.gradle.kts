plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Every build gets a higher version code (GitHub's run number), so a new APK always installs
// over the old one. Builds on a computer without that number use 3.
val ciBuild = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull()

android {
    namespace = "dev.ethan.notecard"
    compileSdk = 34

    defaultConfig {
        applicationId = "dev.ethan.notecard"
        minSdk = 30
        targetSdk = 34
        versionCode = if (ciBuild != null) 100 + ciBuild else 3
        versionName = "4.2"
    }

    // One permanent key for every build. Android only installs an update if it's signed with the
    // same key as the installed app, so this is what lets new APKs update NoteCard in place.
    // It's a personal key for a private repo: anyone with the repo could sign a NoteCard APK.
    signingConfigs {
        create("notecard") {
            storeFile = file("notecard.keystore")
            storePassword = "notecard"
            keyAlias = "notecard"
            keyPassword = "notecard"
        }
    }
    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("notecard")
        }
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
