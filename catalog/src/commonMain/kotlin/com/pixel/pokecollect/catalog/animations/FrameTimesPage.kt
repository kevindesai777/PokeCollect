package com.pixel.pokecollect.catalog.animations

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.catalog.PageIntro
import com.pixel.pokecollect.catalog.Section
import com.pixel.pokecollect.designsystem.catcheffects.rememberCatchEffectPlayer
import com.pixel.pokecollect.designsystem.components.ButtonSize
import com.pixel.pokecollect.designsystem.components.CardRowMotion
import com.pixel.pokecollect.designsystem.components.CardStyle
import com.pixel.pokecollect.designsystem.components.PokeCollectButton
import com.pixel.pokecollect.designsystem.components.PokeCollectCard
import com.pixel.pokecollect.designsystem.components.PokeCollectCardRow
import com.pixel.pokecollect.designsystem.components.PokeCollectSpinner
import com.pixel.pokecollect.designsystem.theme.LocalMutedContentColor
import com.pixel.pokecollect.designsystem.theme.monoFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

/** Plays per type: the first is reported apart, the rest together. */
private const val PLAYS = 5

@Composable
internal fun FrameTimesPage() {
    val scope = rememberCoroutineScope()
    val results = remember { mutableStateListOf<TypeMeasurement>() }
    var status by remember { mutableStateOf<String?>(null) }
    var refreshMs by remember { mutableStateOf<Float?>(null) }
    var onStage by remember { mutableIntStateOf(0) }
    var caught by remember { mutableStateOf(false) }
    // The stage card's player, so the run can tell when its effect starts and ends.
    var stage by remember { mutableStateOf<CardRowMotion?>(null) }

    suspend fun measure() {
        results.clear()
        status = "Timing the display"
        val refresh = refreshPeriod()
        refreshMs = refresh
        val recorder = FrameClockRecorder(scope, refresh)
        for ((i, card) in EffectCards.withIndex()) {
            onStage = i
            val plays = mutableListOf<List<FrameTime>>()
            repeat(PLAYS) { play ->
                status = "${card.name} (${card.type}), play ${play + 1} of $PLAYS"
                caught = false
                delay(200) // a new card composes, and every player sees the untick
                recorder.start()
                caught = true
                withTimeoutOrNull(5_000) {
                    snapshotFlow { stage?.isPlaying == true }.dropWhile { !it }.first { !it }
                }
                plays += recorder.stop()
            }
            val measured = TypeMeasurement(card.type, PLAYS, frameStats(plays.first()), frameStats(plays.drop(1).flatten()))
            results += measured
            println(measured.logLine())
        }
        caught = false
        status = null
    }

    PageIntro(
        "Frame times",
        "How smoothly each effect plays in this browser, on this computer. Measure plays every type $PLAYS times " +
            "on the card below and times its frames with the frame clock: the time from one frame to the next, " +
            "which is all a web page gets. The first play is kept apart: it pays for compiling the shaders.",
    )
    Section("Measure", "About two minutes. Leaving the page stops it.") {
        Column(Modifier.widthIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            PokeCollectButton(
                if (results.isEmpty() || status != null) "Measure" else "Measure again",
                { scope.launch { measure() } },
                size = ButtonSize.Large,
                enabled = status == null,
            )
            status?.let { PokeCollectSpinner(it) }
            val card = EffectCards[onStage]
            key(onStage) {
                val motion = rememberCatchEffectPlayer(card.number, caught, card.types[0], card.types.getOrNull(1))
                SideEffect { stage = motion }
                PokeCollectCardRow(
                    name = card.name,
                    number = card.number,
                    generation = card.generation,
                    types = card.types,
                    caught = caught,
                    onCaughtChange = { if (status == null) caught = it },
                    motion = motion,
                )
            }
        }
    }
    val refresh = refreshMs
    if (results.isNotEmpty() && refresh != null) {
        Section(
            "Results",
            "This display refreshes about every ${refresh.oneDecimal()} ms (${(1000 / refresh).roundToInt()} Hz). " +
                "Late: more than ${(refresh * 1.5f).oneDecimal()} ms since the frame before, so a frame was shown twice. " +
                "Times in ms. The same lines are in the browser console.",
        ) {
            PokeCollectCard(Modifier.horizontalScroll(rememberScrollState()), CardStyle.Plain) {
                ResultRow(listOf("Type", "1st late", "1st max", "Frames", "Late", "p50", "p90", "Max"), header = true)
                results.forEach { m ->
                    ResultRow(
                        listOf(
                            m.type,
                            m.first.late.toString(),
                            m.first.max.oneDecimal(),
                            m.rest.frames.toString(),
                            m.rest.late.toString(),
                            m.rest.p50.oneDecimal(),
                            m.rest.p90.oneDecimal(),
                            m.rest.max.oneDecimal(),
                        ),
                    )
                }
            }
        }
    }
}

private val ColumnWidths: List<Dp> = listOf(84.dp, 84.dp, 84.dp, 72.dp, 56.dp, 60.dp, 60.dp, 60.dp)

@Composable
private fun ResultRow(cells: List<String>, header: Boolean = false) {
    val style = MaterialTheme.typography.bodyMedium.copy(
        fontFamily = monoFontFamily(),
        fontWeight = if (header) FontWeight.Bold else FontWeight.Normal,
    )
    Row {
        cells.forEachIndexed { i, cell ->
            Text(
                cell,
                style = style,
                color = if (header) LocalMutedContentColor.current else Color.Unspecified,
                textAlign = if (i == 0) TextAlign.Start else TextAlign.End,
                maxLines = 1,
                modifier = Modifier.width(ColumnWidths[i]),
            )
        }
    }
}
