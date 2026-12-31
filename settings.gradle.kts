pluginManagement {
    // Google's copy of Maven Central, asked first: Central itself turns away builds that start without a cache (429).
    val centralCopy = "https://maven-central.storage-download.googleapis.com/maven2"
    // The build setup every Modemade app shares, from the pinned submodule.
    includeBuild("modemade-ui/build-logic")
    repositories {
        google()
        maven(centralCopy)
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    id("modemade.settings")
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven("https://maven-central.storage-download.googleapis.com/maven2")
        mavenCentral()
        // sherpa-onnx (on-device speech recognition) publishes its Android library only as a
        // GitHub release asset, so it's fetched from there, pinned to a version.
        ivy("https://github.com/k2-fsa/sherpa-onnx/releases/download") {
            name = "sherpa-onnx releases"
            patternLayout { artifact("v[revision]/[module]-[revision].[ext]") }
            metadataSources { artifact() }
            content { includeGroup("com.k2fsa.sherpa.onnx") }
        }
    }
}

rootProject.name = "ModemadePodcasts"
include(":app")
include(":baselineprofile")
