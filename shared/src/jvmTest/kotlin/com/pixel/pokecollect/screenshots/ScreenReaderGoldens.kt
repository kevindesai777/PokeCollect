package com.pixel.pokecollect.screenshots

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import com.pixel.pokecollect.screens.screenReaderScript
import java.io.File
import kotlin.test.fail

/**
 * Checks what a screen reader goes through on screen now ([screenReaderScript]) against
 * `shared/screenshots/[name].reader.txt`, or saves it there, as [screenshot] does with pictures: the same switches
 * (gradle/screenshot-tests.gradle.kts) record and check both.
 */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.screenReaderGolden(name: String) {
    val script = screenReaderScript().joinToString("\n", postfix = "\n")
    val saved = File(System.getProperty("roborazzi.output.dir", "screenshots"), "$name.reader.txt")
    val before = if (saved.exists()) saved.readText() else null
    val record = System.getProperty("roborazzi.test.record") == "true"
    val verify = System.getProperty("roborazzi.test.verify") == "true"
    if (before != script && (verify || System.getProperty("roborazzi.test.compare") == "true")) {
        val actual = File(System.getProperty("roborazzi.compare.output.dir", "build/outputs/roborazzi"), "$name.reader_actual.txt")
        actual.parentFile.mkdirs()
        actual.writeText(script)
    }
    if (record) {
        saved.parentFile.mkdirs()
        saved.writeText(script)
    }
    // Checked before anything is saved over it, so verifying and recording at once still fails on a change.
    if (verify && before != script) {
        fail("What a screen reader hears on “$name” changed (record again if that's intended):\n" + lineDiff(before.orEmpty(), script))
    }
}

/** The lines only in [before] (−) and only in [after] (+), in order, around the lines both keep. */
internal fun lineDiff(before: String, after: String): String {
    val old = before.trimEnd('\n').split('\n')
    val new = after.trimEnd('\n').split('\n')
    // The longest run of lines both keep, in order (a small table: a screen has tens of lines).
    val keep = Array(old.size + 1) { IntArray(new.size + 1) }
    for (i in old.indices.reversed()) for (j in new.indices.reversed()) {
        keep[i][j] = if (old[i] == new[j]) keep[i + 1][j + 1] + 1 else maxOf(keep[i + 1][j], keep[i][j + 1])
    }
    val lines = mutableListOf<String>()
    var i = 0
    var j = 0
    while (i < old.size || j < new.size) {
        when {
            i < old.size && j < new.size && old[i] == new[j] -> { lines += "    ${old[i]}"; i++; j++ }
            j < new.size && (i == old.size || keep[i][j + 1] >= keep[i + 1][j]) -> lines += "  + ${new[j++]}"
            else -> lines += "  − ${old[i++]}"
        }
    }
    return lines.joinToString("\n")
}
