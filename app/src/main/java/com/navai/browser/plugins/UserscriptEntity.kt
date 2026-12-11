package com.navai.browser.plugins

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room entity for installed Tampermonkey-style .user.js scripts.
 * Strictly browser customization metadata — zero personal identity data.
 */
@Entity(tableName = "userscripts")
data class UserscriptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val matchPatterns: String = "*://*/*",
    val excludePatterns: String = "",
    val runAt: String = "document-end",
    val sourceCode: String,
    val enabled: Boolean = true,
    val isBuiltIn: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
