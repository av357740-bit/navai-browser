package com.navai.browser.core

/**
 * Centralized branding configuration.
 * Change these values + res/values/strings.xml to rebrand the browser in under 60 seconds.
 */
object BrandConfig {
    const val APP_NAME = "NavAI Browser"
    const val APPLICATION_ID = "com.navai.browser"
    const val VERSION_NAME = "1.0.0"
    const val VERSION_CODE = 5
    const val HOME_URI = "navai://home"
    const val DOWNLOAD_SUBFOLDER = "NavAI"
    const val OFFLINE_PAGES_DIR = "offline_pages"
    const val CRASH_LOGS_DIR = "crash_logs"
    const val MCP_ENGINE_STATUS = "v1.0.0 Production Ready (MCP + Zero-Token Recipes + Shield)"
    const val DEFAULT_MCP_RELAY_HINT = "https://navai-mcp-relay.<your-subdomain>.workers.dev"

    // 1-line edit for Free GitHub Releases Direct-APK OTA Auto-Updater (NO Play Store needed!)
    const val GITHUB_OWNER = "YOUR_GITHUB_USERNAME"
    const val GITHUB_REPO = "navai-browser"
}
