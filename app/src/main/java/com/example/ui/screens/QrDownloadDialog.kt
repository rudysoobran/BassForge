package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.CadAmber
import com.example.ui.theme.CadCyan
import com.example.ui.theme.CadCyanContainer
import com.example.ui.theme.CadObsidian
import com.example.ui.theme.CadOutline
import com.example.ui.theme.CadPanel
import com.example.ui.theme.CadTextMuted
import com.example.ui.theme.CadTextSecondary
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

const val GITHUB_RELEASES_URL = "https://github.com/rudysoobran/BassForge/releases/latest"
const val GITHUB_DIRECT_APK_URL =
  "https://github.com/rudysoobran/BassForge/releases/latest/download/BassForge.apk"
const val PC_WEB_APP_URL = "https://rudysoobran.github.io/BassForge/"
const val DEFAULT_APP_SHARE_URL =
  "https://ais-pre-u37bgd5rcuwqci4wl4ezpf-610505957912.us-east1.run.app"

@Composable
fun QrDownloadDialog(
  onDismiss: () -> Unit,
  onCopied: (String) -> Unit,
) {
  val context = LocalContext.current
  val clipboard = LocalClipboardManager.current

  var urlText by remember { mutableStateOf(GITHUB_RELEASES_URL) }
  var selectedMode by remember { mutableStateOf(0) } // 0 = Releases, 1 = Direct APK, 2 = PC Web, 3 = Run on PC (AI Studio)

  val qrMatrix: BitMatrix? =
    remember(urlText) {
      val payload = urlText.trim()
      if (payload.isEmpty()) {
        null
      } else {
        runCatching {
          val hints =
            mapOf(
              EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
              EncodeHintType.MARGIN to 1,
            )
          QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 64, 64, hints)
        }.getOrNull()
      }
    }

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = MaterialTheme.shapes.large,
      color = CadPanel,
      border = BorderStroke(1.dp, CadOutline),
      modifier = Modifier.fillMaxWidth().testTag("qr_download_dialog"),
    ) {
      Column(
        modifier = Modifier.padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Rounded.QrCode2,
              contentDescription = null,
              tint = CadCyan,
              modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("APK Download QR", style = MaterialTheme.typography.titleLarge)
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("qr_dialog_close"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Close QR dialog",
              tint = CadTextSecondary,
              modifier = Modifier.size(20.dp),
            )
          }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text =
            "Defaults to your BassForge GitHub Releases page. Ensure the repository is public and an .apk asset is attached to a published release.",
          style = MaterialTheme.typography.bodySmall,
          color = CadTextSecondary,
        )

        Spacer(modifier = Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilterChip(
            selected = selectedMode == 0,
            onClick = {
              selectedMode = 0
              urlText = GITHUB_RELEASES_URL
            },
            label = { Text("GitHub Releases") },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = CadCyanContainer,
                selectedLabelColor = CadCyan,
              ),
            modifier = Modifier.testTag("qr_mode_github_releases"),
          )
          FilterChip(
            selected = selectedMode == 1,
            onClick = {
              selectedMode = 1
              urlText = GITHUB_DIRECT_APK_URL
            },
            label = { Text("Direct .apk") },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = CadCyanContainer,
                selectedLabelColor = CadCyan,
              ),
            modifier = Modifier.testTag("qr_mode_direct_apk"),
          )
          FilterChip(
            selected = selectedMode == 2,
            onClick = {
              selectedMode = 2
              urlText = PC_WEB_APP_URL
            },
            label = { Text("PC Web Page") },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = CadCyanContainer,
                selectedLabelColor = CadCyan,
              ),
            modifier = Modifier.testTag("qr_mode_pc_web"),
          )
          FilterChip(
            selected = selectedMode == 3,
            onClick = {
              selectedMode = 3
              urlText = DEFAULT_APP_SHARE_URL
            },
            label = { Text("Run on PC") },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = CadCyanContainer,
                selectedLabelColor = CadCyan,
              ),
            modifier = Modifier.testTag("qr_mode_app_link"),
          )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Box(
          modifier =
            Modifier.size(210.dp)
              .clip(RoundedCornerShape(16.dp))
              .background(Color.White)
              .padding(14.dp)
              .testTag("qr_code_canvas"),
          contentAlignment = Alignment.Center,
        ) {
          if (qrMatrix != null) {
            Canvas(modifier = Modifier.size(182.dp)) {
              val cols = qrMatrix.width
              val rows = qrMatrix.height
              val cellW = size.width / cols
              val cellH = size.height / rows
              for (y in 0 until rows) {
                for (x in 0 until cols) {
                  if (qrMatrix.get(x, y)) {
                    drawRect(
                      color = CadObsidian,
                      topLeft = Offset(x * cellW, y * cellH),
                      size = Size(cellW + 0.5f, cellH + 0.5f),
                    )
                  }
                }
              }
            }
          } else {
            Text(
              text = "Enter a valid URL below to generate QR code",
              style = MaterialTheme.typography.bodySmall,
              color = CadObsidian,
              textAlign = TextAlign.Center,
            )
          }
        }

        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
          value = urlText,
          onValueChange = { urlText = it },
          label = { Text("APK / PC Web URL") },
          supportingText = {
            Text(
              text = "Use PC Web Page (GitHub Pages) or Run on PC (Live) in any desktop browser",
              style = MaterialTheme.typography.labelSmall,
              color = CadTextMuted,
            )
          },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("qr_url_input"),
        )

        Spacer(modifier = Modifier.height(12.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = {
              val raw = urlText.trim()
              if (raw.isNotEmpty()) {
                runCatching {
                  context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(raw)))
                }
              }
            },
            enabled = urlText.isNotBlank(),
            border = BorderStroke(1.dp, CadOutline),
            modifier = Modifier.weight(1f).testTag("qr_open_url"),
          ) {
            Icon(
              Icons.Rounded.OpenInNew,
              contentDescription = null,
              tint = CadTextSecondary,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text("Open", color = CadTextSecondary, maxLines = 1)
          }

          OutlinedButton(
            onClick = {
              clipboard.setText(AnnotatedString(urlText.trim()))
              onCopied("URL copied to clipboard")
            },
            enabled = urlText.isNotBlank(),
            border = BorderStroke(1.dp, CadCyan),
            modifier = Modifier.weight(1f).testTag("qr_copy_url"),
          ) {
            Icon(
              Icons.Rounded.ContentCopy,
              contentDescription = null,
              tint = CadCyan,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text("Copy", color = CadCyan, maxLines = 1)
          }

          Button(
            onClick = {
              val intent =
                Intent(Intent.ACTION_SEND).apply {
                  type = "text/plain"
                  putExtra(Intent.EXTRA_SUBJECT, "BassForge — Run on PC / Android")
                  putExtra(Intent.EXTRA_TEXT, urlText.trim())
                }
              runCatching {
                context.startActivity(Intent.createChooser(intent, "Share BassForge Link"))
              }
            },
            enabled = urlText.isNotBlank(),
            colors =
              ButtonDefaults.buttonColors(containerColor = CadAmber, contentColor = CadObsidian),
            modifier = Modifier.weight(1f).testTag("qr_share_url"),
          ) {
            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Share", maxLines = 1)
          }
        }
      }
    }
  }
}
