package com.navai.browser.ui.recipes

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.navai.browser.core.UrlUtils
import com.navai.browser.recipes.FormRecipeEntity
import com.navai.browser.recipes.FormRecipePayload
import com.navai.browser.recipes.RecipePrivacyValidator

/**
 * Zero-Token Form Recipes Manager & Transient RAM-Only Quick Runner.
 * STRICT ZERO-PII: Recipes store ONLY DOM selectors & canonical field keys.
 * All user input inside the Quick Runner stays in RAM only and is wiped immediately on run or dismiss!
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormRecipesSheet(
    currentUrl: String,
    recipes: List<FormRecipeEntity>,
    matchingRecipes: List<FormRecipeEntity>,
    isBusy: Boolean,
    onSaveCurrentStructure: (customName: String) -> Unit,
    onRunRecipe: (recipe: FormRecipeEntity, transientValues: MutableMap<String, String>) -> Unit,
    onDeleteRecipe: (FormRecipeEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val isWeb = !UrlUtils.isHomeUrl(currentUrl)
    var recipeNameInput by remember { mutableStateOf("") }
    var selectedRecipeForRun by remember { mutableStateOf<FormRecipeEntity?>(matchingRecipes.firstOrNull()) }
    var usePasteMode by remember { mutableStateOf(true) }
    var transientPasteText by remember { mutableStateOf("") }
    val transientFieldValues = remember { mutableStateMapOf<String, String>() }

    // Guarantee RAM wipe when sheet is dismissed!
    DisposableEffect(Unit) {
        onDispose {
            transientPasteText = ""
            transientFieldValues.keys.toList().forEach { transientFieldValues[it] = "" }
            transientFieldValues.clear()
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(
                        text = "Zero-Token Form Recipes",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "केवल फॉर्म का स्ट्रक्चर सेव होता है — 0% व्यक्तिगत डेटा (Zero-PII)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 1-Tap Save Current Page Form Structure
            if (isWeb) {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "इस फॉर्म का स्ट्रक्चर Recipe के रूप में सेव करें (कोई व्यक्तिगत डेटा सेव नहीं होगा)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        OutlinedTextField(
                            value = recipeNameInput,
                            onValueChange = { recipeNameInput = it },
                            label = { Text("Recipe Name (e.g. RTPS Bihar Caste Form)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                onSaveCurrentStructure(recipeNameInput)
                                recipeNameInput = ""
                            },
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Save Structure Only (Zero PII)")
                        }
                    }
                }
            }

            // Transient RAM-Only Runner for selected recipe
            val activeRecipe = selectedRecipeForRun
            if (activeRecipe != null) {
                val payload = remember(activeRecipe.id, activeRecipe.fieldMappingJson) {
                    FormRecipePayload.fromJsonString(activeRecipe.fieldMappingJson)
                }
                HorizontalDivider()
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0F766E).copy(alpha = 0.10f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Shield, contentDescription = null, tint = Color(0xFF047857), modifier = Modifier.size(18.dp))
                            Text(
                                text = "Run: ${activeRecipe.recipeName} (0 AI Tokens)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "यह जानकारी केवल अभी के लिए है — भरते ही RAM से मिट जाएगी (सेव नहीं होगी)।",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF047857)
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { usePasteMode = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (usePasteMode) "✓ Quick Paste" else "Quick Paste")
                            }
                            OutlinedButton(
                                onClick = { usePasteMode = false },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (!usePasteMode) "✓ Temp Fields" else "Temp Fields")
                            }
                        }

                        if (usePasteMode) {
                            val hintKeys = payload?.fields?.take(4)?.joinToString("\n") { "${it.fieldKey}: ..." }
                                ?: "applicant_name: Aarav Kumar\nstate: Bihar\ndistrict: Patna"
                            OutlinedTextField(
                                value = transientPasteText,
                                onValueChange = { transientPasteText = it },
                                label = { Text("Paste temporary Key: Value lines (RAM only)") },
                                placeholder = { Text(hintKeys) },
                                minLines = 4,
                                maxLines = 6,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else if (payload != null) {
                            payload.fields.forEach { field ->
                                OutlinedTextField(
                                    value = transientFieldValues[field.fieldKey].orEmpty(),
                                    onValueChange = { transientFieldValues[field.fieldKey] = it },
                                    label = { Text("${field.fallbackLabel} (${field.fieldKey})") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        Button(
                            onClick = {
                                val ramMap = if (usePasteMode) {
                                    RecipePrivacyValidator.parseTransientKeyValues(transientPasteText)
                                } else {
                                    LinkedHashMap<String, String>().apply {
                                        transientFieldValues.forEach { (k, v) ->
                                            if (v.isNotBlank()) put(k, v.trim())
                                        }
                                    }
                                }
                                // Wipe UI inputs immediately as we hand off to runner
                                transientPasteText = ""
                                transientFieldValues.keys.toList().forEach { transientFieldValues[it] = "" }
                                transientFieldValues.clear()
                                onRunRecipe(activeRecipe, ramMap)
                            },
                            enabled = !isBusy && isWeb,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Fill Form Now (0 Tokens) & Wipe RAM")
                        }
                    }
                }
            }

            HorizontalDivider()

            Text(
                text = "Saved Form Structures (${recipes.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            if (recipes.isEmpty()) {
                Text(
                    text = "No recipes saved yet. Open any government/application form and tap 'Save Structure Only'.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                recipes.forEach { item ->
                    val fieldCount = remember(item.fieldMappingJson) {
                        FormRecipePayload.fromJsonString(item.fieldMappingJson)?.fields?.size ?: 0
                    }
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.recipeName, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${item.domain}${item.pathPattern} · $fieldCount fields · 0 PII",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                FilledTonalButton(onClick = { selectedRecipeForRun = item }) {
                                    Text("Use")
                                }
                                IconButton(onClick = { onDeleteRecipe(item) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete recipe")
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
