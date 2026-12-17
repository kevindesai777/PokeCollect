package com.pixel.pokecollect.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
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
     * The rule runs this until the profile stops changing, compiling the app with what it has so far each time. Only
     * the first pass starts from a fresh install (the first question, the dataset seeding, the catalogue's first
     * load): clearing the data every pass also cleared the profile ART had gathered, so it never settled (15 passes
     * of 15 on 2026-12-17), and lost 417 of the app's class rules.
     */
    @Test
    fun a_journeys() {
        var firstPass = true
        rule.collect(targetPackage, includeInStartupProfile = false) {
            if (firstPass) {
                clearData()
                firstPass = false
            }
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
     * Clears the app's data: only ever the build made for this (the test phones also have the Play app and the
     * benchmark build). Then writes back profileinstaller's skip file, which Macrobenchmark had written and the clear
     * deleted: without it the app copies the libraries' whole profiles (Fragment, AppCompat…) into the one being
     * recorded. The broadcast starts the app; the journey kills it next.
     */
    private fun MacrobenchmarkScope.clearData() {
        check(packageName.endsWith(".macrobenchmark")) { "Won't clear $packageName" }
        val cleared = device.executeShellCommand("pm clear $packageName").trim()
        check(cleared == "Success") { "pm clear $packageName: $cleared" }
        val skip = device.executeShellCommand(
            "am broadcast -a androidx.profileinstaller.action.SKIP_FILE -e EXTRA_SKIP_FILE_OPERATION WRITE_SKIP_FILE " +
                "$packageName/androidx.profileinstaller.ProfileInstallReceiver",
        )
        // 10: ProfileInstaller.RESULT_INSTALL_SKIP_FILE_SUCCESS
        check("result=10" in skip) { "profileinstaller's skip file: $skip" }
    }
}
