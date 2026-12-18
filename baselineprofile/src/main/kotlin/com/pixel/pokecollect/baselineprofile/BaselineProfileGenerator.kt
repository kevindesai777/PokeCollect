package com.pixel.pokecollect.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * Generates the Baseline Profile (./gradlew :androidApp:generateBaselineProfile, on a phone with Android 14 or later).
 * The plugin writes it to androidApp/src/main/generated/baselineProfiles/; commit it.
 *
 * Two parts: the journeys (what people do in their first minutes), and startup on its own, which also makes the
 * startup profile R8 uses to put startup classes together in the dex. The journeys run first, so startup opens on
 * home with both challenges, as most people's would.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    /**
     * The rule runs this until the profile stops changing, compiling the app with what it has so far each time. The
     * first pass starts from a fresh install (the first question, the dataset seeding, the catalogue's first load);
     * later passes start from home.
     */
    @Test
    fun a_journeys() {
        clearData()
        rule.collect(targetPackage, includeInStartupProfile = false) {
            killProcess()
            pressHome()
            startActivityAndWait()
            if (device.waitForHome()) {
                trackDexAndSet(alsoBrowse = true)
                browseSet()
            } else {
                openFromHome(DEX)
                browseDex()
                device.tickAndUntick(1)
                device.backToHome()
                openFromHome(SET_NAME)
                browseSet()
            }
            device.backToHome()
            browseIllustratorsAndAbout()
        }
    }

    /** A cold start to home's content. */
    @Test
    fun b_startup() = rule.collect(targetPackage, includeInStartupProfile = true) {
        killProcess()
        pressHome()
        startActivityAndWait()
        device.waitForHome()
    }

    /**
     * Clears the app's data before the rule starts, never inside its block. Inside, every pass also wiped what ART
     * had gathered so far and the skip file Macrobenchmark writes when `collect` starts: the profile never settled
     * (15 passes of 15) and the app copied the libraries' whole profiles into it (1,024 Fragment and AppCompat rules,
     * 2026-12-17). Only ever the build made for this: the test phones also have the Play app and the benchmark build.
     */
    private fun clearData() {
        check(targetPackage.endsWith(".macrobenchmark")) { "Won't clear $targetPackage" }
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        val cleared = device.executeShellCommand("pm clear $targetPackage").trim()
        check(cleared == "Success") { "pm clear $targetPackage: $cleared" }
    }
}
