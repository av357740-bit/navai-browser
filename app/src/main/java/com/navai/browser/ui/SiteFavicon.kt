package com.navai.browser.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.navai.browser.core.FaviconCache
import com.navai.browser.core.UrlUtils

/**
 * Renders the real cached/fetched website favicon for any URL (default OR user custom-saved),
 * falling back smoothly to a crisp brand-tinted rounded monogram badge when offline or unreachable.
 */
@Composable
fun SiteFavicon(
    url: String,
    label: String,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    cornerRadius: Dp = 11.dp,
    badgeColorHex: Long = 0xFF00BCD4,
    showLightBackdrop: Boolean = true
) {
    val context = LocalContext.current
    val domain = remember(url) { UrlUtils.extractRootDomain(url) }
    val cacheRevision by FaviconCache.revision.collectAsState()

    var bitmap by remember(domain) {
        mutableStateOf<Bitmap?>(FaviconCache.getCachedInMemory(url))
    }

    LaunchedEffect(domain, cacheRevision) {
        val mem = FaviconCache.getCachedInMemory(url)
        if (mem != null && !mem.isRecycled) {
            bitmap = mem
        } else if (domain.isNotBlank()) {
            val resolved = FaviconCache.resolve(context, url)
            if (resolved != null && !resolved.isRecycled) {
                bitmap = resolved
            }
        }
    }

    val shape = RoundedCornerShape(cornerRadius)
    val accent = Color(badgeColorHex)
    val cleanInitial = remember(label, domain) {
        val raw = label.trim().ifBlank { domain }
        raw.take(2).uppercase().ifBlank { "W" }
    }

    val activeBitmap = bitmap?.takeIf { !it.isRecycled }
    if (activeBitmap != null) {
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(
                    if (showLightBackdrop) Color.White.copy(alpha = 0.94f)
                    else MaterialTheme.colorScheme.surface
                )
                .border(
                    width = 0.75.dp,
                    color = accent.copy(alpha = 0.28f),
                    shape = shape
                )
                .padding((size.value * 0.14f).dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = activeBitmap.asImageBitmap(),
                contentDescription = "$label icon",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(accent.copy(alpha = 0.16f))
                .border(1.dp, accent.copy(alpha = 0.35f), shape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = cleanInitial,
                color = accent,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.36f).coerceIn(10f, 18f).sp
            )
        }
    }
}
