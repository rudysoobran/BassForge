package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.Formatters
import com.example.model.AlignmentType
import com.example.model.AspectPreset
import com.example.model.BoxDamping
import com.example.model.CameraPreset
import com.example.model.DimensionMode
import com.example.model.PortType
import com.example.model.ViewMode3D
import com.example.ui.cad3d.Cabinet3DViewport
import com.example.ui.theme.CadAmber
import com.example.ui.theme.CadCyan
import com.example.ui.theme.CadCyanContainer
import com.example.ui.theme.CadEmerald
import com.example.ui.theme.CadOutline
import com.example.ui.theme.CadPanel
import com.example.ui.theme.CadRose
import com.example.ui.theme.CadSlate
import com.example.ui.theme.CadTextSecondary
import com.example.viewmodel.CadUiState
import com.example.viewmodel.CadViewModel

@Composable
fun ModelScreen(
  state: CadUiState,
  viewModel: CadViewModel,
  isWideLayout: Boolean,
  modifier: Modifier = Modifier,
) {
  if (isWideLayout) {
    Row(modifier = modifier.fillMaxSize()) {
      Box(modifier = Modifier.weight(1.15f).fillMaxHeight().padding(12.dp)) {
        ViewportSection(state = state, viewModel = viewModel, modifier = Modifier.fillMaxSize())
      }
      Box(modifier = Modifier.weight(0.85f).fillMaxHeight()) {
        ControlsList(state = state, viewModel = viewModel)
      }
    }
  } else {
    Column(modifier = modifier.fillMaxSize()) {
      Box(
        modifier =
          Modifier.fillMaxWidth().height(315.dp).padding(horizontal = 12.dp, vertical = 6.dp)
      ) {
        ViewportSection(state = state, viewModel = viewModel, modifier = Modifier.fillMaxSize())
      }
      ControlsList(state = state, viewModel = viewModel, modifier = Modifier.weight(1f))
    }
  }
}

