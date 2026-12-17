package com.pixel.pokecollect.ui

import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.runtime.Composable

@Composable
internal actual fun ReportFullyDrawnWhen(ready: () -> Boolean) = ReportDrawnWhen(ready)
