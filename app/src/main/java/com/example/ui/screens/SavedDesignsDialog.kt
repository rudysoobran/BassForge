package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.engine.Formatters
import com.example.engine.ThieleSmallEngine
import com.example.model.SavedCabinetDesign
import com.example.ui.theme.CadAmber
import com.example.ui.theme.CadCyan
import com.example.ui.theme.CadCyanContainer
import com.example.ui.theme.CadObsidian
import com.example.ui.theme.CadOutline
import com.example.ui.theme.CadPanel
import com.example.ui.theme.CadPanelElevated
import com.example.ui.theme.CadRose
import com.example.ui.theme.CadTextMuted
import com.example.ui.theme.CadTextSecondary
import com.example.viewmodel.CadUiState
import com.example.viewmodel.CadViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SavedDesignsDialog(
  state: CadUiState,
  viewModel: CadViewModel,
  onDismiss: () -> Unit,
  onFeedback: (String) -> Unit,
) {
  val context = LocalContext.current
  var designName by remember {
    mutableStateOf(
      "${state.driver.nominalDiameterInches.toInt()}\" ${Formatters.volume(state.computed.dimensions.netVolumeLiters, state.unitSystem)} @ ${state.design.tuningFreqHz.toInt()}Hz"
    )
  }
  var pendingExportJson by remember { mutableStateOf<String?>(null) }

  val exportFileLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
      val json = pendingExportJson
      if (uri != null && json != null) {
        runCatching {
          context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(json.toByteArray(Charsets.UTF_8))
          }
        }
          .onSuccess { onFeedback("Design file exported") }
          .onFailure { onFeedback("Export failed: ${it.localizedMessage}") }
      }
      pendingExportJson = null
    }

  val importFileLauncher =
    rememberLauncherForActivityResult(contract = ActivityResultContracts.OpenDocument()) { uri: Uri?
      ->
      if (uri != null) {
        runCatching {
          context.contentResolver.openInputStream(uri)?.use { input ->
            input.bufferedReader(Charsets.UTF_8).readText()
          }
        }
          .onSuccess { raw ->
            if (raw != null) {
              val count = viewModel.importDesignJson(raw)
              if (count > 0) {
                onFeedback("Loaded $count design(s) from file")
                onDismiss()
              } else {
                onFeedback("No valid BassForge design found in file")
              }
            }
          }
          .onFailure { onFeedback("Import failed: ${it.localizedMessage}") }
      }
    }

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = MaterialTheme.shapes.large,
      color = CadPanel,
      border = BorderStroke(1.dp, CadOutline),
      modifier = Modifier.fillMaxWidth().testTag("saved_designs_dialog"),
    ) {
      Column(modifier = Modifier.padding(16.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Rounded.FolderOpen,
              contentDescription = null,
              tint = CadCyan,
              modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
              Text("Saved Design File", style = MaterialTheme.typography.titleLarge)
              Text(
                text = "Stored in ${state.storageFileName}",
                style = MaterialTheme.typography.labelSmall,
                color = CadTextMuted,
              )
            }
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("saved_dialog_close"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Close saved designs",
              tint = CadTextSecondary,
              modifier = Modifier.size(20.dp),
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
          value = designName,
          onValueChange = { designName = it },
          label = { Text("Design Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("save_design_name_input"),
        )

        Spacer(modifier = Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = {
              val saved = viewModel.saveCurrentDesign(designName)
              onFeedback("Saved '${saved.name}' to ${state.storageFileName}")
            },
            colors =
              ButtonDefaults.buttonColors(containerColor = CadCyan, contentColor = CadObsidian),
            modifier = Modifier.weight(1f).testTag("save_design_button"),
          ) {
            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Save to File")
          }
          OutlinedButton(
            onClick = {
              val safeName =
                designName.trim().replace(Regex("[^A-Za-z0-9_-]+"), "_").ifEmpty { "bassforge_design" }
              pendingExportJson = viewModel.serializeCurrentDesignForExport(designName)
              exportFileLauncher.launch("$safeName.json")
            },
            border = BorderStroke(1.dp, CadAmber),
            modifier = Modifier.weight(1f).testTag("export_design_file_button"),
          ) {
            Icon(
              Icons.Rounded.FileDownload,
              contentDescription = null,
              tint = CadAmber,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Export .json", color = CadAmber)
          }
        }

        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
          onClick = { importFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
          border = BorderStroke(1.dp, CadOutline),
          modifier = Modifier.fillMaxWidth().testTag("import_design_file_button"),
        ) {
          Icon(
            Icons.Rounded.FileOpen,
            contentDescription = null,
            tint = CadCyan,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Import .json Design File", color = CadCyan)
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = CadOutline)

        if (state.savedDesigns.isEmpty()) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Icon(
              imageVector = Icons.Rounded.BookmarkAdd,
              contentDescription = null,
              tint = CadTextMuted,
              modifier = Modifier.size(32.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = "No saved designs yet",
              style = MaterialTheme.typography.titleSmall,
              color = CadTextSecondary,
            )
            Text(
              text = "Save your custom dimensions & T/S parameters above.",
              style = MaterialTheme.typography.bodySmall,
              color = CadTextMuted,
            )
          }
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
            contentPadding = PaddingValues(vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(state.savedDesigns, key = { it.id }) { entry ->
              SavedDesignRow(
                entry = entry,
                state = state,
                onLoad = {
                  viewModel.loadSavedDesign(entry)
                  onFeedback("Loaded '${entry.name}'")
                  onDismiss()
                },
                onExport = {
                  val safeName =
                    entry.name.replace(Regex("[^A-Za-z0-9_-]+"), "_").ifEmpty { "bassforge_design" }
                  pendingExportJson = viewModel.serializeSavedDesignForExport(entry)
                  exportFileLauncher.launch("$safeName.json")
                },
                onDelete = {
                  viewModel.deleteSavedDesign(entry.id)
                  onFeedback("Deleted '${entry.name}'")
                },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SavedDesignRow(
  entry: SavedCabinetDesign,
  state: CadUiState,
  onLoad: () -> Unit,
  onExport: () -> Unit,
  onDelete: () -> Unit,
) {
  val preview = remember(entry) { ThieleSmallEngine.compute(entry.driver, entry.design) }
  val dim = preview.dimensions
  val dateStr = remember(entry.savedAtEpochMs) {
    SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(entry.savedAtEpochMs))
  }

  Surface(
    onClick = onLoad,
    shape = MaterialTheme.shapes.medium,
    color = CadPanelElevated,
    border = BorderStroke(1.dp, CadOutline),
    modifier = Modifier.fillMaxWidth().testTag("saved_design_item_${entry.id}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = entry.name,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text =
            "${Formatters.volume(dim.netVolumeLiters, state.unitSystem)} • Fb ${Formatters.fmt(entry.design.tuningFreqHz, 0)}Hz • ${Formatters.lengthShort(dim.externalWidthMm, state.unitSystem)}×${Formatters.lengthShort(dim.externalHeightMm, state.unitSystem)}×${Formatters.lengthShort(dim.externalDepthMm, state.unitSystem)}",
          style = MaterialTheme.typography.labelSmall,
          color = CadCyan,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "${entry.driver.name} • $dateStr",
          style = MaterialTheme.typography.bodySmall,
          color = CadTextMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
          onClick = onExport,
          modifier = Modifier.testTag("export_saved_${entry.id}"),
        ) {
          Icon(
            imageVector = Icons.Rounded.FileDownload,
            contentDescription = "Export ${entry.name} to file",
            tint = CadAmber,
            modifier = Modifier.size(18.dp),
          )
        }
        IconButton(
          onClick = onDelete,
          modifier = Modifier.testTag("delete_saved_${entry.id}"),
        ) {
          Icon(
            imageVector = Icons.Rounded.DeleteOutline,
            contentDescription = "Delete ${entry.name}",
            tint = CadRose,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
  }
}
