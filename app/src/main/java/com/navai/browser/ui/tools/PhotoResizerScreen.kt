package com.navai.browser.ui.tools

import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.navai.browser.tools.ResizedImagePreview
import com.navai.browser.tools.ResizerPreset
import com.navai.browser.tools.ResizerPresets
import com.navai.browser.tools.SarkariImageResizer
import com.navai.browser.tools.SavedResizedFile
import kotlinx.coroutines.launch

/**
 * 100% Offline Sarkari Photo & Signature Auto-Resizer (STRICTLY MANUAL UPLOAD HELPER).
 * User manually selects photo -> picks SSC/RRB/RTPS/Custom KB preset -> sees sharp Before/After KB preview ->
 * saves to Downloads/NavAI/Resized/ -> uploads manually on portal -> 1-tap Delete for privacy!
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PhotoResizerScreen(
    resizer: SarkariImageResizer,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var selectedPreset by remember { mutableStateOf<ResizerPreset>(ResizerPresets.ALL.first()) }
    var customMaxKbText by remember { mutableStateOf("45") }
    var customWidthText by remember { mutableStateOf("200") }
    var customHeightText by remember { mutableStateOf("230") }
    var exactDimensions by remember { mutableStateOf(true) }

    var isProcessing by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<ResizedImagePreview?>(null) }
    val savedFiles = remember { mutableStateListOf<SavedResizedFile>() }

    fun runResize(uri: Uri, preset: ResizerPreset) {
        scope.launch {
            isProcessing = true
            val maxKb = if (preset.isCustom) customMaxKbText.toIntOrNull()?.coerceIn(5, 2048) ?: 50 else preset.maxKb
            val targetW = if (preset.isCustom) customWidthText.toIntOrNull()?.coerceIn(32, 3000) ?: 400 else preset.targetWidth
            val targetH = if (preset.isCustom) customHeightText.toIntOrNull()?.coerceIn(32, 3000) ?: 400 else preset.targetHeight
            val result = resizer.resizeFromUri(
                imageUri = uri,
                preset = preset,
                customMaxKb = maxKb,
                customWidth = targetW,
                customHeight = targetH,
                exactDimensions = if (preset.isCustom) exactDimensions else preset.exactDimensions
            )
            isProcessing = false
            result.onSuccess { res ->
                preview = res
            }.onFailure { err ->
                Toast.makeText(context, err.message ?: "Failed to resize image", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            runResize(uri, selectedPreset)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sarkari Photo & Sign Resizer") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF047857).copy(alpha = 0.10f))
            ) {
                Text(
                    text = "100% Offline & Manual Tool: आपकी फोटो केवल आपके फोन में रिसाइज़ होती है (कोई इंटरनेट या AI अपलोड नहीं)। फॉर्म अपलोड करने के बाद नीचे से 1-टैप में डिलीट करें।",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF047857),
                    modifier = Modifier.padding(12.dp)
                )
            }

            Button(
                onClick = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (selectedUri == null) "Pick Photo / Signature Manually" else "Choose Another Image")
            }

            Text(
                text = "Select Sarkari Portal Preset",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ResizerPresets.ALL.forEach { preset ->
                    FilterChip(
                        selected = selectedPreset.id == preset.id,
                        onClick = {
                            selectedPreset = preset
                            exactDimensions = preset.exactDimensions
                            selectedUri?.let { runResize(it, preset) }
                        },
                        label = { Text(preset.label) }
                    )
                }
            }

            Text(
                text = "Target: ${selectedPreset.hindiHint}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (selectedPreset.isCustom) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customMaxKbText,
                        onValueChange = { customMaxKbText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Max KB") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = customWidthText,
                        onValueChange = { customWidthText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Width px") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = customHeightText,
                        onValueChange = { customHeightText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Height px") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Force Exact Width × Height", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = exactDimensions, onCheckedChange = { exactDimensions = it })
                }
                OutlinedButton(
                    onClick = { selectedUri?.let { runResize(it, selectedPreset) } },
                    enabled = selectedUri != null && !isProcessing,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Apply Custom Size")
                }
            }

            if (isProcessing) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Compressing offline to exact KB…")
                }
            }

            val currentPreview = preview
            if (currentPreview != null) {
                val previewBitmap = remember(currentPreview.jpegData) {
                    BitmapFactory.decodeByteArray(currentPreview.jpegData, 0, currentPreview.jpegData.size)
                }
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Original: ${formatFileSize(currentPreview.originalBytes)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "Resized: ${formatFileSize(currentPreview.resizedBytes.toLong())}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF047857)
                            )
                        }
                        Text(
                            text = "${currentPreview.width} × ${currentPreview.height} px · JPEG Quality ${currentPreview.jpegQuality}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (previewBitmap != null) {
                            Image(
                                bitmap = previewBitmap.asImageBitmap(),
                                contentDescription = "Resized preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .height(180.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                            )
                        }
                        Button(
                            onClick = {
                                scope.launch {
                                    resizer.saveResizedToDownloads(
                                        preview = currentPreview,
                                        prefix = selectedPreset.id
                                    ).onSuccess { saved ->
                                        savedFiles.add(0, saved)
                                        Toast.makeText(
                                            context,
                                            "Saved to Downloads/NavAI/Resized/${saved.fileName}",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }.onFailure { err ->
                                        Toast.makeText(context, err.message ?: "Save failed", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Save to Downloads/NavAI/Resized")
                        }
                    }
                }
            }

            if (savedFiles.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    text = "Temporary Resized Files (${savedFiles.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                savedFiles.forEach { file ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(file.fileName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            Text(
                                formatFileSize(file.sizeBytes.toLong()),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = {
                            scope.launch {
                                resizer.deleteSavedFile(file)
                                savedFiles.remove(file)
                                Toast.makeText(context, "Deleted ${file.fileName}", Toast.LENGTH_SHORT).show()
                            }
                        }) {
                            Text("Delete")
                        }
                    }
                }
                Button(
                    onClick = {
                        scope.launch {
                            val deleted = resizer.deleteAllTemporaryResizedFiles(savedFiles.toList())
                            savedFiles.clear()
                            Toast.makeText(
                                context,
                                "Privacy cleanup done: deleted $deleted resized file(s).",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.DeleteForever, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Delete All Temporary Resized Files", color = Color.White)
                }
            }
        }
    }
}

private fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "Unknown"
    return if (bytes >= 1024L * 1024L) {
        String.format("%.2f MB", bytes / (1024.0 * 1024.0))
    } else {
        String.format("%.1f KB", bytes / 1024.0)
    }
}
