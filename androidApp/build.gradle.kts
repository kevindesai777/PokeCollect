import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}
dependencies {
    implementation(project(":shared"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.koin.android)

    implementation(libs.compose.uiToolingPreview)
    debugImplementation(libs.compose.uiTooling)
}

// Upload key for Play, kept out of the repo. keystore.properties (gitignored) holds
// storeFile, storePassword, keyAlias and keyPassword. Without it the release bundle is unsigned.
val uploadKey = rootProject.file("keystore.properties").takeIf { it.exists() }?.let { file ->
    Properties().apply { file.inputStream().use(::load) }
}

android {
    namespace = "com.pixel.pokecollect"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.pixel.pokecollect"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 6
        versionName = "1.4"
        // Card images and set logos from TCGdex; off in the benchmark build (below).
        buildConfigField("boolean", "CARD_IMAGES", "true")
        // Usage analytics (PostHog). No token, no analytics: set posthogToken in ~/.gradle/gradle.properties
        // or pass -PposthogToken=phc_… The token is a public project key, not a secret.
        buildConfigField("String", "POSTHOG_TOKEN", "\"${findProperty("posthogToken") ?: ""}\"")
        buildConfigField("String", "POSTHOG_HOST", "\"${findProperty("posthogHost") ?: "https://us.i.posthog.com"}\"")
        ndk {
            // LiteRT-LM ships its native library for these two only. Without the filter, Play would
            // also serve 32-bit phones (sqlite-bundled has 32-bit libraries), which crash on the model.
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }
    // The model, downloaded by Play when Ask first opens (on-demand). Only bundles carry it, not APKs.
    assetPacks += ":gemma_pack"
    signingConfigs {
        if (uploadKey != null) {
            create("upload") {
                storeFile = rootProject.file(uploadKey.getProperty("storeFile"))
                storePassword = uploadKey.getProperty("storePassword")
                keyAlias = uploadKey.getProperty("keyAlias")
                keyPassword = uploadKey.getProperty("keyPassword")
            }
        }
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildTypes {
        release {
            // R8 shrinks and renames; Play flags bundles that aren't obfuscated. LiteRT-LM is
            // kept whole in proguard-rules.pro (its native library calls it by name).
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.findByName("upload")
        }
        // For measuring on a phone (scripts/measure_effects.py): the release code, R8 and all, but
        // profileable, debug-signed and installed beside the Play app as its own package.
        create("benchmark") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            applicationIdSuffix = ".benchmark"
            isProfileable = true
            // Placeholders instead of card art: ui_snapshots.sh stays the same from run to run, and store
            // screenshots carry no card images. -PbenchmarkCardImages=true turns them on to check R8.
            buildConfigField("boolean", "CARD_IMAGES", (findProperty("benchmarkCardImages") == "true").toString())
            matchingFallbacks += listOf("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

// A bundle without the model would upload fine and then fail on every phone (PACK_UNAVAILABLE);
// one without the Gemma Terms would break the licence.
tasks.matching { it.name == "bundleDebug" || it.name == "bundleRelease" }.configureEach {
    // Local vals: the configuration cache can't hold references to the build script itself.
    val stagedModel = rootProject.file("gemma_pack/src/main/assets/gemma3-1b-it-int4.litertlm")
    val gemmaTerms = rootProject.file("licenses/Gemma-Terms-of-Use.txt")
    doFirst {
        check(stagedModel.isFile) { "Model not staged for the AI pack: run scripts/stage_model.sh first." }
        // Shipping Gemma means giving everyone a copy of its terms (About screen, licence texts).
        check(gemmaTerms.isFile) { "Save the Gemma Terms of Use (ai.google.dev/gemma/terms) as licenses/Gemma-Terms-of-Use.txt." }
    }
}
