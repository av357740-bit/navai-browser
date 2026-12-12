package com.navai.browser.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlin.math.abs
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.navai.browser.core.SearchEngine
import com.navai.browser.core.UrlUtils
import com.navai.browser.engine.BrowserTab
import com.navai.browser.ui.theme.NavBarDark
import com.navai.browser.ui.theme.NavBarDarkPill
import com.navai.browser.ui.theme.NavBarLight
import com.navai.browser.ui.theme.NavBarLightPill
import com.navai.browser.ui.theme.NavIncognitoAccent
import com.navai.browser.ui.theme.NavIncognitoBg

/**
 * Direct inline thumb-friendly address/search bar styled in NavAI Cyan-Sky-Blue.
 * Features:
 * - Zero popup dialogs: tapping the bar immediately focuses an inline BasicTextField.
 * - Left-corner clickable Search Engine Switcher dropdown (Google, DuckDuckGo, Brave, Bing, Ecosia, Yahoo, Yandex).
 * - System status/nav bar padding applied INSIDE Surface so status bar seamlessly matches Cyan-Sky-Blue.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BottomAddressBar(
    tab: BrowserTab,
    tabCount: Int,
    atBottom: Boolean,
    searchEngine: SearchEngine = SearchEngine.GOOGLE,
    onSearchEngineChange: (SearchEngine) -> Unit = {},
    mcpActive: Boolean = false,
    adBlockEnabled: Boolean = true,
    shieldBlockedCount: Int = 0,
    onSubmitInput: (String) -> Unit,
    onReloadOrStop: () -> Unit,
    onOpenTabSwitcher: () -> Unit,
    onLongPressNewTab: () -> Unit = {},
    onOpenMenu: () -> Unit,
    onOpenMcpStatus: () -> Unit,
    onOpenShieldAndMedia: () -> Unit = {},
    onShareCurrentUrl: (String) -> Unit,
    onGoHome: () -> Unit,
    onSwipeSwitchTab: (delta: Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val containerBg = when {
        tab.isIncognito -> NavIncognitoBg
        isDark -> NavBarDark
        else -> NavBarLight
    }
    val pillBg = when {
        tab.isIncognito -> Color(0xFF282238)
        isDark -> NavBarDarkPill
        else -> NavBarLightPill
    }
    val contentTint = if (tab.isIncognito) Color(0xFFF3EEFF) else MaterialTheme.colorScheme.onSurface
    val accentCyan = if (tab.isIncognito) NavIncognitoAccent else MaterialTheme.colorScheme.primary

    var isEditing by remember { mutableStateOf(false) }
    var showEngineDropdown by remember { mutableStateOf(false) }
    var textFieldValue by remember { mutableStateOf(TextFieldValue("")) }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val clipboardManager = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(tab.id) {
        isEditing = false
    }

    LaunchedEffect(isEditing) {
        if (isEditing) {
            focusRequester.requestFocus()
        }
    }

    BackHandler(enabled = isEditing) {
        isEditing = false
        focusManager.clearFocus()
    }

    val isHome = UrlUtils.isHomeUrl(tab.url)
    val isSecure = UrlUtils.isSecureUrl(tab.url)
    val currentUrlForActions = if (isHome) "" else tab.url

    val innerInsetModifier = if (atBottom) {
        Modifier.navigationBarsPadding()
    } else {
        Modifier.statusBarsPadding()
    }

    Surface(
        color = containerBg,
        tonalElevation = 0.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(innerInsetModifier)
        ) {
            AnimatedVisibility(visible = tab.isLoading && tab.progress in 1..99) {
                LinearProgressIndicator(
                    progress = { (tab.progress / 100f).coerceIn(0.05f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = accentCyan,
                    trackColor = Color.Transparent
                )
            }

            if (atBottom) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = accentCyan.copy(alpha = 0.22f)
                )
            }

            if (atBottom) {
                AnimatedVisibility(visible = isEditing) {
                    InlineClipboardStrip(
                        currentUrl = currentUrlForActions,
                        accentColor = accentCyan,
                        textColor = contentTint,
                        onPaste = {
                            val clip = clipboardManager.getText()?.text
                            if (!clip.isNullOrBlank()) {
                                textFieldValue = TextFieldValue(
                                    text = clip,
                                    selection = TextRange(clip.length)
                                )
                            }
                        },
                        onCopy = {
                            if (currentUrlForActions.isNotBlank()) {
                                clipboardManager.setText(AnnotatedString(currentUrlForActions))
                                isEditing = false
                                focusManager.clearFocus()
                            }
                        },
                        onShare = {
                            if (currentUrlForActions.isNotBlank()) {
                                isEditing = false
                                focusManager.clearFocus()
                                onShareCurrentUrl(currentUrlForActions)
                            }
                        }
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                if (isEditing) {
                    IconButton(
                        onClick = {
                            isEditing = false
                            focusManager.clearFocus()
                        },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Cancel editing",
                            tint = contentTint,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(pillBg)
                            .padding(start = 6.dp, end = 8.dp)
                    ) {
                        // Left-corner clickable Search Engine Switcher right inside search bar
                        SearchEngineSelectorBadge(
                            searchEngine = searchEngine,
                            expanded = showEngineDropdown,
                            onExpandedChange = { showEngineDropdown = it },
                            onSelectEngine = { selected ->
                                showEngineDropdown = false
                                onSearchEngineChange(selected)
                            }
                        )

                        Spacer(modifier = Modifier.width(6.dp))

                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (textFieldValue.text.isEmpty()) {
                                Text(
                                    text = "Search ${searchEngine.label} or type URL…",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = textFieldValue,
                                onValueChange = { textFieldValue = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = contentTint),
                                cursorBrush = SolidColor(accentCyan),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Uri,
                                    imeAction = ImeAction.Go
                                ),
                                keyboardActions = KeyboardActions(
                                    onGo = {
                                        val query = textFieldValue.text.trim()
                                        isEditing = false
                                        focusManager.clearFocus()
                                        if (query.isNotEmpty()) {
                                            onSubmitInput(query)
                                        }
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(focusRequester)
                            )
                        }

                        if (textFieldValue.text.isNotEmpty()) {
                            IconButton(
                                onClick = { textFieldValue = TextFieldValue("") },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Clear text",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = {
                            val query = textFieldValue.text.trim()
                            isEditing = false
                            focusManager.clearFocus()
                            if (query.isNotEmpty()) {
                                onSubmitInput(query)
                            }
                        },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Go",
                            tint = accentCyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                } else {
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

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(pillBg)
                            .pointerInput(tab.id, tabCount, atBottom) {
                                var totalX = 0f
                                var totalY = 0f
                                var triggered = false
                                detectDragGestures(
                                    onDragStart = {
                                        totalX = 0f
                                        totalY = 0f
                                        triggered = false
                                    },
                                    onDrag = { change, dragAmount ->
                                        totalX += dragAmount.x
                                        totalY += dragAmount.y
                                        if (!triggered) {
                                            if (abs(totalX) > 64f && abs(totalX) > abs(totalY) * 1.35f && tabCount > 1) {
                                                triggered = true
                                                change.consume()
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onSwipeSwitchTab(if (totalX < 0f) 1 else -1)
                                            } else if (atBottom && totalY < -52f && abs(totalY) > abs(totalX) * 1.4f) {
                                                triggered = true
                                                change.consume()
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onOpenTabSwitcher()
                                            }
                                        }
                                    }
                                )
                            }
                            .clickable {
                                val initial = if (isHome) "" else tab.url
                                textFieldValue = TextFieldValue(
                                    text = initial,
                                    selection = TextRange(0, initial.length)
                                )
                                isEditing = true
                            }
                            .padding(start = 8.dp, end = 8.dp)
                    ) {
                        if (isHome) {
                            SearchEngineSelectorBadge(
                                searchEngine = searchEngine,
                                expanded = showEngineDropdown,
                                onExpandedChange = { showEngineDropdown = it },
                                onSelectEngine = { selected ->
                                    showEngineDropdown = false
                                    onSearchEngineChange(selected)
                                }
                            )
                        } else {
                            Icon(
                                imageVector = if (tab.hasSslError || !isSecure) Icons.Default.GppMaybe else Icons.Default.Lock,
                                contentDescription = if (isSecure) "Secure HTTPS" else "Connection info",
                                tint = when {
                                    tab.hasSslError -> Color(0xFFEF4444)
                                    isSecure -> Color(0xFF10B981)
                                    else -> Color(0xFFF59E0B)
                                },
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        Text(
                            text = if (isHome) "Search or type URL" else UrlUtils.extractDisplayHost(tab.url),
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
                                    contentDescription = "NavAI Privacy Shield",
                                    tint = if (adBlockEnabled) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant,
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

                    // AI Connectors Live Engine Button
                    IconButton(
                        onClick = onOpenMcpStatus,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = if (mcpActive) "AI Connectors Live" else "AI Connectors",
                            tint = if (mcpActive) Color(0xFF10B981) else accentCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Tab count square badge: Tap opens Tab Switcher, Long-Press immediately opens a New Tab
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.75.dp, contentTint, RoundedCornerShape(8.dp))
                            .combinedClickable(
                                onClick = onOpenTabSwitcher,
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onLongPressNewTab()
                                }
                            )
                    ) {
                        Text(
                            text = if (tabCount > 99) "∞" else tabCount.toString(),
                            color = contentTint,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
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
            }

            if (!atBottom) {
                AnimatedVisibility(visible = isEditing) {
                    InlineClipboardStrip(
                        currentUrl = currentUrlForActions,
                        accentColor = accentCyan,
                        textColor = contentTint,
                        onPaste = {
                            val clip = clipboardManager.getText()?.text
                            if (!clip.isNullOrBlank()) {
                                textFieldValue = TextFieldValue(
                                    text = clip,
                                    selection = TextRange(clip.length)
                                )
                            }
                        },
                        onCopy = {
                            if (currentUrlForActions.isNotBlank()) {
                                clipboardManager.setText(AnnotatedString(currentUrlForActions))
                                isEditing = false
                                focusManager.clearFocus()
                            }
                        },
                        onShare = {
                            if (currentUrlForActions.isNotBlank()) {
                                isEditing = false
                                focusManager.clearFocus()
                                onShareCurrentUrl(currentUrlForActions)
                            }
                        }
                    )
                }

                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = accentCyan.copy(alpha = 0.22f)
                )
            }
        }
    }
}

@Composable
fun SearchEngineSelectorBadge(
    searchEngine: SearchEngine,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelectEngine: (SearchEngine) -> Unit
) {
    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable { onExpandedChange(true) }
                .padding(horizontal = 3.dp, vertical = 2.dp)
        ) {
            SearchEngineLogo(engine = searchEngine, size = 22.dp)
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = "Switch search engine",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) }
        ) {
            SearchEngine.entries.forEach { engine ->
                DropdownMenuItem(
                    leadingIcon = {
                        SearchEngineLogo(engine = engine, size = 24.dp)
                    },
                    text = {
                        Text(
                            text = engine.label,
                            fontWeight = if (engine == searchEngine) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    trailingIcon = {
                        if (engine == searchEngine) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    onClick = { onSelectEngine(engine) }
                )
            }
        }
    }
}

@Composable
private fun InlineClipboardStrip(
    currentUrl: String,
    accentColor: Color,
    textColor: Color,
    onPaste: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
    ) {
        InlineQuickChip(
            icon = Icons.Default.ContentPaste,
            label = "Paste",
            accentColor = accentColor,
            textColor = textColor,
            onClick = onPaste
        )
        if (currentUrl.isNotBlank()) {
            InlineQuickChip(
                icon = Icons.Default.ContentCopy,
                label = "Copy URL",
                accentColor = accentColor,
                textColor = textColor,
                onClick = onCopy
            )
            InlineQuickChip(
                icon = Icons.Default.Share,
                label = "Share",
                accentColor = accentColor,
                textColor = textColor,
                onClick = onShare
            )
        }
    }
}

@Composable
private fun InlineQuickChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accentColor: Color,
    textColor: Color,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(14.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = textColor
        )
    }
}
