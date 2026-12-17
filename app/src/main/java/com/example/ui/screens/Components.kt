package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.Formatters
import com.example.ui.theme.CadAmber
import com.example.ui.theme.CadAmberContainer
import com.example.ui.theme.CadCyan
import com.example.ui.theme.CadOutline
import com.example.ui.theme.CadPanel
import com.example.ui.theme.CadPanelElevated
import com.example.ui.theme.CadRose
import com.example.ui.theme.CadRoseContainer
import com.example.ui.theme.CadTextMuted
import com.example.ui.theme.CadTextSecondary
import kotlin.math.round

@Composable
fun MetricTelemetryTile(
  label: String,
  value: String,
  accent: Color = CadCyan,
  subtitle: String? = null,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.medium,
    color = CadPanel,
    border = BorderStroke(1.dp, CadOutline),
  ) {
    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodySmall,
        color = CadTextSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = value,
        style = MaterialTheme.typography.labelLarge.copy(
          fontFamily = MaterialTheme.typography.labelMedium.fontFamily,
          fontWeight = FontWeight.Bold,
        ),
        color = accent,
        maxLines = 1,
      )
      if (subtitle != null) {
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = subtitle,
          style = MaterialTheme.typography.labelSmall,
          color = CadTextMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
fun ParameterSliderCard(
  label: String,
  value: Double,
  formattedValue: String,
  minValue: Double,
  maxValue: Double,
  step: Double,
  unitSuffix: String,
  testTagPrefix: String,
  accentColor: Color = CadCyan,
  description: String? = null,
  onValueChange: (Double) -> Unit,
) {
  var showEditDialog by remember { mutableStateOf(false) }

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    color = CadPanel,
    border = BorderStroke(1.dp, CadOutline),
  ) {
    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
          if (description != null) {
            Text(
              text = description,
              style = MaterialTheme.typography.bodySmall,
              color = CadTextMuted,
            )
          }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = {
              val next = (value - step).coerceIn(minValue, maxValue)
              onValueChange(roundToStep(next, step))
            },
            modifier = Modifier.testTag("${testTagPrefix}_dec"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Remove,
              contentDescription = "Decrease $label",
              tint = CadTextSecondary,
              modifier = Modifier.size(18.dp),
            )
          }
          Surface(
            onClick = { showEditDialog = true },
            shape = RoundedCornerShape(8.dp),
            color = CadPanelElevated,
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)),
            modifier = Modifier.testTag("${testTagPrefix}_value"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = formattedValue,
                style = MaterialTheme.typography.labelMedium,
                color = accentColor,
              )
              Spacer(modifier = Modifier.width(4.dp))
              Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = "Edit $label",
                tint = accentColor.copy(alpha = 0.7f),
                modifier = Modifier.size(12.dp),
              )
            }
          }
          IconButton(
            onClick = {
              val next = (value + step).coerceIn(minValue, maxValue)
              onValueChange(roundToStep(next, step))
            },
            modifier = Modifier.testTag("${testTagPrefix}_inc"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Add,
              contentDescription = "Increase $label",
              tint = CadTextSecondary,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      Slider(
        value = value.toFloat().coerceIn(minValue.toFloat(), maxValue.toFloat()),
        onValueChange = { onValueChange(roundToStep(it.toDouble(), step)) },
        valueRange = minValue.toFloat()..maxValue.toFloat(),
        colors =
          SliderDefaults.colors(
            thumbColor = accentColor,
            activeTrackColor = accentColor,
            inactiveTrackColor = CadPanelElevated,
          ),
        modifier = Modifier.fillMaxWidth().testTag("${testTagPrefix}_slider"),
      )
    }
  }

  if (showEditDialog) {
    NumericInputDialog(
      title = label,
      initialValue = value,
      unitSuffix = unitSuffix,
      minValue = minValue,
      maxValue = maxValue,
      onDismiss = { showEditDialog = false },
      onConfirm = {
        onValueChange(it)
        showEditDialog = false
      },
    )
  }
}

@Composable
private fun NumericInputDialog(
  title: String,
  initialValue: Double,
  unitSuffix: String,
  minValue: Double,
  maxValue: Double,
  onDismiss: () -> Unit,
  onConfirm: (Double) -> Unit,
) {
  var text by remember {
    mutableStateOf(
      if (initialValue % 1.0 == 0.0) initialValue.toInt().toString()
      else Formatters.fmt(initialValue, 2)
    )
  }
  val parsed = text.toDoubleOrNull()
  val isValid = parsed != null && parsed in minValue..maxValue

  val decimals = if (maxValue < 10.0) 2 else 1
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = CadPanel,
    title = { Text(text = title, style = MaterialTheme.typography.titleLarge) },
    text = {
      Column {
        Text(
          text =
            "Range: ${Formatters.fmt(minValue, decimals)} to ${Formatters.fmt(maxValue, decimals)} $unitSuffix",
          style = MaterialTheme.typography.bodySmall,
          color = CadTextSecondary,
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
          value = text,
          onValueChange = { text = it },
          singleLine = true,
          suffix = { Text(unitSuffix) },
          isError = !isValid,
          keyboardOptions =
            KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
          keyboardActions =
            KeyboardActions(
              onDone = {
                if (isValid && parsed != null) {
                  onConfirm(parsed)
                }
              }
            ),
          modifier = Modifier.fillMaxWidth().testTag("numeric_dialog_input"),
        )
      }
    },
    confirmButton = {
      TextButton(
        onClick = { if (parsed != null) onConfirm(parsed.coerceIn(minValue, maxValue)) },
        enabled = parsed != null,
        modifier = Modifier.testTag("numeric_dialog_confirm"),
      ) {
        Text("Apply")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}

@Composable
fun EngineeringAlertBanner(
  warnings: List<String>,
  modifier: Modifier = Modifier,
) {
  if (warnings.isEmpty()) return
  val isSevere = warnings.any { it.contains("exceeds", ignoreCase = true) || it.contains("chuffing", ignoreCase = true) }
  val bg = if (isSevere) CadRoseContainer else CadAmberContainer
  val accent = if (isSevere) CadRose else CadAmber

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .background(bg, MaterialTheme.shapes.medium)
        .border(1.dp, accent.copy(alpha = 0.55f), MaterialTheme.shapes.medium)
        .padding(12.dp)
  ) {
    Row(verticalAlignment = Alignment.Top) {
      Icon(
        imageVector = Icons.Rounded.WarningAmber,
        contentDescription = "Engineering warning",
        tint = accent,
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.width(10.dp))
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        warnings.forEach { msg ->
          Text(
            text = msg,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }
    }
  }
}

private fun roundToStep(value: Double, step: Double): Double {
  if (step <= 0.0) return value
  return round(value / step) * step
}
