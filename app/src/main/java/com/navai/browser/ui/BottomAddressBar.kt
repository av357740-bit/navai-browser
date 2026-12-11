package com.navai.browser.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.navai.browser.core.UrlUtils
import com.navai.browser.engine.BrowserTab
import com.navai.browser.ui.theme.NavIncognitoAccent
import com.navai.browser.ui.theme.NavIncognitoBg

/**
 * Quetta-inspired compact thumb-friendly navigation and address bar.
 * Supports Bottom (default) and Top placement with proper system bar insets.
 */
@Composable
fun BottomAddressBar(
    tab: BrowserTab,
    tabCount: Int,
    atBottom: Boolean,
    mcpActive: Boolean = false,
    adBlockEnabled: Boolean = true,
    shieldBlockedCount: Int = 0,
    detectedMediaCount: Int = 0,
    onSubmitInput: (String) -> Unit,
    onReloadOrStop: () -> Unit,
    onOpenTabSwitcher: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenMcpStatus: () -> Unit,
    onOpenShieldAndMedia: () -> Unit = {},
    onShareCurrentUrl: (String) -> Unit,
    onGoHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showUrlEditor by remember { mutableStateOf(false) }

    val containerBg = if (tab.isIncognito) NavIncognitoBg else MaterialTheme.colorScheme.surface
    val pillBg = if (tab.isIncognito) {
        Color(0xFF282238)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val contentTint = if (tab.isIncognito) Color(0xFFF3EEFF) else MaterialTheme.colorScheme.onSurface

    val insetModifier = if (atBottom) {
        modifier.navigationBarsPadding()
    } else {
        modifier.statusBarsPadding()
    }

    Surface(
        color = containerBg,
        tonalElevation = 3.dp,
        modifier = insetModifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Ultra-thin 2dp animated loading progress line
            AnimatedVisibility(visible = tab.isLoading && tab.progress in 1..99) {
                LinearProgressIndicator(
                    progress = { (tab.progress / 100f).coerceIn(0.05f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = if (tab.isIncognito) NavIncognitoAccent else MaterialTheme.colorScheme.primary,
                    trackColor = Color.Transparent
                )
            }

            if (atBottom) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                // Home / Incognito quick icon
                IconButton(
                    onClick = onGoHome,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = if (tab.isIncognito) Icons.Default.VisibilityOff else Icons.Default.Home,
                        contentDescription = "Home",
                        tint = if (tab.isIncognito) NavIncognitoAccent else contentTint,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Tappable Address / Domain bar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(pillBg)
                        .clickable { showUrlEditor = true }
                        .padding(horizontal = 10.dp)
                ) {
                    val isHome = UrlUtils.isHomeUrl(tab.url)
                    val isSecure = UrlUtils.isSecureUrl(tab.url)

                    Icon(
                        imageVector = when {
                            isHome -> Icons.Default.Public
                            tab.hasSslError || !isSecure -> Icons.Default.GppMaybe
                            else -> Icons.Default.Lock
                        },
                        contentDescription = if (isSecure) "Secure HTTPS" else "Connection info",
                        tint = when {
                            isHome -> MaterialTheme.colorScheme.onSurfaceVariant
                            tab.hasSslError -> Color(0xFFEF4444)
                            isSecure -> Color(0xFF10B981)
                            else -> Color(0xFFF59E0B)
                        },
                        modifier = Modifier.size(16.dp)
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    Text(
                        text = if (isHome) "Search or enter URL" else UrlUtils.extractDisplayHost(tab.url),
                        color = if (isHome) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            contentTint
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    // Phase 3: Compact Shield + Media Sniffer trigger inside address bar
                    if (!isHome) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onOpenShieldAndMedia() }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = "NavAI Shield & Media",
                                tint = when {
                                    detectedMediaCount > 0 -> Color(0xFF0EA5E9)
                                    adBlockEnabled -> Color(0xFF10B981)
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(16.dp)
                            )
                            if (shieldBlockedCount > 0) {
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = if (shieldBlockedCount > 99) "99+" else shieldBlockedCount.toString(),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF10B981)
                                )
                            }
                        }

                        // Reload / Stop button inside address container
                        IconButton(
                            onClick = onReloadOrStop,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = if (tab.isLoading) Icons.Default.Close else Icons.Default.Refresh,
                                contentDescription = if (tab.isLoading) "Stop loading" else "Reload page",
                                tint = contentTint,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }

                // AI MCP Live Engine Button
                IconButton(
                    onClick = onOpenMcpStatus,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = if (mcpActive) "AI MCP Active" else "Connect AI MCP",
                        tint = if (mcpActive) Color(0xFF10B981) else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Tab count square badge
                Surface(
                    onClick = onOpenTabSwitcher,
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.75.dp, contentTint),
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (tabCount > 99) "∞" else tabCount.toString(),
                            color = contentTint,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                // 3-dot Menu
                IconButton(
                    onClick = onOpenMenu,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Browser Menu",
                        tint = contentTint,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            if (!atBottom) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                )
            }
        }
    }

    if (showUrlEditor) {
        UrlEditorDialog(
            initialUrl = if (UrlUtils.isHomeUrl(tab.url)) "" else tab.url,
            onDismiss = { showUrlEditor = false },
            onSubmit = { query ->
                showUrlEditor = false
                onSubmitInput(query)
            },
            onShare = { urlToShare ->
                showUrlEditor = false
                onShareCurrentUrl(urlToShare)
            }
        )
    }
}

@Composable
private fun UrlEditorDialog(
    initialUrl: String,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
    onShare: (String) -> Unit
) {
    var inputText by remember { mutableStateOf(initialUrl) }
    val focusRequester = remember { FocusRequester() }
    val clipboardManager = LocalClipboardManager.current

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Go to website or search",
                    style = MaterialTheme.typography.titleMedium
                )

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    singleLine = true,
                    placeholder = { Text("Enter URL or search query") },
                    trailingIcon = {
                        if (inputText.isNotEmpty()) {
                            IconButton(onClick = { inputText = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear")
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Go
                    ),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            if (inputText.isNotBlank()) onSubmit(inputText)
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(
                        onClick = {
                            val clip = clipboardManager.getText()?.text
                            if (!clip.isNullOrBlank()) inputText = clip
                        }
                    ) {
                        Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Paste")
                    }

                    if (initialUrl.isNotBlank()) {
                        TextButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(initialUrl))
                                onDismiss()
                            }
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copy")
                        }

                        TextButton(onClick = { onShare(initialUrl) }) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Share")
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    TextButton(
                        onClick = {
                            if (inputText.isNotBlank()) onSubmit(inputText) else onDismiss()
                        }
                    ) {
                        Text("Go", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
