plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// NoteCard Home, the launcher. Its own app (dev.ethan.notecard.home) and its own version, built
// on the same :core as NoteCard and signed with the same key (so the two can trust each other
// later, for example to share the theme setting).
val ciBuild = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull()
val baseVersion = "0.1"

android {
    namespace = "dev.ethan.notecard.home"
    compileSdk = 34

    defaultConfig {
        applicationId = "dev.ethan.notecard.home"
        minSdk = 30
        targetSdk = 34
        versionCode = if (ciBuild != null) 100 + ciBuild else 3
        versionName = if (ciBuild != null) "$baseVersion.$ciBuild" else baseVersion
    }

    // The same key and the same rules as NoteCard (see app/build.gradle.kts).
    val secretPw = System.getenv("NOTECARD_KEY_PASSWORD")?.takeIf { it.isNotEmpty() }
    val secretStore = rootProject.file("app/release.keystore")
    signingConfigs {
        create("notecard") {
            if (secretPw != null && secretStore.exists()) {
                storeFile = secretStore
                storePassword = secretPw
                keyAlias = "notecard"
                keyPassword = secretPw
            } else {
                storeFile = rootProject.file("app/notecard.keystore")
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
    implementation(project(":core"))
    testImplementation("junit:junit:4.13.2")
}
