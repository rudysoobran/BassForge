package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.Formatters
import com.example.model.PortType
import com.example.ui.theme.CadAmber
import com.example.ui.theme.CadCyan
import com.example.ui.theme.CadEmerald
import com.example.ui.theme.CadObsidian
import com.example.ui.theme.CadOutline
import com.example.ui.theme.CadPanel
import com.example.ui.theme.CadPanelElevated
import com.example.ui.theme.CadTextMuted
import com.example.ui.theme.CadTextSecondary
import com.example.viewmodel.CadUiState
import kotlinx.coroutines.launch

@Composable
fun CutSheetScreen(
  state: CadUiState,
  snackbarHostState: SnackbarHostState,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val clipboard = LocalClipboardManager.current
  val scope = rememberCoroutineScope()

  val dim = state.computed.dimensions
  val port = state.computed.port
  val metrics = state.computed.metrics

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(14.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Export / Share Action Row
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = {
            val summary = buildExportSummary(state)
            val sendIntent =
              Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "BassForge Cabinet Spec — ${state.driver.name}")
                putExtra(Intent.EXTRA_TEXT, summary)
              }
            context.startActivity(Intent.createChooser(sendIntent, "Share Enclosure Spec"))
          },
          colors = ButtonDefaults.buttonColors(containerColor = CadCyan, contentColor = CadObsidian),
          modifier = Modifier.weight(1f).testTag("share_spec_button"),
        ) {
          Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Share Spec")
        }
        OutlinedButton(
          onClick = {
            clipboard.setText(AnnotatedString(buildExportSummary(state)))
            scope.launch {
              snackbarHostState.showSnackbar("Cabinet cut sheet copied to clipboard")
            }
          },
          border = BorderStroke(1.dp, CadCyan),
          modifier = Modifier.weight(1f).testTag("copy_spec_button"),
        ) {
          Icon(
            Icons.Rounded.ContentCopy,
            contentDescription = null,
            tint = CadCyan,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text("Copy Spec", color = CadCyan)
        }
      }
    }

    // External & Internal Envelope Dimensions
    item {
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = CadPanel,
        border = BorderStroke(1.dp, CadOutline),
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Text("Cabinet Dimensions Summary", style = MaterialTheme.typography.titleMedium)
          Spacer(modifier = Modifier.height(10.dp))
          DimensionSpecRow(
            "External (W × H × D)",
            "${Formatters.length(dim.externalWidthMm, state.unitSystem)} × ${Formatters.length(dim.externalHeightMm, state.unitSystem)} × ${Formatters.length(dim.externalDepthMm, state.unitSystem)}",
            highlight = true,
          )
          DimensionSpecRow(
            "Internal (W × H × D)",
            "${Formatters.length(dim.internalWidthMm, state.unitSystem)} × ${Formatters.length(dim.internalHeightMm, state.unitSystem)} × ${Formatters.length(dim.internalDepthMm, state.unitSystem)}",
          )
          DimensionSpecRow(
            "Wall Thickness",
            Formatters.length(dim.wallThicknessMm, state.unitSystem),
          )
          DimensionSpecRow(
            "Estimated Weight",
            Formatters.weight(dim.approxWeightKg, state.unitSystem),
          )
          DimensionSpecRow(
            "Board Surface Area",
            "${Formatters.fmt(dim.surfaceAreaM2, 2)} m²",
          )
        }
      }
    }

    // Volume Breakdown Accounting
    item {
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = CadPanel,
        border = BorderStroke(1.dp, CadOutline),
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Text("Acoustic Volume Accounting", style = MaterialTheme.typography.titleMedium)
          Spacer(modifier = Modifier.height(10.dp))
          DimensionSpecRow(
            "Net Acoustic Volume (Vb)",
            Formatters.volume(dim.netVolumeLiters, state.unitSystem),
            highlight = true,
          )
          DimensionSpecRow(
            "Driver Displacement",
            "+ ${Formatters.volume(dim.driverDisplacementLiters, state.unitSystem)}",
          )
          DimensionSpecRow(
            "Port & Wall Displacement",
            "+ ${Formatters.volume(dim.portDisplacementLiters, state.unitSystem)}",
          )
          DimensionSpecRow(
            "Internal Bracing",
            "+ ${Formatters.volume(dim.bracingDisplacementLiters, state.unitSystem)}",
          )
          HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = CadOutline)
          DimensionSpecRow(
            "Total Gross Internal Volume",
            Formatters.volume(dim.grossVolumeLiters, state.unitSystem),
            accent = CadAmber,
          )
        }
      }
    }

    // Port & Baffle Cutout Details
    item {
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = CadPanel,
        border = BorderStroke(1.dp, CadOutline),
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Text("Port & Baffle Machining", style = MaterialTheme.typography.titleMedium)
          Spacer(modifier = Modifier.height(10.dp))
          DimensionSpecRow(
            "Driver Cutout Ø",
            Formatters.length(state.driver.cutoutDiameterMm, state.unitSystem),
            accent = CadAmber,
          )
          DimensionSpecRow(
            "Tuning Frequency (Fb / F3)",
            "${Formatters.fmt(state.design.tuningFreqHz, 1)} Hz / ${Formatters.fmt(metrics.f3Hz, 1)} Hz",
          )
          if (port.type == PortType.SLOT) {
            DimensionSpecRow(
              "Slot Opening (W × H)",
              "${Formatters.length(port.slotWidthMm, state.unitSystem)} × ${Formatters.length(port.slotHeightMm, state.unitSystem)}",
            )
            DimensionSpecRow(
              "Physical Slot Length",
              "${Formatters.length(port.physicalLengthMm, state.unitSystem)}${if (port.isFolded) " (90° L-Fold)" else ""}",
              accent = CadEmerald,
            )
          } else {
            DimensionSpecRow(
              "Round Port Cutout",
              "${port.roundCount} × Ø ${Formatters.length(port.roundDiameterMm, state.unitSystem)}",
            )
            DimensionSpecRow(
              "Tube Physical Length",
              Formatters.length(port.physicalLengthMm, state.unitSystem),
              accent = CadEmerald,
            )
          }
        }
      }
    }

    // CNC Panel Cut List
    item {
      Text("CNC Panel Cut List (Butt-Joint)", style = MaterialTheme.typography.titleMedium)
    }

    items(state.computed.cutSheet) { panel ->
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = CadPanelElevated,
        border = BorderStroke(1.dp, CadOutline),
        modifier = Modifier.fillMaxWidth().testTag("cutsheet_panel_${panel.name}"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Surface(
                shape = MaterialTheme.shapes.extraSmall,
                color = CadCyan.copy(alpha = 0.16f),
              ) {
                Text(
                  text = "${panel.quantity}×",
                  style = MaterialTheme.typography.labelMedium,
                  color = CadCyan,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
              }
              Spacer(modifier = Modifier.width(8.dp))
              Text(panel.name, style = MaterialTheme.typography.titleSmall)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(panel.notes, style = MaterialTheme.typography.bodySmall, color = CadTextMuted)
          }
          Spacer(modifier = Modifier.width(8.dp))
          Column(horizontalAlignment = Alignment.End) {
            Text(
              text =
                "${Formatters.length(panel.widthMm, state.unitSystem)} × ${Formatters.length(panel.heightMm, state.unitSystem)}",
              style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = MaterialTheme.typography.labelMedium.fontFamily,
                fontWeight = FontWeight.Bold,
              ),
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "t = ${Formatters.length(panel.thicknessMm, state.unitSystem)}",
              style = MaterialTheme.typography.labelSmall,
              color = CadTextSecondary,
            )
          }
        }
      }
    }

    item { Spacer(modifier = Modifier.height(12.dp)) }
  }
}

