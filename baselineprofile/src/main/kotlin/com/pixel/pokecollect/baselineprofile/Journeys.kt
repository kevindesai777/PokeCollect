package com.pixel.pokecollect.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import android.graphics.Rect
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import java.util.regex.Pattern

// The journeys the profile is generated from and the benchmarks measure. They find things by the text and
// content descriptions people see (as scripts/ui_snapshots.sh does): the app sets no test tags. Every selector is
// limited to the app's package, so nothing lands on the launcher or another app.

/** The package of the app under test, com.pixel.pokecollect.macrobenchmark (see baselineprofile/build.gradle.kts). */
internal val targetPackage: String
    get() = InstrumentationRegistry.getArguments().getString("targetAppId")
        ?: error("targetAppId wasn't passed to the instrumentation")

/** Screens that wait on the catalogue's first load (a few seconds after a fresh install) get this long. */
internal const val SLOW = 30_000L
private const val QUICK = 10_000L

internal const val FIRST_QUESTION = "What do you want to track?"
internal const val SET_NAME = "Perfect Order"
internal const val DEX = "Dex Challenge"

internal fun text(text: String): BySelector = By.pkg(targetPackage).text(text)
internal fun desc(desc: String): BySelector = By.pkg(targetPackage).desc(desc)
private fun checkable(): BySelector = By.pkg(targetPackage).checkable(true)

internal fun UiDevice.waitFor(selector: BySelector, timeout: Long = QUICK): UiObject2 =
    wait(Until.findObject(selector), timeout) ?: error("Never appeared: $selector")

internal fun UiDevice.tap(selector: BySelector, timeout: Long = QUICK) {
    waitFor(selector, timeout).click()
    waitForIdle()
}

/** The screen's main list: the app's tallest scrollable (a set's screen also has a sideways row of chips). */
private fun UiDevice.mainList(): UiObject2 {
    val lists = By.pkg(targetPackage).scrollable(true)
    wait(Until.hasObject(lists), QUICK)
    return findObjects(lists).maxByOrNull { it.visibleBounds.height() } ?: error("No list on screen")
}

/**
 * Flings the main list with a quick swipe across its middle three fifths (always at the top fling speed), then
 * gives it 1.5 s; the next touch stops what's left. Not UiObject2.fling: it then waits 5 s for a scroll event Compose
 * never sends. The list is found again each time: Compose replaces its node while a screen settles.
 */
internal fun UiDevice.flingMainList(direction: Direction = Direction.DOWN, times: Int = 3) {
    repeat(times) {
        waitForIdle()
        val bounds = mainListBounds()
        val x = bounds.centerX()
        val high = bounds.top + bounds.height() / 5
        val low = bounds.bottom - bounds.height() / 5
        if (direction == Direction.DOWN) swipe(x, low, x, high, 5) else swipe(x, high, x, low, 5)
        Thread.sleep(1_500)
    }
    waitForIdle()
}

private fun UiDevice.mainListBounds(): Rect {
    repeat(3) {
        try {
            return mainList().visibleBounds
        } catch (_: StaleObjectException) {
            waitForIdle()
        }
    }
    return mainList().visibleBounds
}

/**
 * Waits for home's content: the first question on a fresh install, the tracked challenges after. Returns whether
 * it's the first question.
 */
internal fun UiDevice.waitForHome(): Boolean {
    val either = Pattern.compile(Pattern.quote(FIRST_QUESTION) + "|" + Pattern.quote(SET_NAME)) // the "?" is text
    wait(Until.hasObject(By.pkg(targetPackage).text(either)), SLOW)
    return when {
        hasObject(text(FIRST_QUESTION)) -> true
        hasObject(text(SET_NAME)) -> false
        else -> error("Home never showed its content")
    }
}

/**
 * Back until home shows, at most a few times. Home is the one screen here with the About button ("Track something"
 * is also the title of the screen behind it).
 */
internal fun UiDevice.backToHome() {
    repeat(4) {
        if (wait(Until.hasObject(desc("About")), 2_000)) return
        pressBack()
        waitForIdle()
    }
    waitFor(desc("About"))
}

