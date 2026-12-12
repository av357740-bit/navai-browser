package com.navai.browser.ui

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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.navai.browser.adblock.AdBlockEngine
import com.navai.browser.adblock.AdBlockStatsState
import com.navai.browser.core.UrlUtils

/**
 * Clean, lightweight NavAI Privacy & AdBlock Shield Sheet.
 * Video sniffer / video downloader bloat has been removed for maximum speed and lower RAM usage.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShieldAndMediaSheet(
    currentUrl: String,
    tabBlockedCount: Int,
    adBlockStats: AdBlockStatsState,
    isRefreshingFilters: Boolean,
    onToggleGlobalAdBlock: (Boolean) -> Unit,
    onToggleSitePause: () -> Unit,
    onRefreshFilterList: () -> Unit,
    onDismiss: () -> Unit
) {
    val host = UrlUtils.extractDisplayHost(currentUrl)
    val isWeb = !UrlUtils.isHomeUrl(currentUrl)
    val isGovtSafe = AdBlockEngine.extractHost(currentUrl)?.let { AdBlockEngine.isSafeGovernmentDomain(it) } == true
    val isSitePaused = adBlockStats.pausedSites.any {
        host.equals(it, ignoreCase = true) || host.endsWith(".$it", ignoreCase = true)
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
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = if (adBlockStats.globalEnabled && !isSitePaused) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(26.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "NavAI Privacy Shield",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isWeb) host else "Speed Dial · Offline Protection Ready",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatColumn(label = "This Page", value = tabBlockedCount.toString())
                    StatColumn(label = "Session Total", value = adBlockStats.totalBlockedCount.toString())
                    StatColumn(label = "Offline Rules", value = adBlockStats.loadedRulesCount.toString())
                }
            }

            if (isGovtSafe) {
                Text(
                    text = "Safe Govt Portal Mode active: .gov.in / .nic.in domains are automatically whitelisted so login, OTP & certificate downloads never break.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF047857)
                )
            }

            ListItem(
                headlineContent = { Text("Offline Ad & Tracker Shield") },
                supportingContent = { Text("Zero-lag O(1) host blocking + cosmetic ad hiding") },
                trailingContent = {
                    Switch(
                        checked = adBlockStats.globalEnabled,
                        onCheckedChange = onToggleGlobalAdBlock
                    )
                }
            )

            if (isWeb && !isGovtSafe) {
                ListItem(
                    headlineContent = { Text("Pause Shield on $host") },
                    supportingContent = { Text("Turn on if a website requires ads to load") },
                    trailingContent = {
                        Switch(
                            checked = isSitePaused,
                            onCheckedChange = { onToggleSitePause() }
                        )
                    }
                )
            }

            OutlinedButton(
                onClick = onRefreshFilterList,
                enabled = !isRefreshingFilters,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isRefreshingFilters) "Refreshing free filter list…" else "Refresh Free Filter List (Cached Offline)")
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun StatColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
