# NavAI Browser (v1.0.0 — Production Ready)

**100% Free Forever (₹0 Budget) · Pure Kotlin + Jetpack Compose + Native Android Chromium WebView · Strict Zero-PII Privacy**

> 📘 **नॉन-कोडर हिंदी लॉन्च गाइड:** शुरुआत से लेकर 1-क्लिक `.apk` बनाने, फ्री Cloudflare Relay चालू करने, पहला सरकारी फॉर्म भरने और OTA अपडेट भेजने तक पूरी आसान गाइड यहाँ पढ़ें → **[`OWNER_LAUNCH_GUIDE_HINDI.md`](./OWNER_LAUNCH_GUIDE_HINDI.md)**

---

## बिना Android Studio और बिना Play Store के मोबाइल से APK और फ्री OTA अपडेट कैसे चलाएं (Quick Start)

आपको अपने कंप्यूटर पर Android Studio या ₹2,100 वाला Google Play Developer अकाउंट लेने की **बिल्कुल जरूरत नहीं है**। आप सीधे अपने मोबाइल ब्राउज़र से GitHub पर 1 क्लिक करके Signed `.apk` बना सकते हैं और सीधे ऐप के अंदर फ्री ऑटो-अपडेट पा सकते हैं:

1. **GitHub पर नया Repository बनाएं और OTA के लिए 1 लाइन अपडेट करें:**
   - मोबाइल ब्राउज़र में [github.com](https://github.com) खोलें → **New repository** (`navai-browser`) बनाएं।
   - `app/src/main/java/com/navai/browser/core/BrandConfig.kt` में `GITHUB_OWNER` को अपने GitHub username से बदलें (ताकि इन-ऐप OTA अपडेटर सीधे आपके GitHub Releases को चेक कर सके)।
2. **इस प्रोजेक्ट की सारी फाइलें GitHub पर अपलोड/पुश करें:**
   - पूरा प्रोजेक्ट GitHub repo में push/upload करें (सुनिश्चित करें कि `.github/workflows/build-apk.yml`, `app/`, `mcp-relay-cloudflare/`, `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `gradlew` सब रूट फोल्डर में हों)।
3. **ऑटोमैटिक APK बिल्ड चलाएं (1 क्लिक):**
   - अपने GitHub रिपॉजिटरी में ऊपर **Actions** टैब पर टैप करें → **Build NavAI Browser Android APK** चुनें।
   - Push होते ही पहले सभी Unit Tests (`testDebugUnitTest`) और Android Lint (`lintDebug`) चलते हैं, फिर Signed Release APK अपने-आप बन जाता है (या आप कभी भी **Run workflow** दबा सकते हैं)।
4. **APK डाउनलोड करें और भविष्य में ऑटोमैटिक इन-ऐप OTA अपडेट पाएं:**
   - 3–5 मिनट में हरा टिक (✅) आने पर नीचे **Artifacts** से **`NavAI-Browser-v1.0.0-android.apk`** डाउनलोड करें, ZIP Extract करें और `.apk` पर टैप करके अपने फोन में Install कर लें।
   - भविष्य में नया अपडेट देने के लिए बस GitHub पर `v1.0.1` टैग पब्लिश करें — आपके फोन का NavAI Browser खुद नोटिफिकेशन दिखाकर डायरेक्ट APK अपडेट कर देगा (Non-destructive Room migrations से आपके Bookmarks, Recipes और Settings सब सुरक्षित रहेंगे)।

---

## Phases 1–5 Architecture Highlights (`v1.0.0 Production Ready`)

- **Phase 1 — Core Chromium WebView Browser:** Real Mobile/Desktop Chrome UA (no `; wv)`), Offline Speed Dial, Normal/Incognito Tabs, Bookmarks, Grouped History, Find in Page, MHTML Offline Save, A4 PDF Export, 100% Manual File Chooser.
- **Phase 2 — AI + MCP Live Automation Engine:** Free Cloudflare Workers & Node.js stateless RAM-only MCP Relays (WSS-enforced), Hardened JS DOM Bridge (`v1.0.0`) with AJAX cascading dropdowns (`State -> District -> Block`), Sensitive Domain Shield (banking/UPI/UIDAI-auth), Human-in-the-Loop pause, 1-Tap Red STOP, and Free Copy-Paste AI Mode (Zero-MCP).
- **Phase 3 — Quetta-Style Powers:** Offline O(1) Ad & Tracker Shield (`adblock/`), Smart Video/HLS Sniffer + Floating PiP (`media/`), API-safe Biometric Privacy Vault + `FLAG_SECURE` + Panic Cleaner (`privacy/`), Safe `.user.js` Userscript Engine (hard-blocked on banking & Incognito tabs) + 4 Mini Plugins (Reader Mode, Hindi↔English Translator, Offline TTS, Auto-Scroll).
- **Phase 4 — Power Tools, Zero-Token Recipes, Free OTA & Low-RAM Optimization:**
  - **Zero-Token Form Recipes (`recipes/`):** Strictly Zero-PII structural selector maps saved in Room DB v3; fills repeat govt forms in **0 AI tokens** using transient RAM-only values wiped immediately in a `finally` block.
  - **Offline Sarkari Photo & Signature Resizer (`tools/`):** 100% offline manual upload helper with two-pass `inSampleSize` (OOM-proof), EXIF rotation fix, binary-search exact-KB presets (`20–50KB`, `10–20KB`, `Strict 30KB`, `<100/200KB`, Custom), and 1-tap **"Delete All Temporary Resized Files"**.
  - **Free GitHub Releases Direct-APK OTA Updater (`updater/`):** Zero Play Store, HTTPS-enforced APK download, semantic version compare, 24h silent check (offline-safe), `PK` header verification, and `FileProvider` install handoff.
  - **Low-RAM Tab Hibernation (`performance/`):** Caps live WebViews (`3–6` tabs) & responds to Android `onTrimMemory`, while NEVER hibernating active, MCP-connected, or background-audio tabs.
- **Phase 5 — Production Audit & Launch Readiness:** Complete 8-part security, ProGuard, live Chromium RTPS Mock Form stress test (`tests/mock_rtps_caste_form.html`), Room migration, and non-coder Hindi handbook (`OWNER_LAUNCH_GUIDE_HINDI.md`).