@Composable
private fun DimensionSpecRow(
  label: String,
  value: String,
  highlight: Boolean = false,
  accent: androidx.compose.ui.graphics.Color = CadCyan,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(text = label, style = MaterialTheme.typography.bodyMedium, color = CadTextSecondary)
    Text(
      text = value,
      style =
        MaterialTheme.typography.labelMedium.copy(
          fontWeight = if (highlight) FontWeight.Bold else FontWeight.Medium
        ),
      color = if (highlight || accent != CadCyan) accent else MaterialTheme.colorScheme.onSurface,
    )
  }
}

private fun buildExportSummary(state: CadUiState): String {
  val d = state.driver
  val dim = state.computed.dimensions
  val port = state.computed.port
  val m = state.computed.metrics
  val u = state.unitSystem
  return buildString {
    appendLine("=== BassForge Vented Enclosure Spec ===")
    appendLine("Driver: ${d.name}")
    appendLine(
      "T/S: Fs=${d.fsHz}Hz, Qts=${d.qts}, Qes=${d.qes}, Vas=${d.vasLiters}L, Xmax=${d.xmaxMm}mm"
    )
    appendLine()
    appendLine("Acoustic Targets:")
    appendLine("- Net Volume (Vb): ${Formatters.volume(dim.netVolumeLiters, u)}")
    appendLine("- Gross Volume: ${Formatters.volume(dim.grossVolumeLiters, u)}")
    appendLine("- Tuning (Fb): ${Formatters.fmt(state.design.tuningFreqHz, 1)} Hz")
    appendLine("- F3 (-3dB): ${Formatters.fmt(m.f3Hz, 1)} Hz")
    appendLine("- Peak Port Vel: ${Formatters.velocity(m.peakPortVelocityMs, u)} @ ${state.design.inputPowerWatts.toInt()}W")
    appendLine()
    appendLine("External Dimensions (W x H x D):")
    appendLine(
      "${Formatters.length(dim.externalWidthMm, u)} x ${Formatters.length(dim.externalHeightMm, u)} x ${Formatters.length(dim.externalDepthMm, u)}"
    )
    appendLine("Wall Thickness: ${Formatters.length(dim.wallThicknessMm, u)}")
    appendLine("Port Length: ${Formatters.length(port.physicalLengthMm, u)} (${port.type.label})")
    appendLine()
    appendLine("Cut Sheet:")
    state.computed.cutSheet.forEach { panel ->
      appendLine(
        "- ${panel.quantity}x ${panel.name}: ${Formatters.length(panel.widthMm, u)} x ${Formatters.length(panel.heightMm, u)} (t=${Formatters.length(panel.thicknessMm, u)}) | ${panel.notes}"
      )
    }
  }
}
