buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        // AGP 9.2 embeds Kotlin 2.2.10; select the newer stable KGP for this project.
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.10")
    }
}

plugins {
    id("com.android.application") version "9.5.3" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.10" apply false
}