@Composable
private fun ViewportSection(
  state: CadUiState,
  viewModel: CadViewModel,
  modifier: Modifier = Modifier,
) {
  val dim = state.computed.dimensions
  val port = state.computed.port
  val metrics = state.computed.metrics

  Surface(
    modifier = modifier.testTag("viewport_3d_card"),
    shape = MaterialTheme.shapes.large,
    color = CadSlate,
    border = BorderStroke(1.dp, CadOutline),
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      Cabinet3DViewport(
        dimensions = dim,
        port = port,
        driver = state.driver,
        peakPortVelocityMs = metrics.peakPortVelocityMs,
        viewMode = state.viewMode3D,
        unitSystem = state.unitSystem,
        showDimensions = state.showDimensions3D,
        isAcousticPulseActive = state.isAcousticPulseActive,
        yawDeg = state.cameraYawDeg,
        pitchDeg = state.cameraPitchDeg,
        zoom = state.cameraZoom,
        onOrbit = viewModel::orbitCamera,
        onZoom = viewModel::zoomCamera,
        modifier = Modifier.fillMaxSize(),
      )

      // Top overlay: 3D View Mode chips + action toggles
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .align(Alignment.TopCenter)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          ViewMode3D.entries.forEach { mode ->
            val selected = state.viewMode3D == mode
            FilterChip(
              selected = selected,
              onClick = { viewModel.setViewMode3D(mode) },
              label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
              colors =
                FilterChipDefaults.filterChipColors(
                  containerColor = CadPanel.copy(alpha = 0.86f),
                  selectedContainerColor = CadCyanContainer,
                  selectedLabelColor = CadCyan,
                ),
              modifier = Modifier.testTag("view_mode_${mode.name.lowercase()}"),
            )
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = viewModel::toggleDimensions3D,
            modifier = Modifier.testTag("toggle_dimensions_3d"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Straighten,
              contentDescription = "Toggle 3D dimension callouts",
              tint = if (state.showDimensions3D) CadCyan else CadTextSecondary,
              modifier = Modifier.size(20.dp),
            )
          }
          IconButton(
            onClick = viewModel::toggleAcousticPulse,
            modifier = Modifier.testTag("toggle_acoustic_pulse"),
          ) {
            Icon(
              imageVector =
                if (state.isAcousticPulseActive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = "Toggle acoustic airflow simulation",
              tint = if (state.isAcousticPulseActive) CadAmber else CadTextSecondary,
              modifier = Modifier.size(20.dp),
            )
          }
          IconButton(
            onClick = { viewModel.applyCameraPreset(CameraPreset.ISO) },
            modifier = Modifier.testTag("reset_camera_3d"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = "Reset 3D camera",
              tint = CadTextSecondary,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }

      // Bottom-right camera presets + quick telemetry pill
      Row(
        modifier =
          Modifier.align(Alignment.BottomEnd).padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        CameraPreset.entries.forEach { preset ->
          FilterChip(
            selected =
              kotlin.math.abs(state.cameraYawDeg - preset.yawDeg) < 4f &&
                kotlin.math.abs(state.cameraPitchDeg - preset.pitchDeg) < 4f,
            onClick = { viewModel.applyCameraPreset(preset) },
            label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) },
            colors =
              FilterChipDefaults.filterChipColors(
                containerColor = CadPanel.copy(alpha = 0.86f),
                selectedContainerColor = CadCyanContainer,
                selectedLabelColor = CadCyan,
              ),
            modifier = Modifier.testTag("cam_preset_${preset.name.lowercase()}"),
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ControlsList(
  state: CadUiState,
  viewModel: CadViewModel,
  modifier: Modifier = Modifier,
) {
  val dim = state.computed.dimensions
  val port = state.computed.port
  val metrics = state.computed.metrics

  LazyColumn(
    modifier = modifier.fillMaxWidth(),
    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // 1. Live Telemetry Strip
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        MetricTelemetryTile(
          label = "Net / Gross Vol",
          value = Formatters.volume(dim.netVolumeLiters, state.unitSystem),
          subtitle = "Gross ${Formatters.volume(dim.grossVolumeLiters, state.unitSystem)}",
          accent = CadCyan,
          modifier = Modifier.weight(1f),
        )
        MetricTelemetryTile(
          label = "F3 (-3 dB)",
          value = "${Formatters.fmt(metrics.f3Hz, 1)} Hz",
          subtitle = "Fb ${Formatters.fmt(state.design.tuningFreqHz, 1)} Hz",
          accent = CadEmerald,
          modifier = Modifier.weight(1f),
        )
        MetricTelemetryTile(
          label = "Port Air Vel",
          value = Formatters.velocity(metrics.peakPortVelocityMs, state.unitSystem),
          subtitle = "Mach ${Formatters.fmt(metrics.peakPortMach, 3)}",
          accent =
            when {
              metrics.peakPortVelocityMs > 22.0 -> CadRose
              metrics.peakPortVelocityMs > 15.0 -> CadAmber
              else -> CadEmerald
            },
          modifier = Modifier.weight(1f),
        )
      }
    }

    // 2. Engineering Warnings if any
    if (state.computed.warnings.isNotEmpty()) {
      item {
        EngineeringAlertBanner(warnings = state.computed.warnings)
      }
    }

    // 3. Alignment Quick Solver
    item {
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = CadPanel,
        border = BorderStroke(1.dp, CadOutline),
      ) {
        Column(modifier = Modifier.padding(12.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Rounded.Tune,
              contentDescription = null,
              tint = CadCyan,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Enclosure Alignment", style = MaterialTheme.typography.titleSmall)
          }
          Spacer(modifier = Modifier.height(8.dp))
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            AlignmentType.entries.forEach { alignment ->
              val selected = state.design.alignment == alignment
              FilterChip(
                selected = selected,
                onClick = { viewModel.applyAlignment(alignment) },
                label = { Text(alignment.label) },
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = CadCyanContainer,
                    selectedLabelColor = CadCyan,
                  ),
                modifier = Modifier.testTag("alignment_${alignment.name.lowercase()}"),
              )
            }
          }
          Text(
            text = state.design.alignment.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = CadTextSecondary,
          )
        }
      }
    }

    // 4. Dimension Mode (Target Volume vs Editable W x H x D)
    item {
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = CadPanel,
        border = BorderStroke(1.dp, CadOutline),
      ) {
        Column(modifier = Modifier.padding(12.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Rounded.Straighten,
              contentDescription = null,
              tint = CadCyan,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Enclosure Sizing Mode", style = MaterialTheme.typography.titleSmall)
          }
          Spacer(modifier = Modifier.height(8.dp))
          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            DimensionMode.entries.forEachIndexed { idx, mode ->
              SegmentedButton(
                selected = state.design.dimensionMode == mode,
                onClick = { viewModel.setDimensionMode(mode) },
                shape = SegmentedButtonDefaults.itemShape(idx, DimensionMode.entries.size),
                modifier = Modifier.testTag("dim_mode_${mode.name.lowercase()}"),
              ) {
                Text(mode.label)
              }
            }
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text =
              if (state.design.dimensionMode == DimensionMode.MANUAL_DIMENSIONS) {
                "Calculated Net Vb: ${Formatters.volume(dim.netVolumeLiters, state.unitSystem)} (Gross ${Formatters.volume(dim.grossVolumeLiters, state.unitSystem)}) • F3 ${Formatters.fmt(metrics.f3Hz, 1)} Hz"
              } else {
                "External W×H×D: ${Formatters.lengthShort(dim.externalWidthMm, state.unitSystem)} × ${Formatters.lengthShort(dim.externalHeightMm, state.unitSystem)} × ${Formatters.lengthShort(dim.externalDepthMm, state.unitSystem)}"
              },
            style = MaterialTheme.typography.labelSmall,
            color = CadCyan,
          )
        }
      }
    }

    if (state.design.dimensionMode == DimensionMode.BY_VOLUME) {
      item {
        val isImp = state.unitSystem == com.example.model.UnitSystem.IMPERIAL
        ParameterSliderCard(
          label = "Net Internal Volume (Vb)",
          value = Formatters.litersToDisplay(state.design.netVolumeLiters, state.unitSystem),
          formattedValue = Formatters.volume(state.design.netVolumeLiters, state.unitSystem),
          minValue = if (isImp) 0.18 else 5.0,
          maxValue = if (isImp) 12.36 else 350.0,
          step = if (isImp) 0.05 else 0.5,
          unitSuffix = if (isImp) "ft³" else "L",
          testTagPrefix = "vb",
          accentColor = CadCyan,
          description = "Acoustic air volume excluding driver, port & brace",
          onValueChange = { disp ->
            val liters = Formatters.displayToLiters(disp, state.unitSystem)
            viewModel.updateDesign { it.copy(netVolumeLiters = liters) }
          },
        )
      }
    } else {
      item {
        val isImp = state.unitSystem == com.example.model.UnitSystem.IMPERIAL
        ParameterSliderCard(
          label = "External Width (W)",
          value = Formatters.mmToDisplay(state.design.manualWidthMm, state.unitSystem),
          formattedValue = Formatters.length(state.design.manualWidthMm, state.unitSystem),
          minValue = if (isImp) 6.0 else 150.0,
          maxValue = if (isImp) 48.0 else 1200.0,
          step = if (isImp) 0.25 else 5.0,
          unitSuffix = if (isImp) "in" else "mm",
          testTagPrefix = "box_width",
          accentColor = CadCyan,
          description = "Internal width: ${Formatters.length(dim.internalWidthMm, state.unitSystem)}",
          onValueChange = { disp ->
            val mm = Formatters.displayToMm(disp, state.unitSystem)
            viewModel.updateManualDimensions(widthMm = mm)
          },
        )
      }
      item {
        val isImp = state.unitSystem == com.example.model.UnitSystem.IMPERIAL
        ParameterSliderCard(
          label = "External Height (H)",
          value = Formatters.mmToDisplay(state.design.manualHeightMm, state.unitSystem),
          formattedValue = Formatters.length(state.design.manualHeightMm, state.unitSystem),
          minValue = if (isImp) 6.0 else 150.0,
          maxValue = if (isImp) 60.0 else 1500.0,
          step = if (isImp) 0.25 else 5.0,
          unitSuffix = if (isImp) "in" else "mm",
          testTagPrefix = "box_height",
          accentColor = CadCyan,
          description = "Internal height: ${Formatters.length(dim.internalHeightMm, state.unitSystem)}",
          onValueChange = { disp ->
            val mm = Formatters.displayToMm(disp, state.unitSystem)
            viewModel.updateManualDimensions(heightMm = mm)
          },
        )
      }
      item {
        val isImp = state.unitSystem == com.example.model.UnitSystem.IMPERIAL
        ParameterSliderCard(
          label = "External Depth (D)",
          value = Formatters.mmToDisplay(state.design.manualDepthMm, state.unitSystem),
          formattedValue = Formatters.length(state.design.manualDepthMm, state.unitSystem),
          minValue = if (isImp) 6.0 else 150.0,
          maxValue = if (isImp) 48.0 else 1200.0,
          step = if (isImp) 0.25 else 5.0,
          unitSuffix = if (isImp) "in" else "mm",
          testTagPrefix = "box_depth",
          accentColor = CadAmber,
          description = "Internal depth: ${Formatters.length(dim.internalDepthMm, state.unitSystem)}",
          onValueChange = { disp ->
            val mm = Formatters.displayToMm(disp, state.unitSystem)
            viewModel.updateManualDimensions(depthMm = mm)
          },
        )
      }
    }

    item {
      ParameterSliderCard(
        label = "Port Tuning Frequency (Fb)",
        value = state.design.tuningFreqHz,
        formattedValue = "${Formatters.fmt(state.design.tuningFreqHz, 1)} Hz",
        minValue = 16.0,
        maxValue = 80.0,
        step = 0.5,
        unitSuffix = "Hz",
        testTagPrefix = "fb",
        accentColor = CadEmerald,
        description = "Helmholtz resonance target (${Formatters.length(port.physicalLengthMm, state.unitSystem)} length)",
        onValueChange = { f -> viewModel.updateDesign { it.copy(tuningFreqHz = f) } },
      )
    }

    // 5. Port Type & Geometry Configuration
    item {
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = CadPanel,
        border = BorderStroke(1.dp, CadOutline),
      ) {
        Column(modifier = Modifier.padding(12.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Rounded.Air,
              contentDescription = null,
              tint = CadAmber,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Vent / Port Architecture", style = MaterialTheme.typography.titleSmall)
          }
          Spacer(modifier = Modifier.height(8.dp))
          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            PortType.entries.forEachIndexed { idx, type ->
              SegmentedButton(
                selected = state.design.portType == type,
                onClick = { viewModel.setPortType(type) },
                shape = SegmentedButtonDefaults.itemShape(idx, PortType.entries.size),
                modifier = Modifier.testTag("port_type_${type.name.lowercase()}"),
              ) {
                Text(type.label)
              }
            }
          }
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text =
              "Port Area: ${Formatters.area(port.crossSectionAreaCm2, state.unitSystem)} • Physical Length: ${Formatters.length(port.physicalLengthMm, state.unitSystem)} • Min Rec Ø: ${Formatters.length(port.minRecommendedDiameterMm, state.unitSystem)}",
            style = MaterialTheme.typography.bodySmall,
            color = CadTextSecondary,
          )
        }
      }
    }

    if (state.design.portType == PortType.SLOT) {
      item {
        val isImp = state.unitSystem == com.example.model.UnitSystem.IMPERIAL
        ParameterSliderCard(
          label = "Slot Port Height",
          value = Formatters.mmToDisplay(state.design.slotPortHeightMm, state.unitSystem),
          formattedValue = Formatters.length(state.design.slotPortHeightMm, state.unitSystem),
          minValue = if (isImp) 0.63 else 16.0,
          maxValue = if (isImp) 4.72 else 120.0,
          step = if (isImp) 0.05 else 1.0,
          unitSuffix = if (isImp) "in" else "mm",
          testTagPrefix = "slot_height",
          accentColor = CadAmber,
          description = "Slot width: ${Formatters.length(port.slotWidthMm, state.unitSystem)}",
          onValueChange = { disp ->
            val mm = Formatters.displayToMm(disp, state.unitSystem)
            viewModel.updateDesign(false) { it.copy(slotPortHeightMm = mm) }
          },
        )
      }
      item {
        ParameterSliderCard(
          label = "Slot Width Ratio",
          value = state.design.slotPortWidthRatio * 100.0,
          formattedValue = "${(state.design.slotPortWidthRatio * 100).toInt()}%",
          minValue = 40.0,
          maxValue = 100.0,
          step = 5.0,
          unitSuffix = "%",
          testTagPrefix = "slot_width_ratio",
          accentColor = CadAmber,
          description = "Fraction of internal cabinet width",
          onValueChange = { pct ->
            viewModel.updateDesign(false) { it.copy(slotPortWidthRatio = pct / 100.0) }
          },
        )
      }
    } else {
      item {
        val isImp = state.unitSystem == com.example.model.UnitSystem.IMPERIAL
        ParameterSliderCard(
          label = "Round Port Diameter",
          value = Formatters.mmToDisplay(state.design.roundPortDiameterMm, state.unitSystem),
          formattedValue = Formatters.length(state.design.roundPortDiameterMm, state.unitSystem),
          minValue = if (isImp) 1.50 else 38.0,
          maxValue = if (isImp) 7.87 else 200.0,
          step = if (isImp) 0.10 else 2.0,
          unitSuffix = if (isImp) "in" else "mm",
          testTagPrefix = "round_diam",
          accentColor = CadAmber,
          description = "Pipe resonance: ${port.firstPipeResonanceHz.toInt()} Hz",
          onValueChange = { disp ->
            val mm = Formatters.displayToMm(disp, state.unitSystem)
            viewModel.updateDesign(false) { it.copy(roundPortDiameterMm = mm) }
          },
        )
      }
      item {
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = CadPanel,
          border = BorderStroke(1.dp, CadOutline),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text("Number of Round Ports", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf(1, 2, 3).forEach { count ->
                FilterChip(
                  selected = state.design.roundPortCount == count,
                  onClick = { viewModel.updateDesign(false) { it.copy(roundPortCount = count) } },
                  label = { Text("${count}×") },
                  modifier = Modifier.testTag("port_count_$count"),
                )
              }
            }
          }
        }
      }
    }

    // 6. Proportions (in Target Volume mode) & Damping
    item {
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = CadPanel,
        border = BorderStroke(1.dp, CadOutline),
      ) {
        Column(modifier = Modifier.padding(12.dp)) {
          if (state.design.dimensionMode == DimensionMode.BY_VOLUME) {
            Text("Cabinet Proportions (W : H : D)", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              AspectPreset.entries.forEach { preset ->
                FilterChip(
                  selected = state.design.aspectPreset == preset,
                  onClick = { viewModel.setAspectPreset(preset) },
                  label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) },
                  modifier = Modifier.testTag("aspect_${preset.name.lowercase()}"),
                )
              }
            }
            Spacer(modifier = Modifier.height(8.dp))
          }
          Text("Internal Acoustic Damping", style = MaterialTheme.typography.titleSmall)
          Spacer(modifier = Modifier.height(6.dp))
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            BoxDamping.entries.forEach { damp ->
              FilterChip(
                selected = state.design.damping == damp,
                onClick = { viewModel.setDamping(damp) },
                label = { Text(damp.label, style = MaterialTheme.typography.labelSmall) },
              )
            }
          }
        }
      }
    }

    item {
      val isImp = state.unitSystem == com.example.model.UnitSystem.IMPERIAL
      ParameterSliderCard(
        label = "Wall Thickness (MDF / Birch)",
        value = Formatters.mmToDisplay(state.design.wallThicknessMm, state.unitSystem),
        formattedValue = Formatters.length(state.design.wallThicknessMm, state.unitSystem),
        minValue = if (isImp) 0.47 else 12.0,
        maxValue = if (isImp) 1.42 else 36.0,
        step = if (isImp) 0.05 else 1.0,
        unitSuffix = if (isImp) "in" else "mm",
        testTagPrefix = "wall_thickness",
        accentColor = CadCyan,
        description = "Approx cabinet weight: ${Formatters.weight(dim.approxWeightKg, state.unitSystem)}",
        onValueChange = { disp ->
          val mm = Formatters.displayToMm(disp, state.unitSystem)
          viewModel.updateDesign(false) { it.copy(wallThicknessMm = mm) }
        },
      )
    }

    item {
      ParameterSliderCard(
        label = "Internal Bracing Allowance",
        value = state.design.bracingPercent,
        formattedValue = "${Formatters.fmt(state.design.bracingPercent, 1)}%",
        minValue = 0.0,
        maxValue = 15.0,
        step = 0.5,
        unitSuffix = "%",
        testTagPrefix = "bracing_pct",
        accentColor = CadAmber,
        description =
          "Brace displacement: ${Formatters.volume(dim.bracingDisplacementLiters, state.unitSystem)}",
        onValueChange = { b -> viewModel.updateDesign(false) { it.copy(bracingPercent = b) } },
      )
    }

    item { Spacer(modifier = Modifier.height(12.dp)) }
  }
}
