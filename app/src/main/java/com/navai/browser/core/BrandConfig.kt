package com.navai.browser.core

/**
 * Centralized branding & version configuration.
 * Change these values + res/values/strings.xml to rebrand the browser in under 60 seconds.
 */
object BrandConfig {
    const val APP_NAME = "NavAI Browser"
    const val APP_SLOGAN = "Next-Generation AI Browser · Smart Form Automation"
    const val DEVELOPER_NAME = "Pravej Ahmad"
    const val DEVELOPER_ATTRIBUTION = "Architected & Powered by Pravej Ahmad"
    const val APPLICATION_ID = "com.navai.browser"
    const val VERSION_NAME = "1.2.0"
    const val VERSION_CODE = 7
    const val HOME_URI = "navai://home"
    const val DOWNLOAD_SUBFOLDER = "NavAI"
    const val OFFLINE_PAGES_DIR = "offline_pages"
    const val CRASH_LOGS_DIR = "crash_logs"
    const val MCP_ENGINE_STATUS = "v1.2.0 NextGenEra Permanent AI Connector + Sarvam REST + 10-Tool Engine"

    // Pre-configured Free Cloudflare Workers Bridge URL (0% Firebase, WebSocket Hibernation).
    // Owner can deploy mcp-bridge-cloudflare/ once and set their workers.dev URL here,
    // or override anytime in Settings -> Advanced -> Custom AI Bridge URL.
    const val DEFAULT_MCP_BRIDGE_URL = "https://navai-mcp-bridge.workers.dev"
    const val DEFAULT_MCP_RELAY_HINT = DEFAULT_MCP_BRIDGE_URL

    // 1-line edit for Free GitHub Releases Direct-APK OTA Auto-Updater (NO Play Store needed!)
    const val GITHUB_OWNER = "YOUR_GITHUB_USERNAME"
    const val GITHUB_REPO = "navai-browser"
}
