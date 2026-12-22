import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.targets.js.webpack.KotlinWebpackConfig

// The design system's catalogue: every token and component on one web page, built for wasm so
// reviewers open a link instead of installing the app. Never shows sprites (they're artwork).
//
//   ./gradlew :catalog:wasmJsBrowserDevelopmentRun --continuous   # localhost:8080, rebuilds on save
//   ./gradlew :catalog:wasmJsBrowserDistribution                  # build/dist/wasmJs/productionExecutable
plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        outputModuleName = "catalog"
        browser {
            commonWebpackConfig {
                outputFileName = "catalog.js"
                // Don't open a browser tab on every run; the URL is printed.
                devServer = (devServer ?: KotlinWebpackConfig.DevServer()).copy(open = false, port = 8080)
            }
        }
        binaries.executable()
    }

    // For tests only, never shipped or deployed: pictures of the component pages, in light and dark, checked on the
    // Mac (docs/research/testing/strategy.md, L2). The pages people open in the browser are the ones checked.
    jvm {
        compilerOptions {
            jvmTarget = JvmTarget.JVM_17
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":designsystem"))
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.materialIconsExtended)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
        }
        jvmTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.compose.uiTest)
            implementation(compose.desktop.currentOs) // Skia's native library for this Mac
            implementation(libs.kotlinx.coroutines.swing) // Dispatchers.Main
            implementation(libs.roborazzi.composeDesktop)
        }
    }
}

// The component pages' pictures: jvmTest checks catalog/screenshots/, or saves it with -Pscreenshots=record.
apply(from = rootProject.file("gradle/screenshot-tests.gradle.kts"))

// CatalogueCoverageTest reads the design system's and the catalogue's sources: a change to either reruns it.
tasks.named<Test>("jvmTest") {
    inputs.dir(rootProject.layout.projectDirectory.dir("designsystem/src/commonMain/kotlin"))
        .withPropertyName("designSystemSources").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(layout.projectDirectory.dir("src/commonMain/kotlin"))
        .withPropertyName("catalogueSources").withPathSensitivity(PathSensitivity.RELATIVE)
}
