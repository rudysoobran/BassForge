package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPasteGo
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.Formatters
import com.example.engine.TsSpecParser
import com.example.model.UnitSystem
import com.example.ui.theme.CadAmber
import com.example.ui.theme.CadCyan
import com.example.ui.theme.CadCyanContainer
import com.example.ui.theme.CadEmerald
import com.example.ui.theme.CadObsidian
import com.example.ui.theme.CadOutline
import com.example.ui.theme.CadPanel
import com.example.ui.theme.CadRose
import com.example.ui.theme.CadTextMuted
import com.example.ui.theme.CadTextSecondary
import com.example.viewmodel.CadUiState
import com.example.viewmodel.CadViewModel

@Composable
fun DriverScreen(
  state: CadUiState,
  viewModel: CadViewModel,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val d = state.driver
  val u = state.unitSystem
  val isImperial = u == UnitSystem.IMPERIAL
  val ebp = d.ebp
  val ebpColor =
    when {
      ebp >= 90.0 -> CadEmerald
      ebp >= 50.0 -> CadCyan
      else -> CadAmber
    }

  var searchQuery by remember { mutableStateOf("") }
  var selectedBrand by remember { mutableStateOf("All") }
  var showImportSpecDialog by remember { mutableStateOf(false) }

  val brands = listOf("All", "Dayton", "Eminence", "SB Acoustics", "Tang Band", "B&C")
  val filteredPresets =
    remember(state.presets, searchQuery, selectedBrand) {
      state.presets.filter { preset ->
        val matchesBrand =
          selectedBrand == "All" ||
            preset.params.name.contains(selectedBrand, ignoreCase = true) ||
            preset.category.contains(selectedBrand, ignoreCase = true)
        val matchesQuery =
          searchQuery.isBlank() ||
            preset.params.name.contains(searchQuery.trim(), ignoreCase = true) ||
            preset.category.contains(searchQuery.trim(), ignoreCase = true)
        matchesBrand && matchesQuery
      }
    }

  if (showImportSpecDialog) {
    var specText by remember { mutableStateOf("") }
    val preview = remember(specText, state.driver) { TsSpecParser.parse(specText, state.driver) }
    AlertDialog(
      onDismissRequest = { showImportSpecDialog = false },
      containerColor = CadPanel,
      title = { Text("Import T/S Datasheet", style = MaterialTheme.typography.titleLarge) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text =
              "Paste speaker Thiele-Small specs copied from a manufacturer datasheet (supports Metric or Imperial units: Fs, Qts, Qes, Qms, Vas, Sd, Xmax, Pe, Re, Le, Cutout, Depth).",
            style = MaterialTheme.typography.bodySmall,
            color = CadTextSecondary,
          )
          OutlinedButton(
            onClick = {
              val q =
                Uri.encode(
                  (searchQuery.ifBlank { state.driver.name }) +
                    " Thiele Small parameters Fs Qts Vas Sd Xmax"
                )
              val intent =
                Intent(
                  Intent.ACTION_VIEW,
                  Uri.parse("https://www.google.com/search?q=$q"),
                )
              runCatching { context.startActivity(intent) }
            },
            border = BorderStroke(1.dp, CadAmber),
            modifier = Modifier.fillMaxWidth().testTag("lookup_online_specs"),
          ) {
            Icon(
              Icons.Rounded.Public,
              contentDescription = null,
              tint = CadAmber,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Search Online Datasheets", color = CadAmber)
          }
          OutlinedTextField(
            value = specText,
            onValueChange = { specText = it },
            label = { Text("Paste Manufacturer T/S Specs") },
            placeholder = {
              Text("Dayton Audio RSS265HF-4\nFs: 25.6 Hz  Qts: 0.45  Vas: 54 L\nSd: 356 cm2  Xmax: 12.3 mm")
            },
            minLines = 5,
            maxLines = 8,
            modifier = Modifier.fillMaxWidth().testTag("paste_ts_spec_input"),
          )
          if (specText.isNotBlank()) {
            Text(
              text =
                if (preview.matchedFields.isEmpty()) {
                  "No T/S fields detected yet (example: Fs: 28 Hz, Qts: 0.38, Vas: 45 L)"
                } else {
                  "Detected ${preview.matchedFields.size} specs: ${preview.matchedFields.joinToString(", ")}"
                },
              style = MaterialTheme.typography.labelSmall,
              color = if (preview.matchedFields.isEmpty()) CadAmber else CadEmerald,
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            viewModel.importParsedDriver(preview.params)
            showImportSpecDialog = false
          },
          enabled = preview.matchedFields.isNotEmpty(),
          colors = ButtonDefaults.buttonColors(containerColor = CadCyan, contentColor = CadObsidian),
          modifier = Modifier.testTag("confirm_import_ts_spec"),
        ) {
          Text("Import Specs")
        }
      },
      dismissButton = {
        TextButton(onClick = { showImportSpecDialog = false }) { Text("Cancel") }
      },
    )
  }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(14.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Selectable Metric / Imperial Unit System for Thiele-Small Parameters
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
            Text("Thiele-Small Measurement Units", style = MaterialTheme.typography.titleSmall)
          }
          Spacer(modifier = Modifier.height(8.dp))
          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            val labels = listOf("Metric (mm · cm² · L)", "Imperial (in · in² · ft³)")
            UnitSystem.entries.forEachIndexed { idx, sys ->
              SegmentedButton(
                selected = u == sys,
                onClick = { viewModel.setUnitSystem(sys) },
                shape = SegmentedButtonDefaults.itemShape(idx, UnitSystem.entries.size),
                modifier = Modifier.testTag("ts_unit_${sys.name.lowercase()}"),
              ) {
                Text(labels[idx], style = MaterialTheme.typography.labelSmall, maxLines = 1)
              }
            }
          }
        }
      }
    }

    // Verified Commercial Driver Library + Search + Paste Spec Importer
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Speaker Models (${filteredPresets.size})",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        OutlinedButton(
          onClick = { showImportSpecDialog = true },
          border = BorderStroke(1.dp, CadCyan),
          modifier = Modifier.testTag("open_paste_ts_dialog"),
        ) {
          Icon(
            imageVector = Icons.Rounded.ContentPasteGo,
            contentDescription = null,
            tint = CadCyan,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Import Spec", color = CadCyan, style = MaterialTheme.typography.labelMedium)
        }
      }
      Spacer(modifier = Modifier.height(8.dp))
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text("Search model (e.g., RSS315, Lab 12, SB17)...") },
        leadingIcon = {
          Icon(Icons.Rounded.Search, contentDescription = null, tint = CadTextSecondary)
        },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("driver_search_input"),
      )
      Spacer(modifier = Modifier.height(8.dp))
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        brands.forEach { brand ->
          FilterChip(
            selected = selectedBrand == brand,
            onClick = { selectedBrand = brand },
            label = { Text(brand, style = MaterialTheme.typography.labelSmall) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = CadCyanContainer,
                selectedLabelColor = CadCyan,
              ),
          )
        }
      }
      Spacer(modifier = Modifier.height(8.dp))
      LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(filteredPresets, key = { it.id }) { preset ->
          val selected = state.selectedPresetId == preset.id
          Surface(
            onClick = { viewModel.selectDriverPreset(preset) },
            shape = MaterialTheme.shapes.medium,
            color = if (selected) CadCyanContainer else CadPanel,
            border = BorderStroke(1.dp, if (selected) CadCyan else CadOutline),
            modifier = Modifier.width(220.dp).testTag("preset_${preset.id}"),
          ) {
            Column(modifier = Modifier.padding(12.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Rounded.Speaker,
                  contentDescription = null,
                  tint = if (selected) CadCyan else CadAmber,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = preset.category,
                  style = MaterialTheme.typography.labelSmall,
                  color = if (selected) CadCyan else CadAmber,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = preset.params.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text =
                  "Fs ${Formatters.fmt(preset.params.fsHz, 1)}Hz • Qts ${Formatters.fmt(preset.params.qts, 2)} • Vas ${Formatters.volume(preset.params.vasLiters, u)}",
                style = MaterialTheme.typography.labelSmall,
                color = CadTextSecondary,
                maxLines = 1,
              )
            }
          }
        }
      }
    }

    // Derived EBP & Sensitivity Summary
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        MetricTelemetryTile(
          label = "EBP (Fs / Qes)",
          value = Formatters.fmt(ebp, 0),
          subtitle = state.computed.metrics.ebpGuidance,
          accent = ebpColor,
          modifier = Modifier.weight(1f),
        )
        MetricTelemetryTile(
          label = "Sensitivity (1W/1m)",
          value = "${Formatters.fmt(state.computed.metrics.sensitivity1W1mDb, 1)} dB",
          subtitle = "Vd ${Formatters.displacementVolume(d.vdCm3, u)}",
          accent = CadCyan,
          modifier = Modifier.weight(1f),
        )
      }
    }

    // Core Electromechanical T/S Parameters
    item {
      Text(
        text = "Thiele-Small Electromechanical Parameters",
        style = MaterialTheme.typography.titleMedium,
      )
    }

    item {
      ParameterSliderCard(
        label = "Resonant Frequency (Fs)",
        value = d.fsHz,
        formattedValue = "${Formatters.fmt(d.fsHz, 1)} Hz",
        minValue = 16.0,
        maxValue = 90.0,
        step = 0.5,
        unitSuffix = "Hz",
        testTagPrefix = "ts_fs",
        accentColor = CadCyan,
        description = "Free-air driver resonance",
        onValueChange = { v -> viewModel.updateDriver { it.copy(fsHz = v) } },
      )
    }

    item {
      ParameterSliderCard(
        label = "Total Q Factor (Qts)",
        value = d.qts,
        formattedValue = Formatters.fmt(d.qts, 2),
        minValue = 0.18,
        maxValue = 0.85,
        step = 0.01,
        unitSuffix = "",
        testTagPrefix = "ts_qts",
        accentColor = CadCyan,
        description = "Combined electrical + mechanical damping at Fs",
        onValueChange = { v ->
          viewModel.updateDriver {
            val newQes = (v * (1.0 + v / it.qms)).coerceAtLeast(0.15)
            it.copy(qts = v, qes = newQes)
          }
        },
      )
    }

    item {
      ParameterSliderCard(
        label = "Electrical Q (Qes)",
        value = d.qes,
        formattedValue = Formatters.fmt(d.qes, 2),
        minValue = 0.18,
        maxValue = 0.95,
        step = 0.01,
        unitSuffix = "",
        testTagPrefix = "ts_qes",
        accentColor = CadEmerald,
        description = "Motor electromagnetic damping",
        onValueChange = { v ->
          viewModel.updateDriver {
            val newQts = (v * it.qms) / (v + it.qms)
            it.copy(qes = v, qts = newQts)
          }
        },
      )
    }

    item {
      ParameterSliderCard(
        label = "Equivalent Volume (Vas)",
        value = Formatters.litersToDisplay(d.vasLiters, u),
        formattedValue = Formatters.volume(d.vasLiters, u),
        minValue = if (isImperial) 0.1 else 3.0,
        maxValue = if (isImperial) 15.9 else 450.0,
        step = if (isImperial) 0.05 else 0.5,
        unitSuffix = if (isImperial) "ft³" else "L",
        testTagPrefix = "ts_vas",
        accentColor = CadAmber,
        description = "Air volume matching suspension compliance",
        onValueChange = { disp ->
          viewModel.updateDriver { it.copy(vasLiters = Formatters.displayToLiters(disp, u)) }
        },
      )
    }

    item {
      ParameterSliderCard(
        label = "Cone Surface Area (Sd)",
        value = Formatters.cm2ToDisplay(d.sdCm2, u),
        formattedValue = Formatters.area(d.sdCm2, u),
        minValue = if (isImperial) 9.3 else 60.0,
        maxValue = if (isImperial) 248.0 else 1600.0,
        step = if (isImperial) 0.5 else 5.0,
        unitSuffix = if (isImperial) "in²" else "cm²",
        testTagPrefix = "ts_sd",
        accentColor = CadCyan,
        description = "Effective radiating piston area",
        onValueChange = { disp ->
          viewModel.updateDriver { it.copy(sdCm2 = Formatters.displayToCm2(disp, u)) }
        },
      )
    }

    item {
      ParameterSliderCard(
        label = "Linear Excursion (Xmax)",
        value = Formatters.mmToDisplay(d.xmaxMm, u),
        formattedValue = Formatters.length(d.xmaxMm, u),
        minValue = if (isImperial) 0.08 else 2.0,
        maxValue = if (isImperial) 1.38 else 35.0,
        step = if (isImperial) 0.02 else 0.5,
        unitSuffix = if (isImperial) "in" else "mm",
        testTagPrefix = "ts_xmax",
        accentColor = CadRose,
        description = "One-way linear voice-coil travel limit",
        onValueChange = { disp ->
          viewModel.updateDriver { it.copy(xmaxMm = Formatters.displayToMm(disp, u)) }
        },
      )
    }

    item {
      ParameterSliderCard(
        label = "DC Resistance (Re)",
        value = d.reOhms,
        formattedValue = "${Formatters.fmt(d.reOhms, 1)} Ω",
        minValue = 1.0,
        maxValue = 16.0,
        step = 0.1,
        unitSuffix = "Ω",
        testTagPrefix = "ts_re",
        accentColor = CadTextSecondary,
        description = "Voice coil DC resistance",
        onValueChange = { v -> viewModel.updateDriver { it.copy(reOhms = v) } },
      )
    }

    item {
      Text(
        text = "Physical Driver Dimensions",
        style = MaterialTheme.typography.titleMedium,
      )
    }

    item {
      ParameterSliderCard(
        label = "Baffle Cutout Diameter",
        value = Formatters.mmToDisplay(d.cutoutDiameterMm, u),
        formattedValue = Formatters.length(d.cutoutDiameterMm, u),
        minValue = if (isImperial) 3.5 else 90.0,
        maxValue = if (isImperial) 19.0 else 480.0,
        step = if (isImperial) 0.05 else 1.0,
        unitSuffix = if (isImperial) "in" else "mm",
        testTagPrefix = "ts_cutout",
        accentColor = CadAmber,
        description = "Outer frame Ø: ${Formatters.length(d.outerDiameterMm, u)}",
        onValueChange = { disp ->
          val mm = Formatters.displayToMm(disp, u)
          viewModel.updateDriver {
            it.copy(cutoutDiameterMm = mm, outerDiameterMm = mm + 30.0)
          }
        },
      )
    }

    item {
      ParameterSliderCard(
        label = "Mounting Depth",
        value = Formatters.mmToDisplay(d.mountingDepthMm, u),
        formattedValue = Formatters.length(d.mountingDepthMm, u),
        minValue = if (isImperial) 2.0 else 50.0,
        maxValue = if (isImperial) 11.0 else 280.0,
        step = if (isImperial) 0.05 else 2.0,
        unitSuffix = if (isImperial) "in" else "mm",
        testTagPrefix = "ts_depth",
        accentColor = CadTextMuted,
        description = "Displacement: ${Formatters.volume(d.driverDisplacementL, u)}",
        onValueChange = { disp ->
          val mm = Formatters.displayToMm(disp, u)
          viewModel.updateDriver { it.copy(mountingDepthMm = mm) }
        },
      )
    }

    item { Spacer(modifier = Modifier.height(12.dp)) }
  }
}
