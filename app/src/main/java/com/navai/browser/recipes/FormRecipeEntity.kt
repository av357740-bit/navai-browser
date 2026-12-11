package com.navai.browser.recipes

import androidx.room.Entity
import androidx.room.PrimaryKey
import org.json.JSONArray
import org.json.JSONObject

/**
 * STRICT ZERO-PII FORM RECIPE ENTITY.
 * Stores ONLY anonymized structural selectors and canonical field keys
 * (e.g., "applicant_name", "father_name", "district").
 * NEVER stores any person's name, DOB, mobile number, Aadhaar, caste, or form answers!
 */
@Entity(tableName = "form_recipes")
data class FormRecipeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recipeName: String,
    val domain: String,
    val pathPattern: String,
    val fieldMappingJson: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val lastUsedAtMillis: Long = 0L
)

data class RecipeFieldMapping(
    val selector: String,
    val fallbackLabel: String,
    val fieldKey: String,
    val inputType: String
)

data class FormRecipePayload(
    val domain: String,
    val pathPattern: String,
    val fields: List<RecipeFieldMapping>
) {
    fun toJsonString(): String {
        val arr = JSONArray()
        fields.forEach { f ->
            arr.put(
                JSONObject()
                    .put("selector", f.selector)
                    .put("fallbackLabel", f.fallbackLabel)
                    .put("fieldKey", f.fieldKey)
                    .put("inputType", f.inputType)
            )
        }
        return JSONObject()
            .put("domain", domain)
            .put("pathPattern", pathPattern)
            .put("fields", arr)
            .toString()
    }

    companion object {
        fun fromJsonString(raw: String): FormRecipePayload? {
            return runCatching {
                val root = JSONObject(raw)
                val domain = root.optString("domain").trim()
                val pathPattern = root.optString("pathPattern").trim()
                val arr = root.optJSONArray("fields") ?: JSONArray()
                val list = mutableListOf<RecipeFieldMapping>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    list.add(
                        RecipeFieldMapping(
                            selector = obj.optString("selector").trim(),
                            fallbackLabel = obj.optString("fallbackLabel").trim(),
                            fieldKey = obj.optString("fieldKey").trim(),
                            inputType = obj.optString("inputType", "text").trim()
                        )
                    )
                }
                FormRecipePayload(domain = domain, pathPattern = pathPattern, fields = list)
            }.getOrNull()
        }
    }
}
