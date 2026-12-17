package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.Formatters
import com.example.model.ChartMetric
import com.example.ui.charts.InteractiveAcousticChart
import com.example.ui.theme.CadAmber
import com.example.ui.theme.CadCyan
import com.example.ui.theme.CadCyanContainer
import com.example.ui.theme.CadEmerald
import com.example.ui.theme.CadOutline
import com.example.ui.theme.CadPanel
import com.example.ui.theme.CadRose
import com.example.ui.theme.CadTextSecondary
import com.example.viewmodel.CadUiState
import com.example.viewmodel.CadViewModel
import kotlin.math.abs

@Composable
fun AcousticsScreen(
  state: CadUiState,
  viewModel: CadViewModel,
  modifier: Modifier = Modifier,
) {
  val metrics = state.computed.metrics
  val inspected =
    metrics.curve.minByOrNull { abs(it.freqHz - state.inspectedFreqHz) }
      ?: metrics.curve.first()

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(14.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Chart Metric Selector
    item {
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        ChartMetric.entries.forEach { metric ->
          val selected = state.selectedChartMetric == metric
          FilterChip(
            selected = selected,
            onClick = { viewModel.selectChartMetric(metric) },
            label = { Text(metric.label) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = CadCyanContainer,
                selectedLabelColor = CadCyan,
              ),
            modifier = Modifier.testTag("chart_tab_${metric.name.lowercase()}"),
          )
        }
      }
    }

    // Touch-scrubbing live inspector bar
    item {
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = CadPanel,
        border = BorderStroke(1.dp, CadOutline),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = "Cursor @ ${Formatters.fmt(inspected.freqHz, 1)} Hz",
              style = MaterialTheme.typography.titleSmall,
              color = CadCyan,
            )
            Text(
              text = "Tap or drag chart to inspect frequency",
              style = MaterialTheme.typography.bodySmall,
              color = CadTextSecondary,
            )
          }
          Column(horizontalAlignment = Alignment.End) {
            val valStr =
              when (state.selectedChartMetric) {
                ChartMetric.SPL ->
                  "${Formatters.fmt(inspected.splDb, 1)} dB (${Formatters.fmt(inspected.splAbsoluteDb, 1)} dB SPL)"
                ChartMetric.EXCURSION -> "${Formatters.fmt(inspected.excursionMm, 2)} mm"
                ChartMetric.PORT_VELOCITY ->
                  Formatters.velocity(inspected.portVelocityMs, state.unitSystem)
                ChartMetric.IMPEDANCE -> "${Formatters.fmt(inspected.impedanceOhms, 1)} Ω"
                ChartMetric.GROUP_DELAY -> "${Formatters.fmt(inspected.groupDelayMs, 1)} ms"
              }
            Text(
              text = valStr,
              style =
                MaterialTheme.typography.labelLarge.copy(
                  fontFamily = MaterialTheme.typography.labelMedium.fontFamily,
                  fontWeight = FontWeight.Bold,
                ),
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Power: ${state.design.inputPowerWatts.toInt()} W RMS",
              style = MaterialTheme.typography.labelSmall,
              color = CadAmber,
            )
          }
        }
      }
    }

    // Main Interactive Logarithmic Acoustic Chart
    item {
      InteractiveAcousticChart(
        curve = metrics.curve,
        metric = state.selectedChartMetric,
        tuningFreqHz = state.design.tuningFreqHz,
        f3Hz = metrics.f3Hz,
        xmaxMm = state.driver.xmaxMm,
        inspectedFreqHz = state.inspectedFreqHz,
        onSelectFrequency = viewModel::setInspectedFrequency,
        modifier = Modifier.fillMaxWidth().height(265.dp),
      )
    }

    // Input Power Slider (directly updates Excursion, Port Velocity, and Max SPL!)
    item {
      ParameterSliderCard(
        label = "Amplifier Drive Power",
        value = state.design.inputPowerWatts,
        formattedValue = "${state.design.inputPowerWatts.toInt()} W",
        minValue = 10.0,
        maxValue = (state.driver.peWatts * 1.5).coerceAtLeast(300.0),
        step = 10.0,
        unitSuffix = "W",
        testTagPrefix = "drive_power",
        accentColor = CadAmber,
        description = "Driver thermal limit Pe: ${state.driver.peWatts.toInt()} W RMS",
        onValueChange = { p -> viewModel.updateDesign(false) { it.copy(inputPowerWatts = p) } },
      )
    }

    if (state.computed.warnings.isNotEmpty()) {
      item { EngineeringAlertBanner(warnings = state.computed.warnings) }
    }

    // Comprehensive Acoustic Summary Grid
    item {
      Text("Acoustic Performance Telemetry", style = MaterialTheme.typography.titleMedium)
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        MetricTelemetryTile(
          label = "F3 / F6 / F10",
          value = "${Formatters.fmt(metrics.f3Hz, 1)} Hz",
          subtitle =
            "F6 ${Formatters.fmt(metrics.f6Hz, 1)} • F10 ${Formatters.fmt(metrics.f10Hz, 1)} Hz",
          accent = CadCyan,
          modifier = Modifier.weight(1f),
        )
        MetricTelemetryTile(
          label = "Max SPL @ ${state.design.inputPowerWatts.toInt()}W",
          value = "${Formatters.fmt(metrics.maxSplAtPowerDb, 1)} dB",
          subtitle = "Passband peak +${Formatters.fmt(metrics.peakRippleDb.coerceAtLeast(0.0), 1)} dB",
          accent = CadEmerald,
          modifier = Modifier.weight(1f),
        )
      }
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        MetricTelemetryTile(
          label = "Peak Excursion",
          value = "${Formatters.fmt(metrics.peakExcursionMm, 1)} mm",
          subtitle =
            "Xmax ${Formatters.fmt(state.driver.xmaxMm, 1)} mm @ ${metrics.peakExcursionFreqHz.toInt()} Hz",
          accent = if (metrics.isOverExcursionRisk) CadRose else CadAmber,
          modifier = Modifier.weight(1f),
        )
        MetricTelemetryTile(
          label = "Peak Port Velocity",
          value = Formatters.velocity(metrics.peakPortVelocityMs, state.unitSystem),
          subtitle =
            "Mach ${Formatters.fmt(metrics.peakPortMach, 3)} @ ${metrics.peakPortVelocityFreqHz.toInt()} Hz",
          accent = if (metrics.isChuffingRisk) CadRose else CadEmerald,
          modifier = Modifier.weight(1f),
        )
      }
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        MetricTelemetryTile(
          label = "Peak Group Delay",
          value = "${Formatters.fmt(metrics.peakGroupDelayMs, 1)} ms",
          subtitle = "Transient phase alignment",
          accent = CadCyan,
          modifier = Modifier.weight(1f),
        )
        MetricTelemetryTile(
          label = "Min Impedance",
          value = "${Formatters.fmt(metrics.minImpedanceOhms, 1)} Ω",
          subtitle = "Pipe res: ${state.computed.port.firstPipeResonanceHz.toInt()} Hz",
          accent = CadAmber,
          modifier = Modifier.weight(1f),
        )
      }
    }

    item { Spacer(modifier = Modifier.height(12.dp)) }
  }
}
