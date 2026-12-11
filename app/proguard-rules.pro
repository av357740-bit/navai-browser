# NavAI Browser ProGuard / R8 Rules
# Keep WebView JavaScript interfaces (Phase 2 MCP Bridge & Phase 3 Userscripts)
-keepattributes *Annotation*
-keepattributes JavascriptInterface
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep Room entities and DAOs intact
-keep class com.navai.browser.data.** { *; }

# Keep engine interceptor interfaces for modular extension
-keep interface com.navai.browser.engine.NetworkRequestInterceptor { *; }
-keep interface com.navai.browser.engine.PageLifecycleObserver { *; }

# Keep Phase 2 MCP models & bridge interfaces
-keep class com.navai.browser.mcp.** { *; }

# Keep Phase 3 AdBlock, Media, Privacy & Userscript entities/engines
-keep class com.navai.browser.adblock.** { *; }
-keep class com.navai.browser.media.** { *; }
-keep class com.navai.browser.privacy.** { *; }
-keep class com.navai.browser.plugins.** { *; }

# Keep Phase 4 Zero-Token Recipes (Room FormRecipeEntity), Resizer, OTA Updater & Hibernation
-keep class com.navai.browser.recipes.** { *; }
-keep class com.navai.browser.tools.** { *; }
-keep class com.navai.browser.updater.** { *; }
-keep class com.navai.browser.performance.** { *; }

# Suppress harmless webkit, exifinterface & OkHttp optional reflection warnings
-dontwarn androidx.webkit.**
-dontwarn androidx.exifinterface.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
