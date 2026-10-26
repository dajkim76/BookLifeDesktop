package com.denser.hyphen.ui.internal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Common circular close/delete button with a perfectly centered Canvas-drawn X icon.
 */
@Composable
internal fun InlineDeleteButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 14.dp,
    iconSize: Dp = 6.dp,
    backgroundColor: Color = Color.Black.copy(alpha = 0.5f),
    iconColor: Color = Color.White,
) {
    Box(
        modifier = modifier
            .size(size)
            .background(backgroundColor, CircleShape)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(iconSize)) {
            val strokeWidth = 1.3.dp.toPx()
            drawLine(
                color = iconColor,
                start = Offset(0f, 0f),
                end = Offset(this.size.width, this.size.height),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
            drawLine(
                color = iconColor,
                start = Offset(0f, this.size.height),
                end = Offset(this.size.width, 0f),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }
    }
}
