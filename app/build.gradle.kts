import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val baseApplicationId = "com.gregmking.modemade.podcasts"

android {
    namespace = baseApplicationId
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = baseApplicationId
        minSdk = 33
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0-dev"
    }

    flavorDimensions += "skin"
    productFlavors {
        create("material") { dimension = "skin" }
        create("nothing") { dimension = "skin" }
    }

    buildTypes {
        debug {
            isPseudoLocalesEnabled = true
        }
        release {
            // Keep release APKs unsigned; do not introduce signing until approved release work.
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        error += listOf("MissingTranslation", "ExtraTranslation")
    }
}

// Only debug variants use distinct IDs. Both release skins replace the same app.
androidComponents {
    onVariants(selector().withBuildType("debug")) { variant ->
        val skin = variant.productFlavors.single { it.first == "skin" }.second
        variant.applicationId.set("$baseApplicationId.$skin.debug")
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.ui)
    testImplementation(libs.junit)
}
