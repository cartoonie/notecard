plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Every build gets a higher version code (GitHub's run number), so a new APK always installs
// over the old one. Builds on a computer without that number use 3.
val ciBuild = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull()
// The version people see. GitHub builds add their build number (4.2.29), matching the release
// tag, so Obtainium can tell exactly which build is installed.
val baseVersion = "4.2"

android {
    namespace = "dev.ethan.notecard"
    compileSdk = 34

    defaultConfig {
        applicationId = "dev.ethan.notecard"
        minSdk = 30
        targetSdk = 34
        versionCode = if (ciBuild != null) 100 + ciBuild else 3
        versionName = if (ciBuild != null) "$baseVersion.$ciBuild" else baseVersion
    }

    // One permanent key for every build. Android only installs an update if it's signed with the
    // same key as the installed app, so this is what lets new APKs update NoteCard in place.
    // If the build has a NOTECARD_KEY_PASSWORD secret (and the workflow has written the
    // NOTECARD_KEYSTORE secret to app/release.keystore), that private key is used. Otherwise the
    // old key in the repo is, which anyone can read now that the repo is public.
    val secretPw = System.getenv("NOTECARD_KEY_PASSWORD")?.takeIf { it.isNotEmpty() }
    val secretStore = file("release.keystore")
    signingConfigs {
        create("notecard") {
            if (secretPw != null && secretStore.exists()) {
                storeFile = secretStore
                storePassword = secretPw
                keyAlias = "notecard"
                keyPassword = secretPw
            } else {
                storeFile = file("notecard.keystore")
                storePassword = "notecard"
                keyAlias = "notecard"
                keyPassword = "notecard"
            }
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
    // All of NoteCard's code lives in :core (shared with NoteCard Home). This module is the app
    // itself: its manifest, launcher icons, version and signing.
    implementation(project(":core"))
}
