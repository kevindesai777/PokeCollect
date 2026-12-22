package com.pixel.pokecollect.screenshots

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import com.pixel.pokecollect.screens.screenReaderScript
import java.io.File
import kotlin.test.fail

/**
 * Checks what a screen reader goes through on screen now ([screenReaderScript]) against
 * `shared/screenshots/[name].reader.txt`, or saves it there, as [screenshot] does with pictures: the same Gradle tasks
 * record and check both.
 */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.screenReaderGolden(name: String) {
    val script = screenReaderScript().joinToString("\n", postfix = "\n")
    // Where the Roborazzi plugin keeps the pictures and the diffs (shared/build.gradle.kts, roborazzi { outputDir }).
    val saved = File(System.getProperty("roborazzi.output.dir", "screenshots"), "$name.reader.txt")
    if (System.getProperty("roborazzi.test.record") == "true") {
        saved.parentFile.mkdirs()
        saved.writeText(script)
        return
    }
    if (System.getProperty("roborazzi.test.verify") != "true" && System.getProperty("roborazzi.test.compare") != "true") return
    val before = if (saved.exists()) saved.readText() else null
    if (before == script) return
    val actual = File(System.getProperty("roborazzi.compare.output.dir", "build/outputs/roborazzi"), "$name.reader_actual.txt")
    actual.parentFile.mkdirs()
    actual.writeText(script)
    if (System.getProperty("roborazzi.test.verify") == "true") {
        fail("What a screen reader hears on “$name” changed (re-record if that's intended):\n" + lineDiff(before.orEmpty(), script))
    }
}

/** The lines only in [before] (−) and only in [after] (+), in order: enough to read what changed. */
private fun lineDiff(before: String, after: String): String {
    val old = before.lines()
    val new = after.lines()
    return (old.filter { it !in new }.map { "  − $it" } + new.filter { it !in old }.map { "  + $it" }).joinToString("\n")
}
