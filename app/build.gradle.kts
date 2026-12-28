import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.room)
    alias(libs.plugins.baselineprofile)
}

val baseApplicationId = "com.gregmking.modemade.podcasts"

android {
    namespace = baseApplicationId
    // Android 17 QPR2 (37.2): current Compose libraries require at least 37.1.
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        applicationId = baseApplicationId
        minSdk = 33
        targetSdk = 37
        // Speech recognition is native code: 64-bit phones (every Pixel Earnest supports) and
        // x86_64 emulators. Leaving out 32-bit and x86 keeps the download smaller.
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
        versionName = "0.1.0-dev"
        versionCode = 1

        // Podcast Index credentials for search, from local.properties (podcastindex.key and
        // podcastindex.secret, git-ignored) or else the environment (PODCASTINDEX_KEY and
        // PODCASTINDEX_SECRET). They're compiled into the app; without them, search says it isn't
        // set up and everything else still works.
        val localProps = rootProject.file("local.properties").takeIf { it.exists() }?.let { file ->
            Properties().apply { file.inputStream().use(::load) }
        }
        fun credential(property: String, env: String): String =
            (localProps?.getProperty(property) ?: localProps?.getProperty(env) ?: providers.environmentVariable(env).orNull).orEmpty().trim()
        buildConfigField("String", "PODCAST_INDEX_KEY", "\"${credential("podcastindex.key", "PODCASTINDEX_KEY")}\"")
        buildConfigField("String", "PODCAST_INDEX_SECRET", "\"${credential("podcastindex.secret", "PODCASTINDEX_SECRET")}\"")
    }

    flavorDimensions += "skin"
    productFlavors {
        create("material") { dimension = "skin" }
        create("nothing") { dimension = "skin" }
    }

    buildTypes {
        debug {
            // English (XA) and Arabic (XB) in Developer options: accented, longer text and a
            // mirrored layout, to catch clipped or hard-coded text before any translation exists.
            isPseudoLocalesEnabled = true
        }
        release {
            // Unsigned until an explicitly approved release.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // Lists Earnest's languages for Android's per-app language setting, from the values-xx
    // folders. The default language is in res/resources.properties.
    androidResources {
        generateLocaleConfig = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true // Robolectric reads the app's strings and icons
    }

    // Optional managed-device verification, matching the original baseline profile emulator.
    testOptions.managedDevices.localDevices {
        create("pixel6Api34") {
            device = "Pixel 6"
            apiLevel = 34
            systemImageSource = "aosp-atd"
        }
    }

    lint {
        // A language ships only when it's complete: a missing or stray translation fails the build.
        error += listOf("MissingTranslation", "ExtraTranslation")
    }

    packaging {
        resources {
            // Read only by kotlin-reflect and the coroutines debug agent, neither of which the app uses.
            excludes += listOf("/kotlin/**", "/DebugProbesKt.bin")
        }
        jniLibs {
            // sherpa-onnx's C and C++ APIs, for apps that don't use its Kotlin one; the JNI library stands alone.
            excludes += listOf("**/libsherpa-onnx-c-api.so", "**/libsherpa-onnx-cxx-api.so")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true // version name for Settings › About, Podcast Index credentials
    }
}

// Debug variants install independently; release flavors retain an identical application ID.
androidComponents {
    onVariants(selector().withBuildType("debug")) { variant ->
        val skin = variant.productFlavors.single { it.first == "skin" }.second
        variant.applicationId.set("$baseApplicationId.$skin.debug")
    }
}

// Each database version's schema is kept in the repo, so migrations can be checked against it.
room {
    schemaDirectory("$projectDir/schemas")
}

// Inspect the actually resolved runtime graph, not just the declared dependency list.
tasks.register("checkSkinIsolation") {
    notCompatibleWithConfigurationCache("Inspect resolved runtime dependency graph")
    doLast {
        for ((skin, absent) in listOf("material" to "nothing", "nothing" to "material")) {
            for (buildType in listOf("Debug", "Release")) {
                val name = "${skin}${buildType}RuntimeClasspath"
                val projects = configurations.getByName(name).incoming.resolutionResult.allComponents.map { it.id }
                    .filterIsInstance<org.gradle.api.artifacts.component.ProjectComponentIdentifier>()
                    .map { it.projectPath.substringAfterLast(':') }.toSet()
                check("design-api" in projects && "design-$skin" in projects && "design-$absent" !in projects) {
                    "$name must contain only its selected Modemade renderer and neutral API: $projects"
                }
                println("$name: design-api + design-$skin (opposite renderer absent)")
            }
        }
    }
}

// Baseline and startup profiles: generated by the :baselineprofile module on an emulator (the
// Baseline profile workflow runs it), then committed under src/release/generated. Builds use
// the committed files and never regenerate them.
baselineProfile {
    // Lays out the dex files so the classes startup needs load first.
    dexLayoutOptimization = true
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("com.gregmking.modemade:design-api")
    "materialImplementation"("com.gregmking.modemade:design-material")
    "nothingImplementation"("com.gregmking.modemade:design-nothing")
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.adaptive) // window size classes
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.kotlinx.serialization.core)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    // Hilt 2.61 bundles a Kotlin metadata reader that stops at Kotlin 2.4; this one reads 2.5.
    // Drop both lines once a Hilt release supports Kotlin 2.5.
    ksp(libs.kotlin.metadata.jvm)
    annotationProcessor(libs.kotlin.metadata.jvm)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.reorderable) // drag to reorder Up next

    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.exoplayer.hls) // HLS video podcasts (podcast:alternateEnclosure)
    implementation(libs.androidx.media3.cast) // Google Cast (Nest speakers, Chromecast, Google TV)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.media3.datasource.okhttp) // streams through the app's HTTP client
    implementation(libs.androidx.media3.ui.compose)
    implementation(libs.kotlinx.coroutines.guava)
    implementation(libs.material.color.utilities) // Now Playing's colors from the artwork

    // On-device transcription: sherpa-onnx runs the speech model; commons-compress unpacks the
    // model's download (.tar.bz2) the first time it's needed.
    implementation(libs.sherpa.onnx) { artifact { type = "aar" } }
    implementation(libs.commons.compress)
    // Ad detection: Gemini Nano on the phone, where the phone has it (through AICore).
    implementation(libs.mlkit.genai.prompt)

    implementation(libs.androidx.profileinstaller)
    baselineProfile(project(":baselineprofile"))

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation("androidx.compose.ui:ui-test-junit4-accessibility")
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation("androidx.test:runner:1.7.0")
    testImplementation(libs.junit)
    // A plain-Java XML pull parser (the one Android itself ships), so feed parsing tests run on the JVM.
    testImplementation(libs.kxml2)
    // Screens and gestures are tested on the JVM too, under Robolectric.
    testImplementation(libs.robolectric)
    // The playback service is tested as it runs, with everything Hilt gives it.
    testImplementation(libs.hilt.android.testing)
    kspTest(libs.hilt.compiler)
    kspTest(libs.kotlin.metadata.jvm)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
