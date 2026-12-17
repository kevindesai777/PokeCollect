import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Generates the app's Baseline Profile and measures it (Macrobenchmark), on a phone.
//   Generate: ./gradlew :androidApp:generateBaselineProfile
//   Measure:  ./gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest \
//               -Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.enabledRules=Macrobenchmark
// Both install the app as com.pixel.pokecollect.macrobenchmark (no analytics, debug-signed), never over the Play app.
// They run on every phone adb sees (and generation merges their profiles): plug in one, or set ANDROID_SERIAL.
// Generating needs Android 13 or later.
plugins {
    alias(libs.plugins.androidTest)
    alias(libs.plugins.baselineProfile)
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}

android {
    namespace = "com.pixel.pokecollect.baselineprofile"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    targetProjectPath = ":androidApp"

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

// The phones plugged in (the Pixel 8), not a Gradle-managed emulator.
baselineProfile {
    useConnectedDevices = true
}

dependencies {
    implementation(libs.androidx.testExt.junit)
    implementation(libs.androidx.uiautomator)
    implementation(libs.androidx.benchmark.macro.junit4)
}

// The tests read the app's package from the APK they run against ("targetAppId").
androidComponents {
    onVariants { variant ->
        val artifactsLoader = variant.artifacts.getBuiltArtifactsLoader()
        variant.instrumentationRunnerArguments.put(
            "targetAppId",
            variant.testedApks.map { artifactsLoader.load(it)?.applicationId ?: error("No tested APK") },
        )
    }
}
