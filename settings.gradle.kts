pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositories { google(); mavenCentral() }
}
rootProject.name = "NoteCard"
// core: everything NoteCard is made of (card format, crypto, notes, themes, friends, screens).
// app:  the NoteCard app (its manifest, icons and version), built on core.
// home: NoteCard Home, the launcher, also built on core.
include(":core")
include(":app")
include(":home")
