package com.studyguardian.ai.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.studyguardian.ai.analytics.DailyMinutesPoint
import com.studyguardian.ai.analytics.SubjectProgressStat
import com.studyguardian.ai.utils.TimeUtils

@Composable
fun FocusScoreRing(
    score: Int,
    label: String = "Focus Score",
    ringSize: Dp = 110.dp,
    modifier: Modifier = Modifier
) {
    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val sweep = (score.coerceIn(0, 100) / 100f) * 360f

    Box(
        modifier = modifier.size(ringSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            val strokeWidth = 10.dp.toPx()
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            if (sweep > 0f) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(ElectricBlue, ElectricCyan, ElectricBlue)),
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$score",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = ElectricCyan
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun GuardianBarChart(
    points: List<DailyMinutesPoint>,
    barStartColor: Color = ElectricBlue,
    barEndColor: Color = ElectricCyan,
    valueFormatter: (Int) -> String = { TimeUtils.formatDurationMinutes(it) },
    emptyMessage: String = "No recorded activity yet. Complete a focus session to populate this chart.",
    modifier: Modifier = Modifier
) {
    val maxVal = (points.maxOfOrNull { it.minutes } ?: 0).coerceAtLeast(1)
    val hasData = points.any { it.minutes > 0 }
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)

    if (!hasData) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(140.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = emptyMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
        return
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            points.forEach { pt ->
                Text(
                    text = if (pt.minutes > 0) valueFormatter(pt.minutes) else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = barEndColor,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
        ) {
            val count = points.size.coerceAtLeast(1)
            val slotW = size.width / count
            val barW = (slotW * 0.48f).coerceIn(10.dp.toPx(), 28.dp.toPx())

            // Horizontal reference lines
            listOf(0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                val y = size.height * (1f - frac)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            points.forEachIndexed { idx, pt ->
                val ratio = (pt.minutes.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                val barH = (size.height * ratio).coerceAtLeast(if (pt.minutes > 0) 6.dp.toPx() else 0f)
                val left = idx * slotW + (slotW - barW) / 2f
                val top = size.height - barH

                if (barH > 0f) {
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(barEndColor, barStartColor)),
                        topLeft = Offset(left, top),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            points.forEach { pt ->
                Text(
                    text = pt.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun SubjectProgressRow(stat: SubjectProgressStat) {
    val accent = Color(stat.colorHex)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stat.subjectName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (stat.isWeak) {
                    Text(
                        text = "WEAK",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberPulse
                    )
                }
            }
            Text(
                text = "${TimeUtils.formatDurationMinutes(stat.studiedMinutesWeek)} / ${TimeUtils.formatDurationMinutes(stat.targetMinutesWeek)}",
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
        }
        LinearProgressIndicator(
            progress = { stat.completionRatio },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50.dp)),
            color = accent,
            trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        )
        Text(
            text = "Chapters: ${stat.chaptersCompleted}/${stat.chaptersTotal} • Qs solved: ${stat.questionsSolved}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
