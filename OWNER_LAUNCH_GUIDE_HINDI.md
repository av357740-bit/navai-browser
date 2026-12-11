# 🚀 NavAI Browser v1.0.0 — मालिक के लिए 100% आसान लॉन्च गाइड (Non-Coder Hindi Handbook)

> **₹0 खर्च (100% Free Forever) • बिना Android Studio • बिना Play Store • 100% Zero-PII प्राइवेसी**
>
> यह गाइड खास तौर पर ऐसे यूज़र्स के लिए लिखी गई है जिन्हें कोडिंग या Android Studio नहीं आता। नीचे दिए गए **5 आसान स्टेप्स** फॉलो करके आप आज ही अपने Android फोन में **NavAI Browser v1.0.0 (.apk)** इंस्टॉल कर सकते हैं और सरकारी फॉर्म (RTPS Bihar, SSC, Scholarship, NSP आदि) AI की मदद से सुरक्षित तरीके से भर सकते हैं।

---

## स्टेप 1: GitHub पर फ्री अकाउंट बनाना और इस कोड को अपलोड करना

1. अपने मोबाइल या कंप्यूटर के ब्राउज़र में **[https://github.com](https://github.com)** खोलें।
2. **Sign up** पर क्लिक करके ईमेल और पासवर्ड से **100% फ्री अकाउंट** बनाएँ।
3. लॉगिन करने के बाद ऊपर दाईं ओर **`+` आइकन → `New repository`** पर क्लिक करें।
4. **Repository name** में लिखें: `navai-browser`
5. **Public** या **Private** चुनें (Public चुनने पर GitHub Actions के बिल्ड मिनट अनलिमिटेड और बिल्कुल फ्री रहते हैं) और नीचे हरे रंग के **Create repository** बटन पर क्लिक करें।
6. अब इस प्रोजेक्ट की सारी फाइलें (पूरी ज़िप निकालकर) अपनी नई रिपॉजिटरी में अपलोड कर दें:
   - **बिना कमांड (आसान तरीका):** नई रिपॉजिटरी पेज पर **"uploading an existing file"** लिंक पर क्लिक करें → सभी फाइलें व फोल्डर (`app/`, `gradle/`, `.github/`, `mcp-relay-cloudflare/`, `build.gradle.kts`, `settings.gradle.kts`, आदि) ड्रैग-एंड-ड्रॉप करें → नीचे **Commit changes** दबाएँ।
   - **या GitHub Desktop / AI Studio Export:** सीधे **Export to GitHub** बटन से एक क्लिक में पुश कर दें।

---

## स्टेप 2: बिना Android Studio के 1-क्लिक में `.apk` बनाना (GitHub Actions) और फोन में इंस्टॉल करना

आपके पास भारी कंप्यूटर या Android Studio होने की कोई ज़रूरत नहीं है — **GitHub का फ्री क्लाउड सर्वर खुद आपका असली `.apk` बना देगा!**

1. अपनी GitHub रिपॉजिटरी (`navai-browser`) में ऊपर दिए गए **Actions** टैब पर क्लिक करें।
2. बाईं तरफ **Build NavAI Browser Android APK** चुनें।
3. दाईं तरफ **Run workflow** → हरे रंग के **Run workflow** बटन पर क्लिक करें।
   *(जब भी आप कोड अपलोड या अपडेट करते हैं, यह ऑटोमैटिक भी चल जाता है!)*
4. लगभग **3 से 5 मिनट** इंतज़ार करें। GitHub अपने-आप ये 4 काम करेगा:
   - सभी Unit Tests (`testDebugUnitTest`) चलाएगा
   - Android Lint (`lintDebug`) चेक करेगा
   - Release Keystore से साइन किया हुआ हल्का `.apk` (`assembleRelease`) बनाएगा
5. हरा टिक (**✅**) दिखने पर उस रन पर क्लिक करें और नीचे **Artifacts** सेक्शन में जाएँ।
6. **`NavAI-Browser-v1.0.0-android.apk`** पर क्लिक करके डाउनलोड करें (यह एक `.zip` फाइल के अंदर मिलेगा — फोन के File Manager में टैप करके Extract करें)।
7. अब फोन में `.apk` फाइल पर टैप करें:
   - अगर Android पूछे *"Allow installing unknown apps?"* → **Settings → Allow from this source** ऑन करें।
   - **Install** दबाएँ — **NavAI Browser** आपके फोन में तैयार है!

> 💡 **प्रो टिप (Consistent Signing Key):** भविष्य में जब आप नए अपडेट भेजें और पुराने बुकमार्क्स/सेटिंग्स बिना ऐप अनइंस्टॉल किए बचे रहें, तो एक बार अपना `.jks` कीस्टोर बेस64 बनाकर GitHub `Settings → Secrets → Actions` में `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` जोड़ सकते हैं। शुरुआत में इसके बिना भी CI खुद वैलिड साइन्ड APK बना देता है!

---

## स्टेप 3: 5 मिनट में फ्री Cloudflare Workers MCP Relay चालू करना (₹0 खर्च)

अगर आप चाहते हैं कि **Claude / ChatGPT (Custom MCP)** सीधे आपके फोन के NavAI ब्राउज़र में टाइप करके फॉर्म भर सके, तो इस **₹0 फ्री Stateless Relay** को एक बार चालू कर लें *(यह सर्वर आपका कोई भी पर्सनल डेटा कभी सेव नहीं करता — 100% RAM-only है)*:

1. **[https://dash.cloudflare.com](https://dash.cloudflare.com)** पर फ्री अकाउंट बनाएँ (कोई क्रेडिट कार्ड ज़रूरी नहीं — रोज़ाना **1,00,000 फ्री रिक्वेस्ट्स** मिलती हैं)।
2. कंप्यूटर या मोबाइल Termux/Cloud Shell में `mcp-relay-cloudflare` फोल्डर खोलें और ये 2 कमांड चलाएँ:
   ```bash
   cd mcp-relay-cloudflare
   npm install
   npx wrangler login
   npx wrangler deploy
   ```
3. कमांड पूरा होते ही आपको एक **HTTPS URL** मिलेगा, जैसे:
   ```text
   https://navai-mcp-relay.<आपका-नाम>.workers.dev
   ```
4. बस! इस URL को संभालकर रख लें।
   *(अगर आप Cloudflare नहीं इस्तेमाल करना चाहते, तो **स्टेप 4B (Zero-MCP Free Mode)** बिना किसी Relay के 100% फ्री काम करता है!)*

---

## स्टेप 4: NavAI ब्राउज़र में AI जोड़कर पहला सरकारी फॉर्म (RTPS / SSC / Scholarship) भरना

### तरीका A — Live MCP Mode (सीधे AI आपके फोन में फॉर्म भरेगा)
1. **NavAI Browser** खोलें और Speed Dial से कोई भी सरकारी पोर्टल खोलें (जैसे **RTPS Bihar**, **SSC**, या **NSP Scholarship**)।
2. नीचे एड्रेस बार के पास **⚡ AI MCP** आइकन दबाएँ → **Live MCP Mode** टैब चुनें।
3. अपना Cloudflare Relay URL पेस्ट करें और **Connect Active Tab Only** पर टैप करें।
4. आपको एक **1-Tap Copyable MCP URL** और 6-अंकों का **Pairing Code** दिखेगा। इसे अपने **Claude / ChatGPT / Custom MCP Client** में जोड़ें।
5. अब अपने AI चैट में सिर्फ अपनी डिटेल्स लिखकर कहें: *"इस RTPS फॉर्म में मेरा नाम, पिता का नाम, जन्म तिथि और जिला (Bihar → Patna) भर दो।"*
6. **लाइव सुरक्षा:**
   - AI जो फील्ड भरेगा उस पर **नीली चमक (Cyan Highlight)** दिखेगी और ऊपर **"AI भर रहा है..."** बैनर रहेगा।
   - जैसे ही **फ़ोटो अपलोड, CAPTCHA, OTP, पासवर्ड या Final Submit / Payment** आएगा, **NavAI Safety Shield AI को तुरंत रोक देगा**, उस बटन/बॉक्स को **हरे रंग** में हाईलाइट करेगा और कहेगा: *"कृपया खुद करें, फिर Resume AI दबाएँ।"*
   - किसी भी सेकंड **🔴 STOP** बटन दबाते ही AI का कनेक्शन तुरंत (<100ms में) कट जाता है!

### तरीका B — Zero-MCP Free Copy-Paste Mode (बिना किसी Relay / ₹0)
अगर आपने Cloudflare Relay सेटअप नहीं किया है और आप **मुफ़्त ChatGPT / Gemini / Sarvam AI ऐप** इस्तेमाल करते हैं:
1. सरकारी फॉर्म पेज खोलें → **⚡ AI MCP** → **Free Copy-Paste AI** टैब चुनें।
2. **📋 Copy Page Prompt for AI** पर टैप करें।
3. अपने किसी भी फ्री AI चैट (ChatGPT, Gemini, Claude, Sarvam) में पेस्ट करें और साथ में अपना विवरण लिखें।
4. AI जो JSON जवाब दे, उसे कॉपी करें → NavAI में वापस आकर **Paste AI JSON & Auto-Fill** दबाएँ!
5. NavAI वही सारा फॉर्म **Safety Shield** के साथ लाइव भर देगा।

### तरीका C — Zero-Token Saved Form Recipes + Offline Photo Resizer
- **बार-बार फॉर्म भरना (Cyber Cafe / Student Power Tool):** एक बार किसी पोर्टल (जैसे RTPS Bihar) पर **⚡ Recipes → Save Current Form Structure** दबा दें। यह **सिर्फ खाली फॉर्म का ढाँचा** सेव करता है (**शून्य पर्सनल डेटा / Zero-PII**)। अगली बार उसी साइट पर **0 AI Tokens** में तुरंत फॉर्म भरें — भरते ही RAM तुरंत साफ हो जाती है!
- **फोटो / सिग्नेचर 20KB–50KB करना:** **Menu → Sarkari Photo & Signature Resizer** खोलें (100% Offline!) → प्रीसेट चुनें (`SSC Photo 20–50KB`, `SSC Signature 10–20KB`, `RTPS Photo <50KB`, आदि) → सेव करें → फिर फॉर्म के `<input type="file">` पर **खुद (मैन्युअल) टैप करके** अपलोड करें।

---

## स्टेप 5: भविष्य में ऐप का नाम / लोगो बदलना और 1-क्लिक फ्री अपडेट (GitHub Releases OTA) भेजना

### 1. 60 सेकंड में ऐप का नाम और GitHub लिंक बदलना (Rebranding)
GitHub वेबसाइट पर ही (बिना किसी सॉफ्टवेयर के) इन **2 फाइलों** में पेंसिल (Edit) आइकन दबाकर नाम बदलें:
1. **`app/src/main/java/com/navai/browser/core/BrandConfig.kt`**:
   - `APP_NAME = "NavAI Browser"` → अपना मनचाहा नाम लिखें
   - `GITHUB_OWNER = "YOUR_GITHUB_USERNAME"` → अपना असली GitHub यूज़रनेम लिखें (ताकि OTA अपडेट सीधे आपकी रिपॉजिटरी से चेक हो!)
   - `GITHUB_REPO = "navai-browser"` → अपनी रिपॉजिटरी का नाम लिखें
2. **`app/src/main/res/values/strings.xml`**:
   - `<string name="app_name">NavAI Browser</string>` → वही नया नाम लिखें।
3. **ऐप आइकन बदलना:** `app/src/main/res/drawable/ic_launcher_foreground.xml` को अपने नए SVG/Vector आइकन से बदल दें।

### 2. बिना Google Play Store के 1-क्लिक फ्री OTA अपडेट भेजना
जब भी आप नया वर्ज़न (जैसे `v1.0.1` या `v1.1.0`) निकालना चाहें:
1. `app/build.gradle.kts` और `BrandConfig.kt` में `versionCode` को `6` और `versionName` को `"1.0.1"` करें।
2. अपनी GitHub रिपॉजिटरी में दाईं तरफ **Releases → Draft a new release** पर क्लिक करें।
3. **Choose a tag** में लिखें: `v1.0.1` (हमेशा `v` से शुरू करें!) → **Publish release** दबाएँ।
4. GitHub Actions अपने-आप नया `.apk` बनाकर उस Release में अटैच कर देगा।
5. अब जिन लोगों के फोन में NavAI Browser इंस्टॉल है, उन्हें **Settings → Check for App Updates (Free GitHub OTA)** में (या ऐप खुलने पर) तुरंत **"New Version Available — Download & Install"** बटन दिखेगा। एक टैप में ऐप अपडेट हो जाएगा और उनके सारे बुकमार्क्स व सेटिंग्स सुरक्षित रहेंगे!

---

## 🛡️ आपकी 100% प्राइवेसी और सुरक्षा की गारंटी
- ✅ **Zero-PII:** ऐप कभी भी आपका नाम, आधार, पैन, मोबाइल नंबर, पासवर्ड या फॉर्म के जवाब सेव नहीं करता।
- ✅ **100% मैन्युअल फाइल अपलोड:** AI या कोई भी स्क्रिप्ट कभी भी आपकी गैलरी या फाइलें अपने-आप अपलोड नहीं कर सकती।
- ✅ **Banking / UPI / Incognito Hard Shield:** किसी भी बैंक, UPI, पेमेंट गेटवे, UIDAI eKYC या Incognito टैब पर AI और Userscripts अपने-आप पूरी तरह बंद (Disabled) हो जाते हैं।
- ✅ **₹0 Forever:** कोई सब्सक्रिप्शन नहीं, कोई Play Billing नहीं, कोई पेड API की नहीं।
