import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }

    // For tests only, never shipped: the screens' tests and the Room-backed tests run on the Mac's JVM, where
    // the bundled SQLite driver works as it is (docs/research/testing/strategy.md, E5). Its platformModule is
    // empty: tests bring their own.
    jvm {
        compilerOptions {
            jvmTarget = JvmTarget.JVM_17
        }
    }
    
    android {
       namespace = "com.pixel.pokecollect.shared"
       compileSdk = libs.versions.android.compileSdk.get().toInt()
       minSdk = libs.versions.android.minSdk.get().toInt()
    
       compilerOptions {
           jvmTarget = JvmTarget.JVM_11
       }
       androidResources {
           enable = true
       }
       withHostTest {
           isIncludeAndroidResources = true
       }
       withDeviceTestBuilder {
           sourceSetTreeName = "test"
       }.configure {
           instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
       }
    }
    
    sourceSets {
        androidMain.dependencies {
            implementation(libs.koin.android)
            implementation(libs.androidx.activity.compose) // microphone permission request
            implementation(libs.litertlm.android)
            implementation(libs.play.aiDelivery) // the model arrives as a Play AI pack
            implementation(libs.ktor.client.okhttp) // card images
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.compose.uiTooling)
        }
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.ui.backhandler)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            api(libs.room.runtime)
            implementation(libs.sqlite.bundled)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
            implementation(project(":designsystem"))
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)
            implementation(libs.compose.materialIconsExtended)
            implementation(libs.navigation3.ui)
            implementation(libs.androidx.lifecycle.viewmodelNavigation3) // a ViewModel per screen on the back stack
            implementation(libs.coil.compose) // card images and set logos, fetched from TCGdex and cached
            implementation(libs.coil.network.ktor3)
            implementation(libs.posthog.kmp) // usage analytics (spike)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin) // card images
        }
        getByName("androidDeviceTest").dependencies {
            implementation(libs.androidx.testRunner)
            implementation(libs.androidx.testExt.junit)
            implementation(libs.androidx.compose.uiTestManifest) // ComponentActivity, for runComposeUiTest
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.room.testing) // MigrationTestHelper: iOS simulator and phone only (Android's needs Instrumentation)
            implementation(libs.compose.uiTest) // runComposeUiTest: the screens' tests
        }
        jvmTest.dependencies {
            implementation(compose.desktop.currentOs) // Skia's native library for this Mac
            implementation(libs.kotlinx.coroutines.swing) // Dispatchers.Main, for viewModelScope
            implementation(libs.roborazzi.composeDesktop) // the screenshot tests
        }
    }
}

dependencies {
    androidRuntimeClasspath(libs.compose.uiTooling)
    add("kspAndroid", libs.room.compiler)
    add("kspIosArm64", libs.room.compiler)
    add("kspIosSimulatorArm64", libs.room.compiler)
    add("kspJvm", libs.room.compiler)
}

room {
    schemaDirectory("$projectDir/schemas")
}

// iOS tests read files from the repo: the exported schemas (MigrationTestHelper; Android's gets them
// as test assets from the Room plugin) and the bundled catalogue. simctl passes SIMCTL_CHILD_-prefixed
// variables into the simulator.
// The JVM's migration tests read the schemas by path (Gradle runs tests in shared/), so a change to them reruns the tests.
tasks.named<Test>("jvmTest") {
    inputs.dir(layout.projectDirectory.dir("schemas")).withPropertyName("roomSchemas").withPathSensitivity(PathSensitivity.RELATIVE)
}

// The screenshot tests: jvmTest checks shared/screenshots/, or saves it with -Pscreenshots=record.
apply(from = rootProject.file("gradle/screenshot-tests.gradle.kts"))

tasks.withType<org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeTest>().configureEach {
    val folders = mapOf(
        "ROOM_SCHEMA_DIR" to layout.projectDirectory.dir("schemas"),
        "CATALOGUE_DIR" to layout.projectDirectory.dir("src/commonMain/composeResources/files/catalogue"),
    )
    for ((name, folder) in folders) {
        environment(name, folder.asFile.absolutePath)
        environment("SIMCTL_CHILD_$name", folder.asFile.absolutePath)
        // The folders' files, not just their paths: a catalogue-only change reruns the tests that read it. A file tree,
        // not inputs.dir: a public clone has no catalogue folder.
        inputs.files(fileTree(folder)).withPropertyName("folder_$name").withPathSensitivity(PathSensitivity.RELATIVE)
    }
}

// Licence texts the Android app shows on its About screen. Copied from licenses/, LICENSE and
// play/NOTICE at build time so the repo keeps one copy of each. The Gemma Terms of Use require a
// copy for everyone who gets the model (licenses/Gemma-Terms-of-Use.txt).
val licenseTexts = tasks.register<Sync>("licenseTexts") {
    from(rootProject.file("licenses"))
    from(rootProject.file("LICENSE")) { rename { "Apache-2.0.txt" } }
    from(rootProject.file("play/NOTICE")) { rename { "NOTICE.txt" } }
    into(layout.buildDirectory.dir("licenseResources/files/licenses"))
}

// The iOS app carries the same texts minus Gemma (Apple's model is part of iOS) and with its own
// NOTICE (iosApp/NOTICE: no Gemma or Play sections).
val iosLicenseTexts = tasks.register<Sync>("iosLicenseTexts") {
    from(rootProject.file("licenses")) { exclude("Gemma-Terms-of-Use.txt") }
    from(rootProject.file("LICENSE")) { rename { "Apache-2.0.txt" } }
    from(rootProject.file("iosApp/NOTICE")) { rename { "NOTICE.txt" } }
    into(layout.buildDirectory.dir("iosLicenseResources/files/licenses"))
}

compose.resources {
    customDirectory("androidMain", layout.dir(licenseTexts.map { it.destinationDir.parentFile.parentFile }))
    customDirectory("iosMain", layout.dir(iosLicenseTexts.map { it.destinationDir.parentFile.parentFile }))
}

// Not on the Android host, where Room can't open (no bundled SQLite library for the Mac there) and a saved state's
// Bundle is only a stub: the screens' tests and the route-saving test. They run on the JVM target, in the iOS simulator
// and on the phone (docs/research/testing/strategy.md).
tasks.withType<Test>().matching { it.name == "testAndroidHostTest" }.configureEach {
    filter {
        excludeTestsMatching("com.pixel.pokecollect.screens.*")
        excludeTestsMatching("com.pixel.pokecollect.ui.RouteSavingTest")
    }
}