/** Ticks one of the visible rows that isn't ticked: a catch effect plays and the tick is written to Room. */
internal fun UiDevice.tickVisibleRow(index: Int) {
    wait(Until.hasObject(checkable()), QUICK)
    val rows = findObjects(checkable()).filter { !it.isChecked }
    rows.getOrNull(index)?.click() ?: rows.firstOrNull()?.click()
    // Let the catch effect play out: it's part of what people do, and it compiles its shader.
    Thread.sleep(1_500)
    waitForIdle()
}

/**
 * Ticks the visible row at [index] and unticks it again, so every pass of the generator does the same: ticking the
 * next unticked card each time played another type's catch effect, and the profile never settled.
 */
internal fun UiDevice.tickAndUntick(index: Int) {
    wait(Until.hasObject(checkable()), QUICK)
    repeat(2) {
        val row = findObjects(checkable()).getOrNull(index) ?: return
        row.click()
        Thread.sleep(1_500)
        waitForIdle()
    }
}

/** Opens a challenge from home and waits for its list. */
internal fun MacrobenchmarkScope.openFromHome(title: String) {
    device.tap(text(title), SLOW)
    device.wait(Until.hasObject(checkable()), SLOW)
    device.waitForIdle()
}

/**
 * From the first question (a fresh install): starts the Dex Challenge by ticking two cards in its list, then
 * tracks Perfect Order at Master. Ends on Perfect Order's screen; the app then opens home, with both challenges.
 */
internal fun MacrobenchmarkScope.trackDexAndSet(alsoBrowse: Boolean) {
    val d = device
    d.tap(text(DEX), SLOW)
    d.tap(text("Add a card by name"))
    if (alsoBrowse) browseDex()
    d.tickVisibleRow(1)
    d.tickVisibleRow(3)
    d.backToHome()

    d.tap(text("Track something"))
    d.tap(text("A set"))
    d.waitFor(By.pkg(packageName).clazz("android.widget.EditText")).text = "por"
    d.tap(text(SET_NAME), SLOW)
    d.waitFor(text("Start tracking"), SLOW)
    d.tap(text("Master"))
    d.tap(text("Start tracking"))
    d.waitFor(desc("Show as a binder page"), SLOW)
}

/** The Dex Challenge's list: down and back. */
internal fun MacrobenchmarkScope.browseDex() {
    device.flingMainList(times = 3)
    device.flingMainList(Direction.UP, times = 1)
}

/**
 * The rest of a set's screen: a card page, a tick, the list and the binder. Starts and ends at the top of the set's
 * list. The list/binder switch is in the title, which scrolls away with the cards, so it's used at the top only.
 */
internal fun MacrobenchmarkScope.browseSet() {
    val d = device
    d.findObject(text("Spinarak"))?.let { card ->
        card.click()
        d.waitForIdle()
        Thread.sleep(1_000) // the large image
        d.pressBack()
        d.waitFor(desc("Show as a binder page"))
    }
    d.tickAndUntick(0)
    d.tap(desc("Show as a binder page"))
    d.flingMainList(times = 2)
    d.flingMainList(Direction.UP, times = 4)
    d.tap(desc("Show as a list"))
    d.flingMainList(times = 2)
    d.flingMainList(Direction.UP, times = 4)
}

/** The illustrator picker and About, from home. Ends on home. */
internal fun MacrobenchmarkScope.browseIllustratorsAndAbout() {
    val d = device
    d.tap(text("Track something"))
    d.tap(text("An illustrator"))
    d.waitFor(By.pkg(packageName).scrollable(true), SLOW)
    d.flingMainList(times = 2)
    d.backToHome()
    d.tap(desc("About"))
    d.flingMainList(times = 1)
    d.backToHome()
}

/**
 * The benchmarks' starting point, made once per run: the Dex Challenge with two cards and Perfect Order at Master,
 * so the app opens on home. Gradle installs the app fresh for each run and removes it afterwards. Macrobenchmark
 * keeps the app's data between tests on Android 14 and later; on 13 it reinstalls, and the tests fail at home.
 */
internal object StartingPoint {
    private var ready = false

    fun MacrobenchmarkScope.prepareOnce() {
        if (ready) return
        pressHome()
        startActivityAndWait()
        if (device.waitForHome()) trackDexAndSet(alsoBrowse = false)
        killProcess()
        ready = true
    }
}
