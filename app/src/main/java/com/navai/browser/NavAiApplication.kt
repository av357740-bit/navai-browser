package com.navai.browser

import android.app.Application
import com.navai.browser.core.BrowserSettings
import com.navai.browser.core.CrashGuard
import com.navai.browser.data.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NavAiApplication : Application() {

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var database: AppDatabase
        private set

    lateinit var settings: BrowserSettings
        private set

    override fun onCreate() {
        super.onCreate()
        CrashGuard.install(this)
        database = AppDatabase.getInstance(this)
        settings = BrowserSettings(this)

        // Pre-seed default offline Speed Dial shortcuts and safe starter userscripts on first launch
        applicationScope.launch(Dispatchers.IO) {
            if (database.speedDialDao().count() == 0) {
                database.speedDialDao().insertAll(AppDatabase.defaultSpeedDialItems)
            }
            if (database.userscriptDao().count() == 0) {
                database.userscriptDao().insertAll(AppDatabase.defaultUserscripts)
            }
        }
    }
}
