package com.example.ui.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ChartMetric
import com.example.model.FrequencyPoint
import com.example.ui.theme.CadAmber
import com.example.ui.theme.CadCyan
import com.example.ui.theme.CadEmerald
import com.example.ui.theme.CadObsidian
import com.example.ui.theme.CadOutline
import com.example.ui.theme.CadPanel
import com.example.ui.theme.CadRose
import com.example.ui.theme.CadTextMuted
import com.example.ui.theme.CadTextPrimary
import com.example.ui.theme.JetBrainsMonoFamily
import kotlin.math.ln
import kotlin.math.pow

@Composable
fun InteractiveAcousticChart(
  curve: List<FrequencyPoint>,
  metric: ChartMetric,
  tuningFreqHz: Double,
  f3Hz: Double,
  xmaxMm: Double,
  inspectedFreqHz: Double,
  onSelectFrequency: (Double) -> Unit,
  modifier: Modifier = Modifier,
) {
  val textMeasurer = rememberTextMeasurer()

  val fMin = 14.0
  val fMax = 250.0
  val logMin = ln(fMin)
  val logMax = ln(fMax)

  val (yMin, yMax, yGridLines) =
    when (metric) {
      ChartMetric.SPL -> Triple(-24.0, 6.0, listOf(6.0, 0.0, -3.0, -6.0, -12.0, -18.0, -24.0))
      ChartMetric.EXCURSION -> {
        val top = maxOf(xmaxMm * 1.45, curve.maxOfOrNull { it.excursionMm }?.times(1.1) ?: 20.0)
        val step = (top / 4.0).coerceAtLeast(2.0)
        Triple(0.0, top, listOf(0.0, step, step * 2, step * 3, top))
      }
      ChartMetric.PORT_VELOCITY -> {
        val top = maxOf(30.0, curve.maxOfOrNull { it.portVelocityMs }?.times(1.15) ?: 30.0)
        Triple(0.0, top, listOf(0.0, 10.0, 17.0, 25.0, top))
      }
      ChartMetric.IMPEDANCE -> {
        val top = maxOf(32.0, curve.maxOfOrNull { it.impedanceOhms }?.times(1.12) ?: 40.0)
        val step = (top / 4.0).coerceAtLeast(5.0)
        Triple(0.0, top, listOf(0.0, step, step * 2, step * 3, top))
      }
      ChartMetric.GROUP_DELAY -> {
        val top = maxOf(28.0, curve.maxOfOrNull { it.groupDelayMs }?.times(1.15) ?: 35.0)
        val step = (top / 4.0).coerceAtLeast(5.0)
        Triple(0.0, top, listOf(0.0, step, step * 2, step * 3, top))
      }
    }

  val accentColor =
    when (metric) {
      ChartMetric.SPL -> CadCyan
      ChartMetric.EXCURSION -> CadAmber
      ChartMetric.PORT_VELOCITY -> CadEmerald
      ChartMetric.IMPEDANCE -> Color(0xFFA78BFA)
      ChartMetric.GROUP_DELAY -> Color(0xFF38BDF8)
    }

  Box(
    modifier =
      modifier
        .clip(RoundedCornerShape(16.dp))
        .background(CadObsidian)
        .border(1.dp, CadOutline, RoundedCornerShape(16.dp))
        .padding(8.dp)
        .testTag("acoustic_chart_canvas")
  ) {
    Canvas(
      modifier =
        Modifier.fillMaxSize()
          .pointerInput(Unit) {
            detectTapGestures { offset ->
              val padLeft = 42.dp.toPx()
              val padRight = 14.dp.toPx()
              val plotW = (size.width - padLeft - padRight).coerceAtLeast(1f)
              val frac = ((offset.x - padLeft) / plotW).coerceIn(0f, 1f)
              val freq = fMin * (fMax / fMin).pow(frac.toDouble())
              onSelectFrequency(freq)
            }
          }
          .pointerInput(Unit) {
            detectDragGestures { change, _ ->
              change.consume()
              val padLeft = 42.dp.toPx()
              val padRight = 14.dp.toPx()
              val plotW = (size.width - padLeft - padRight).coerceAtLeast(1f)
              val frac = ((change.position.x - padLeft) / plotW).coerceIn(0f, 1f)
              val freq = fMin * (fMax / fMin).pow(frac.toDouble())
              onSelectFrequency(freq)
            }
          }
    ) {
      val padLeft = 40.dp.toPx()
      val padRight = 12.dp.toPx()
      val padTop = 14.dp.toPx()
      val padBottom = 24.dp.toPx()

      val plotW = (size.width - padLeft - padRight).coerceAtLeast(10f)
      val plotH = (size.height - padTop - padBottom).coerceAtLeast(10f)

      fun freqToX(f: Double): Float {
        val ratio = ((ln(f.coerceIn(fMin, fMax)) - logMin) / (logMax - logMin)).toFloat()
        return padLeft + ratio * plotW
      }

      fun valToY(v: Double): Float {
        val ratio = ((v - yMin) / (yMax - yMin).coerceAtLeast(1e-5)).coerceIn(0.0, 1.0).toFloat()
        return padTop + plotH - ratio * plotH
      }

      // Logarithmic vertical frequency grid lines
      val freqTicks = listOf(15.0, 20.0, 30.0, 40.0, 50.0, 70.0, 100.0, 150.0, 200.0)
      for (fTick in freqTicks) {
        val x = freqToX(fTick)
        drawLine(
          color = CadOutline.copy(alpha = 0.45f),
          start = Offset(x, padTop),
          end = Offset(x, padTop + plotH),
          strokeWidth = 1.0f,
        )
        if (fTick in listOf(15.0, 20.0, 30.0, 50.0, 100.0, 200.0)) {
          val lbl = if (fTick >= 1000) "${(fTick / 1000).toInt()}k" else "${fTick.toInt()}"
          val tm =
            textMeasurer.measure(
              lbl,
              TextStyle(fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = CadTextMuted),
            )
          drawText(tm, topLeft = Offset(x - tm.size.width / 2f, padTop + plotH + 5f))
        }
      }

      // Horizontal value grid lines
      for (yv in yGridLines) {
        val y = valToY(yv)
        val isZeroOrRef =
          (metric == ChartMetric.SPL && (yv == 0.0 || yv == -3.0)) ||
            (metric == ChartMetric.PORT_VELOCITY && (yv == 17.0 || yv == 25.0))
        val lineCol =
          when {
            metric == ChartMetric.SPL && yv == -3.0 -> CadAmber.copy(alpha = 0.55f)
            metric == ChartMetric.PORT_VELOCITY && yv == 17.0 -> CadAmber.copy(alpha = 0.65f)
            metric == ChartMetric.PORT_VELOCITY && yv == 25.0 -> CadRose.copy(alpha = 0.65f)
            else -> CadOutline.copy(alpha = 0.45f)
          }
        drawLine(
          color = lineCol,
          start = Offset(padLeft, y),
          end = Offset(padLeft + plotW, y),
          strokeWidth = if (isZeroOrRef) 1.4f else 1.0f,
          pathEffect =
            if (isZeroOrRef) PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f) else null,
        )
        val label =
          if (yv % 1.0 == 0.0) "${yv.toInt()}" else String.format(java.util.Locale.US, "%.1f", yv)
        val tm =
          textMeasurer.measure(
            label,
            TextStyle(fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = CadTextMuted),
          )
        drawText(tm, topLeft = Offset(padLeft - tm.size.width - 6f, y - tm.size.height / 2f))
      }

      // Xmax reference limit line on Excursion chart
      if (metric == ChartMetric.EXCURSION) {
        val yXmax = valToY(xmaxMm)
        drawLine(
          color = CadRose.copy(alpha = 0.85f),
          start = Offset(padLeft, yXmax),
          end = Offset(padLeft + plotW, yXmax),
          strokeWidth = 1.8f,
          pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
        )
        val tm =
          textMeasurer.measure(
            "Xmax ${String.format(java.util.Locale.US, "%.1f", xmaxMm)}mm",
            TextStyle(
              fontFamily = JetBrainsMonoFamily,
              fontSize = 9.sp,
              fontWeight = FontWeight.Bold,
              color = CadRose,
            ),
          )
        drawText(tm, topLeft = Offset(padLeft + 6f, (yXmax - tm.size.height - 3f).coerceAtLeast(padTop)))
      }

      // Tuning frequency Fb marker line
      val xFb = freqToX(tuningFreqHz)
      drawLine(
        color = CadEmerald.copy(alpha = 0.7f),
        start = Offset(xFb, padTop),
        end = Offset(xFb, padTop + plotH),
        strokeWidth = 1.4f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f),
      )
      val fbLabel =
        textMeasurer.measure(
          "Fb ${tuningFreqHz.toInt()}Hz",
          TextStyle(
            fontFamily = JetBrainsMonoFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            color = CadEmerald,
          ),
        )
      drawText(fbLabel, topLeft = Offset((xFb + 4f).coerceAtMost(padLeft + plotW - fbLabel.size.width), padTop + 2f))

      // F3 marker dot on SPL chart
      if (metric == ChartMetric.SPL && f3Hz in fMin..fMax) {
        val xF3 = freqToX(f3Hz)
        val yF3 = valToY(-3.0)
        drawCircle(color = CadAmber, radius = 5.5f, center = Offset(xF3, yF3))
      }

      // Main response curve + area gradient fill
      if (curve.isNotEmpty()) {
        val linePath = Path()
        val fillPath = Path()

        curve.forEachIndexed { idx, pt ->
          val v =
            when (metric) {
              ChartMetric.SPL -> pt.splDb
              ChartMetric.EXCURSION -> pt.excursionMm
              ChartMetric.PORT_VELOCITY -> pt.portVelocityMs
              ChartMetric.IMPEDANCE -> pt.impedanceOhms
              ChartMetric.GROUP_DELAY -> pt.groupDelayMs
            }
          val x = freqToX(pt.freqHz)
          val y = valToY(v)
          if (idx == 0) {
            linePath.moveTo(x, y)
            fillPath.moveTo(x, padTop + plotH)
            fillPath.lineTo(x, y)
          } else {
            linePath.lineTo(x, y)
            fillPath.lineTo(x, y)
          }
        }
        val lastX = freqToX(curve.last().freqHz)
        fillPath.lineTo(lastX, padTop + plotH)
        fillPath.close()

        drawPath(
          path = fillPath,
          brush =
            Brush.verticalGradient(
              colors = listOf(accentColor.copy(alpha = 0.28f), accentColor.copy(alpha = 0.02f)),
              startY = padTop,
              endY = padTop + plotH,
            ),
        )
        drawPath(
          path = linePath,
          color = accentColor,
          style = Stroke(width = 3.0f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Inspected frequency crosshair
        val closest = curve.minByOrNull { kotlin.math.abs(it.freqHz - inspectedFreqHz) }
        if (closest != null) {
          val cx = freqToX(closest.freqHz)
          val cv =
            when (metric) {
              ChartMetric.SPL -> closest.splDb
              ChartMetric.EXCURSION -> closest.excursionMm
              ChartMetric.PORT_VELOCITY -> closest.portVelocityMs
              ChartMetric.IMPEDANCE -> closest.impedanceOhms
              ChartMetric.GROUP_DELAY -> closest.groupDelayMs
            }
          val cy = valToY(cv)

          drawLine(
            color = CadTextPrimary.copy(alpha = 0.45f),
            start = Offset(cx, padTop),
            end = Offset(cx, padTop + plotH),
            strokeWidth = 1.4f,
          )
          drawCircle(color = CadPanel, radius = 7.5f, center = Offset(cx, cy))
          drawCircle(color = accentColor, radius = 5.0f, center = Offset(cx, cy))
        }
      }
    }
  }
}
