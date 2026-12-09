package com.example.alter.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.fill
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.columnSeries
import com.patrykandpatrick.vico.core.cartesian.layer.ColumnCartesianLayer
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AlterAuroraBackdrop(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "alter_aurora")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283185f,
        animationSpec = infiniteRepeatable(tween(18000, easing = LinearEasing), RepeatMode.Restart),
        label = "alter_aurora_phase"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.verticalGradient(
                listOf(AlterObsidian, AlterSlateDeep, Color(0xFF070B19))
            )
        )
        drawCircle(
            brush = Brush.radialGradient(
                listOf(AlterCyan.copy(alpha = 0.20f), Color.Transparent)
            ),
            radius = w * 0.7f,
            center = Offset(w * (0.22f + 0.12f * cos(phase)), h * (0.18f + 0.08f * sin(phase)))
        )
        drawCircle(
            brush = Brush.radialGradient(
                listOf(AlterViolet.copy(alpha = 0.22f), Color.Transparent)
            ),
            radius = w * 0.78f,
            center = Offset(w * (0.80f - 0.10f * sin(phase)), h * (0.52f + 0.08f * cos(phase)))
        )
        drawCircle(
            brush = Brush.radialGradient(
                listOf(AlterMagenta.copy(alpha = 0.14f), Color.Transparent)
            ),
            radius = w * 0.6f,
            center = Offset(w * (0.45f + 0.08f * sin(phase)), h * 0.88f)
        )
    }
}

@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun AlterGlassSurface(
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    borderColor: Color = AlterCyan.copy(alpha = 0.35f),
    fallbackColor: Color = AlterSlateCard.copy(alpha = 0.84f),
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val glassModifier = if (hazeState != null) {
        modifier
            .clip(shape)
            .hazeEffect(state = hazeState, style = HazeMaterials.ultraThin(containerColor = fallbackColor))
            .border(1.dp, borderColor, shape)
    } else {
        modifier
            .clip(shape)
            .border(1.dp, borderColor, shape)
    }

    Surface(
        color = if (hazeState != null) Color.Transparent else fallbackColor,
        shape = shape,
        modifier = glassModifier
    ) {
        Box(content = content)
    }
}

/**
 * Qualitative Vico visual chart comparing Baseline vs. Simulation Chamber forces without numeric axis ticks.
 */
@Composable
fun AlterSimulationDynamicsChart(
    title: String,
    subtitle: String,
    gravityMagnitude: Float,
    timeScale: Float,
    bounceFactor: Float,
    entropyIntensity: Float,
    modifier: Modifier = Modifier
) {
    val modelProducer = remember { CartesianChartModelProducer() }
    val gVal = (kotlin.math.abs(gravityMagnitude) / 20f).coerceIn(0.15f, 1.5f) * 100f
    val tVal = timeScale.coerceIn(0.1f, 2.0f) * 65f
    val bVal = bounceFactor.coerceIn(0.1f, 1.8f) * 75f
    val eVal = entropyIntensity.coerceIn(0.1f, 1.5f) * 85f

    LaunchedEffect(gVal, tVal, bVal, eVal) {
        modelProducer.runTransaction {
            columnSeries {
                series(50f, 65f, 45f, 20f)
                series(gVal, tVal, bVal, eVal)
            }
        }
    }

    val baselineCol = rememberLineComponent(
        fill = fill(AlterTextSecondary.copy(alpha = 0.5f)),
        thickness = 10.dp
    )
    val activeCol = rememberLineComponent(
        fill = fill(AlterCyan),
        thickness = 10.dp
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(14.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = AlterCyan)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AlterTextSecondary)
        Spacer(Modifier.height(10.dp))
        CartesianChartHost(
            chart = rememberCartesianChart(
                rememberColumnCartesianLayer(
                    columnProvider = ColumnCartesianLayer.ColumnProvider.series(baselineCol, activeCol)
                )
            ),
            modelProducer = modelProducer,
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Gravity  •  Chrono  •  Elasticity  •  Entropy",
            style = MaterialTheme.typography.labelMedium,
            color = AlterViolet
        )
    }
}
