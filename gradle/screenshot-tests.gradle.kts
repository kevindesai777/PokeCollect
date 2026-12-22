// The screenshot tests of a module with a jvm() target (docs/research/testing/strategy.md, L2): Roborazzi's library,
// wired here by hand. Applied by :shared and :catalog.
//
//   ./gradlew :shared:jvmTest :catalog:jvmTest                         check every picture and screen reader script
//   ./gradlew :shared:jvmTest :catalog:jvmTest -Pscreenshots=record    save them again, after a change you meant
//   -Pscreenshots=skip    compare nothing (scripts/check.sh --no-screenshots, for a release after a macOS update)
//
// The saved files are in the module's screenshots/ folder, committed. A check that fails leaves <name>_compare.png
// (saved | diff | new) or <name>.reader_actual.txt in the module's build/outputs/roborazzi/.
//
// Not Roborazzi's Gradle plugin: it hooks every test task of a module (the Android host's and the iOS simulator's
// too, which the release lane runs together), copies its output folder back over the saved pictures after each one,
// and those copies raced each other (2026-12-21 review). Here only jvmTest reads the folder, and nothing writes it
// unless asked to record.

val screenshotMode = providers.gradleProperty("screenshots").orElse("check")

tasks.withType<Test>().matching { it.name == "jvmTest" }.configureEach {
    val mode = screenshotMode.get()
    require(mode in setOf("check", "record", "skip")) { "-Pscreenshots=$mode: use check (the default), record or skip" }
    val record = mode == "record"
    inputs.property("screenshotMode", screenshotMode)
    // Every saved file, pictures and screen reader scripts: a change to one reruns the check.
    inputs.files(fileTree("screenshots")).withPropertyName("savedScreenshots").withPathSensitivity(PathSensitivity.RELATIVE)
    // Relative to the module's folder, where Gradle runs its tests.
    systemProperty("roborazzi.test.record", record)
    systemProperty("roborazzi.test.verify", mode == "check")
    systemProperty("roborazzi.test.compare", false)
    systemProperty("roborazzi.output.dir", "screenshots")
    systemProperty("roborazzi.compare.output.dir", "build/outputs/roborazzi")
    systemProperty("roborazzi.result.dir", "build/test-results/roborazzi")
    systemProperty("roborazzi.record.filePathStrategy", "relativePathFromRoborazziContextOutputDirectory")
    // Half size: a 390 x 844 pt screen at 3 pixels a point is 1170 x 2532, saved at 585 x 1266 (a third the bytes).
    systemProperty("roborazzi.record.resizeScale", "0.5")
    // A diff is the last run's only: an earlier failure's must not look like this one's (scripts/check.sh lists them).
    val diffs = layout.projectDirectory.dir("build/outputs/roborazzi").asFile
    doFirst { diffs.deleteRecursively() }
    if (record) {
        // Recording writes the saved files, which Gradle doesn't know as outputs: always run it, never from the cache.
        outputs.upToDateWhen { false }
        outputs.cacheIf { false }
    }
}
