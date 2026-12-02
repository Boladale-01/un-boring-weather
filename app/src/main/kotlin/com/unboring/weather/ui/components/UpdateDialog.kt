package com.unboring.weather.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unboring.weather.data.AppReleaseInfo
import com.unboring.weather.ui.theme.AntonioDisplay
import com.unboring.weather.ui.theme.AtkinsonMono

@Composable
fun UpdateDialog(
  release: AppReleaseInfo,
  isDownloading: Boolean,
  progress: Int,
  isDownloaded: Boolean,
  errorMsg: String?,
  onDownload: () -> Unit,
  onInstall: () -> Unit,
  onSkip: () -> Unit,
  onDismiss: () -> Unit
) {
  AlertDialog(
    onDismissRequest = { if (!isDownloading) onDismiss() },
    shape = RoundedCornerShape(24.dp),
    title = {
      Column {
        Text(
          text = "NEW UPDATE AVAILABLE",
          fontFamily = AntonioDisplay,
          fontWeight = FontWeight.Bold,
          fontSize = 26.sp
        )
        Text(
          text = release.tagName,
          fontFamily = AtkinsonMono,
          fontWeight = FontWeight.Bold,
          fontSize = 12.sp
        )
      }
    },
    text = {
      Column(modifier = Modifier.fillMaxWidth()) {
        Text(
          text = release.notes,
          fontFamily = AtkinsonMono,
          fontSize = 12.sp
        )
        if (isDownloading || isDownloaded) {
          Spacer(modifier = Modifier.height(14.dp))
          LinearProgressIndicator(
            progress = { progress / 100f },
            modifier = Modifier.fillMaxWidth()
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = if (isDownloaded) "Ready to install (100%)" else "Downloading update... $progress%",
            fontFamily = AtkinsonMono,
            fontSize = 11.sp
          )
        }
        errorMsg?.let {
          Spacer(modifier = Modifier.height(8.dp))
          Text(text = it, fontFamily = AtkinsonMono, fontSize = 11.sp)
        }
      }
    },
    confirmButton = {
      when {
        isDownloaded -> Button(onClick = onInstall) {
          Text("INSTALL NOW", fontFamily = AtkinsonMono, fontWeight = FontWeight.Bold)
        }
        isDownloading -> OutlinedButton(enabled = false, onClick = {}) {
          Text("$progress%", fontFamily = AtkinsonMono, fontWeight = FontWeight.Bold)
        }
        else -> Button(onClick = onDownload) {
          Text("UPDATE", fontFamily = AtkinsonMono, fontWeight = FontWeight.Bold)
        }
      }
    },
    dismissButton = {
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (!isDownloading) {
          TextButton(onClick = onSkip) {
            Text("SKIP", fontFamily = AtkinsonMono, fontSize = 11.sp)
          }
          TextButton(onClick = onDismiss) {
            Text("LATER", fontFamily = AtkinsonMono, fontSize = 11.sp)
          }
        }
      }
    }
  )
}
