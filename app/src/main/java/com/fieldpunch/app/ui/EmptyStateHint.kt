package com.fieldpunch.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fieldpunch.app.R
import com.fieldpunch.app.ui.theme.JobsiteColors

val HandwritingFont = FontFamily(Font(R.font.patrick_hand_regular))

@Composable
fun EmptyStateHint(
    text: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(end = 4.dp),
        horizontalAlignment = Alignment.End,
    ) {
        Text(
            text = text,
            color = JobsiteColors.SafetyOrange,
            fontFamily = HandwritingFont,
            fontSize = 26.sp,
            lineHeight = 30.sp,
            textAlign = TextAlign.End,
            modifier = Modifier.width(220.dp),
        )
        Canvas(
            modifier = Modifier
                .padding(top = 2.dp, end = 8.dp)
                .width(92.dp)
                .height(64.dp),
        ) {
            val path = Path().apply {
                moveTo(size.width * 0.08f, size.height * 0.12f)
                cubicTo(
                    size.width * 0.18f,
                    size.height * 0.62f,
                    size.width * 0.52f,
                    size.height * 0.78f,
                    size.width * 0.86f,
                    size.height * 0.70f,
                )
            }
            drawPath(
                path = path,
                color = JobsiteColors.SafetyOrange,
                style = Stroke(width = 5.5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            val tip = Offset(size.width * 0.90f, size.height * 0.68f)
            drawLine(
                color = JobsiteColors.SafetyOrange,
                start = Offset(size.width * 0.70f, size.height * 0.52f),
                end = tip,
                strokeWidth = 5.5f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = JobsiteColors.SafetyOrange,
                start = Offset(size.width * 0.74f, size.height * 0.86f),
                end = tip,
                strokeWidth = 5.5f,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
fun BoxScope.EmptyStateHintOverlay(
    visible: Boolean,
    text: String,
) {
    if (!visible) return
    EmptyStateHint(
        text = text,
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = 78.dp, bottom = 86.dp),
    )
}
