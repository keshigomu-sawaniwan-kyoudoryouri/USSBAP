buildscript {
    repositories {
        google()
        mavenLocal()
    }
    dependencies {
        // Keep R8 compatible with the Kotlin 2.3 metadata emitted by Skip.
        classpath("com.android.tools:r8:9.1.57")
    }
}

plugins {
    id("com.android.application") version "8.9.1" apply false
    id("com.android.library") version "8.9.1" apply false
    id("org.jetbrains.kotlin.android") version "2.3.0" apply false
    id("org.jetbrains.kotlin.jvm") version "2.3.0" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.3.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.3.0" apply false
}
