package com.navai.browser.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.navai.browser.plugins.UserscriptEntity
import com.navai.browser.recipes.FormRecipeEntity

@Database(
    entities = [
        BookmarkEntity::class,
        SpeedDialEntity::class,
        HistoryEntity::class,
        DownloadEntity::class,
        SavedPageEntity::class,
        UserscriptEntity::class,
        FormRecipeEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun speedDialDao(): SpeedDialDao
    abstract fun historyDao(): HistoryDao
    abstract fun downloadDao(): DownloadDao
    abstract fun savedPageDao(): SavedPageDao
    abstract fun userscriptDao(): UserscriptDao
    abstract fun formRecipeDao(): FormRecipeDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE bookmarks ADD COLUMN isPrivate INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE downloads ADD COLUMN isPrivate INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS userscripts (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        description TEXT NOT NULL,
                        matchPatterns TEXT NOT NULL,
                        excludePatterns TEXT NOT NULL,
                        runAt TEXT NOT NULL,
                        sourceCode TEXT NOT NULL,
                        enabled INTEGER NOT NULL,
                        isBuiltIn INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS form_recipes (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        recipeName TEXT NOT NULL,
                        domain TEXT NOT NULL,
                        pathPattern TEXT NOT NULL,
                        fieldMappingJson TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL,
                        lastUsedAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "navai_browser_essentials.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }

        val defaultSpeedDialItems: List<SpeedDialEntity> = listOf(
            SpeedDialEntity(
                title = "Google",
                url = "https://www.google.com",
                shortCode = "GO",
                accentHex = 0xFF1A73E8,
                position = 0
            ),
            SpeedDialEntity(
                title = "DuckDuckGo",
                url = "https://duckduckgo.com",
                shortCode = "DD",
                accentHex = 0xFFDE5833,
                position = 1
            ),
            SpeedDialEntity(
                title = "Wikipedia",
                url = "https://en.wikipedia.org",
                shortCode = "WK",
                accentHex = 0xFF3366CC,
                position = 2
            ),
            SpeedDialEntity(
                title = "RTPS Bihar",
                url = "https://serviceonline.bihar.gov.in",
                shortCode = "RT",
                accentHex = 0xFF0F766E,
                position = 3
            ),
            SpeedDialEntity(
                title = "SSC Portal",
                url = "https://ssc.gov.in",
                shortCode = "SS",
                accentHex = 0xFF1D4ED8,
                position = 4
            ),
            SpeedDialEntity(
                title = "Railways",
                url = "https://www.irctc.co.in",
                shortCode = "IR",
                accentHex = 0xFFB45309,
                position = 5
            ),
            SpeedDialEntity(
                title = "NSP Portal",
                url = "https://scholarships.gov.in",
                shortCode = "NS",
                accentHex = 0xFF047857,
                position = 6
            ),
            SpeedDialEntity(
                title = "DigiLocker",
                url = "https://www.digilocker.gov.in",
                shortCode = "DL",
                accentHex = 0xFF4338CA,
                position = 7
            )
        )

        val defaultUserscripts: List<UserscriptEntity> = listOf(
            UserscriptEntity(
                name = "Auto-Dismiss Cookie Banners",
                description = "Hides annoying cookie consent popups on news and blog pages (skipped on govt & banking sites).",
                matchPatterns = "*://*/*",
                excludePatterns = "*://*.gov.in/*\n*://*.nic.in/*",
                runAt = "document-end",
                enabled = true,
                isBuiltIn = true,
                sourceCode = """
// ==UserScript==
// @name         Auto-Dismiss Cookie Banners
// @description  Hides intrusive cookie banners cleanly on non-govt sites.
// @match        *://*/*
// @exclude      *://*.gov.in/*
// @exclude      *://*.nic.in/*
// @run-at       document-end
// ==/UserScript==
(function() {
  var selectors = [
    '#onetrust-banner-sdk', '#cookie-banner', '.cookie-consent',
    '.cc-window', '.qc-cmp2-container', '[id*="cookie-notice"]',
    '[class*="cookie-banner"]'
  ];
  selectors.forEach(function(sel) {
    document.querySelectorAll(sel).forEach(function(el) {
      el.style.setProperty('display', 'none', 'important');
    });
  });
})();
                """.trimIndent()
            ),
            UserscriptEntity(
                name = "Enable Right-Click & Copy",
                description = "Restores text selection and copy on articles that block right-click or selection.",
                matchPatterns = "*://*/*",
                excludePatterns = "*://*.gov.in/*\n*://*.nic.in/*",
                runAt = "document-end",
                enabled = false,
                isBuiltIn = true,
                sourceCode = """
// ==UserScript==
// @name         Enable Right-Click & Copy
// @description  Unlocks text selection and copy on restricted reading pages.
// @match        *://*/*
// @exclude      *://*.gov.in/*
// @exclude      *://*.nic.in/*
// @run-at       document-end
// ==/UserScript==
(function() {
  var style = document.createElement('style');
  style.textContent = '* { -webkit-user-select: text !important; user-select: text !important; }';
  document.head && document.head.appendChild(style);
  ['copy', 'contextmenu', 'selectstart'].forEach(function(evt) {
    document.addEventListener(evt, function(e) { e.stopPropagation(); }, true);
  });
})();
                """.trimIndent()
            )
        )
    }
}
