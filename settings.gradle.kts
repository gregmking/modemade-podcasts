pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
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

includeBuild("modemade-ui") {
    dependencySubstitution {
        substitute(module("com.gregmking.modemade:design-api")).using(project(":design-api"))
        substitute(module("com.gregmking.modemade:design-material")).using(project(":design-material"))
        substitute(module("com.gregmking.modemade:design-nothing")).using(project(":design-nothing"))
    }
}
