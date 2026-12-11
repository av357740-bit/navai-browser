package com.navai.browser.performance

import android.content.ComponentCallbacks2
import android.content.res.Configuration

/**
 * Listens to Android OS memory pressure signals (ComponentCallbacks2).
 * Automatically hibernates idle background WebViews under TRIM_MEMORY_RUNNING_LOW / BACKGROUND
 * so Android keeps NavAI Browser alive while the user switches briefly to check an OTP SMS!
 */
class MemoryPressureObserver(
    private val onTrimIdleTabs: (targetKeepLive: Int, reason: String) -> Unit
) : ComponentCallbacks2 {

    override fun onConfigurationChanged(newConfig: Configuration) = Unit

    @Deprecated("Deprecated in Java")
    override fun onLowMemory() {
        onTrimIdleTabs(1, "onLowMemory (kept active/protected tab only)")
    }

    override fun onTrimMemory(level: Int) {
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_COMPLETE ||
                level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> {
                onTrimIdleTabs(1, "Critical RAM pressure — hibernated idle tabs")
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE ||
                level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> {
                onTrimIdleTabs(2, "Low RAM pressure — kept 2 active WebViews")
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND ||
                level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> {
                onTrimIdleTabs(3, "App in background — trimmed excess idle tabs")
            }
        }
    }
}
