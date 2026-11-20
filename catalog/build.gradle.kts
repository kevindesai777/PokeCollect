import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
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
    }
}
