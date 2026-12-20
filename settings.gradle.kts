pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
        maven("https://maven.fabricmc.net/")
        maven("https://maven.kikugie.dev/releases") { name = "KikuGie Releases" }
    }
}

plugins {
    id("dev.kikugie.stonecutter") version "0.10.1"
    // Applies the right Loom variant: remapping for 1.21.x, unobfuscated for 26.x.
    id("dev.kikugie.loom-back-compat") version "0.4.4"
}

stonecutter {
    create(rootProject) {
        // One build per Minecraft version; the merge step groups the identical ones.
        versions("26.1", "26.1.1", "26.1.2", "26.2", "26.3", "26.4", "26.4.1")
        vcsVersion = "26.4"
    }
}

rootProject.name = "EasySplitScreen"
