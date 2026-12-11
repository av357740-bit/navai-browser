package com.navai.browser.ui.updater

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.navai.browser.core.BrandConfig
import com.navai.browser.updater.GitHubReleaseInfo

/**
 * Clean Hindi+English In-App OTA Update Dialog (100% Free GitHub Releases Direct APK).
 * Updates app in place via Android's official Package Installer without losing bookmarks or settings.
 */
@Composable
fun UpdateAvailableDialog(
    release: GitHubReleaseInfo,
    downloadProgress: Int?,
    onDownloadAndInstall: () -> Unit,
    onDismiss: () -> Unit
) {
    val sizeLabel = if (release.apkSizeBytes > 0L) {
        String.format("%.1f MB", release.apkSizeBytes / (1024.0 * 1024.0))
    } else {
        "Signed APK"
    }

    AlertDialog(
        onDismissRequest = { if (downloadProgress == null) onDismiss() },
        title = {
            Column {
                Text(
                    text = "नया अपडेट उपलब्ध है! (${release.tagName})",
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${BrandConfig.APP_NAME} v${BrandConfig.VERSION_NAME} → v${release.versionName} ($sizeLabel)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Direct GitHub Release Update — आपके Bookmarks, Settings और Userscripts सुरक्षित रहेंगे।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = release.releaseNotes,
                    style = MaterialTheme.typography.bodyMedium
                )
                if (downloadProgress != null) {
                    LinearProgressIndicator(
                        progress = { (downloadProgress.coerceIn(0, 100)) / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Downloading ${release.apkFileName}… $downloadProgress%",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDownloadAndInstall,
                enabled = downloadProgress == null
            ) {
                Text(if (downloadProgress == null) "Download & Install" else "Downloading…")
            }
        },
        dismissButton = {
            if (downloadProgress == null) {
                TextButton(onClick = onDismiss) {
                    Text("Later")
                }
            }
        }
    )
}
