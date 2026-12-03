plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

// NoteCard's shared code, used by both the NoteCard app (:app) and the launcher (:home).
// The Kotlin packages are still dev.ethan.notecard, so class names (MainActivity, CatWidget…) and
// everything stored on the phone are exactly what they were before the split. Only the R class
// moved: resources here are dev.ethan.notecard.core.R.
android {
    namespace = "dev.ethan.notecard.core"
    compileSdk = 34

    defaultConfig {
        minSdk = 30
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
