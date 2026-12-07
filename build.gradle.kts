plugins {
    id("com.android.application") version "8.6.1" apply false
    id("org.jetbrains.kotlin.android") version "2.0.20" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.20" apply false
}

// Los archivos de compilación van fuera de OneDrive para no sincronizar cientos de MB
allprojects {
    val local = System.getenv("LOCALAPPDATA")
    if (local != null) layout.buildDirectory.set(file("$local/JDCTBuild/${project.name}"))
}
