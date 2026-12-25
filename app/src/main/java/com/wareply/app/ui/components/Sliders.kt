// One-value and range sliders in the app style.
@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.wareply.app.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.RangeSliderState
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize

private val SLIDER_THUMB = DpSize(UiSize.iconM, UiSize.iconM)
private val SLIDER_TRACK = Space.xs

/** A plain thin track with one small round thumb, no tick dots and no end markers. */
@Composable
fun ChatSlider(state: SliderState, onValueChange: (Float) -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    Slider(
        state = state,
        onValueChange = onValueChange,
        modifier = modifier,
        interactionSource = source,
        thumb = { SliderDefaults.Thumb(source, thumbSize = SLIDER_THUMB) },
        track = {
            SliderDefaults.Track(
                it, Modifier.height(SLIDER_TRACK), drawStopIndicator = null, drawTick = { _, _ -> },
                thumbTrackGapSize = 0.dp, trackInsideCornerSize = 0.dp,
            )
        },
    )
}

/** [ChatSlider] with two thumbs for a range. */
@Composable
fun ChatRangeSlider(state: RangeSliderState, onValueChange: (ClosedFloatingPointRange<Float>) -> Unit, modifier: Modifier = Modifier) {
    val start = remember { MutableInteractionSource() }
    val end = remember { MutableInteractionSource() }
    RangeSlider(
        state = state,
        onValueChange = onValueChange,
        modifier = modifier,
        startThumbInteractionSource = start,
        endThumbInteractionSource = end,
        startThumb = { SliderDefaults.Thumb(start, thumbSize = SLIDER_THUMB) },
        endThumb = { SliderDefaults.Thumb(end, thumbSize = SLIDER_THUMB) },
        track = {
            SliderDefaults.Track(
                it, Modifier.height(SLIDER_TRACK), drawStopIndicator = null, drawTick = { _, _ -> },
                thumbTrackGapSize = 0.dp, trackInsideCornerSize = 0.dp,
            )
        },
    )
}
