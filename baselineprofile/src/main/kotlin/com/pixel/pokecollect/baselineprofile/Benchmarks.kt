package com.pixel.pokecollect.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import com.pixel.pokecollect.baselineprofile.StartingPoint.prepareOnce
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * What the profile buys, on a phone:
 *   ./gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest \
 *     -Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.enabledRules=Macrobenchmark
 *
 * Each test runs twice: with nothing compiled ahead of time (None, the worst first launch) and with the APK's
 * profiles (BaselineProfile: the libraries' own, plus ours once it's generated). Every iteration starts a new process,
 * so the scrolls measure the first scroll after launch, before the JIT has warmed up. Card images are off (placeholders)
 * unless the build has -PbenchmarkCardImages=true, so a run doesn't depend on TCGdex's server or the image cache.
 */
@RunWith(Parameterized::class)
class Benchmarks(private val compilation: CompilationMode) {
    @get:Rule
    val rule = MacrobenchmarkRule()

    /**
     * Cold start to home, with the Dex Challenge and Perfect Order on it. Time to initial display is the app's first
     * frame, a blank page while it reads what's tracked; time to full display is home with its challenges (the app
     * reports it when home's data is on screen).
     */
    @Test
    fun startup() = rule.measureRepeated(
        packageName = targetPackage,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = compilation,
        startupMode = StartupMode.COLD,
        iterations = 15,
        setupBlock = {
            prepareOnce()
            pressHome()
        },
    ) {
        startActivityAndWait()
        device.waitFor(text(SET_NAME), SLOW) // home, with its challenges
    }

    /** Perfect Order at Master: card rows with their thumbnails and version sleeves. */
    @Test
    fun scrollSet() = scroll(SET_NAME)

    /** The Dex Challenge's list: a row with its sprite for every Pokémon. */
    @Test
    fun scrollDex() = scroll(DEX)

    private fun scroll(challenge: String) = rule.measureRepeated(
        packageName = targetPackage,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = compilation,
        // Not StartupMode.COLD: that kills the app after this setup, and the flings would land on the launcher.
        // The setup kills it itself, so each iteration scrolls in a fresh process.
        iterations = 8,
        setupBlock = {
            prepareOnce()
            killProcess()
            pressHome()
            startActivityAndWait()
            openFromHome(challenge)
        },
    ) {
        device.flingMainList(times = 4)
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun modes() = listOf(CompilationMode.None(), CompilationMode.Partial(BaselineProfileMode.Require))
    }
}
