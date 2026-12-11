package com.navai.browser.tools

/**
 * Ready-made Indian Sarkari Form photo, signature, thumb & document presets.
 * 100% Offline helper for MANUAL user uploads — AI never touches device storage or uploads files.
 */
data class ResizerPreset(
    val id: String,
    val label: String,
    val hindiHint: String,
    val targetWidth: Int,
    val targetHeight: Int,
    val minKb: Int,
    val maxKb: Int,
    val exactDimensions: Boolean = true,
    val isCustom: Boolean = false
)

object ResizerPresets {

    val ALL: List<ResizerPreset> = listOf(
        ResizerPreset(
            id = "passport_ssc_rtps",
            label = "Passport Photo (SSC / RRB / RTPS)",
            hindiHint = "200×230 px · 20KB–50KB",
            targetWidth = 200,
            targetHeight = 230,
            minKb = 20,
            maxKb = 50,
            exactDimensions = true
        ),
        ResizerPreset(
            id = "signature_ssc_rtps",
            label = "Signature (SSC / RRB / RTPS)",
            hindiHint = "140×60 px · 10KB–20KB",
            targetWidth = 140,
            targetHeight = 60,
            minKb = 10,
            maxKb = 20,
            exactDimensions = true
        ),
        ResizerPreset(
            id = "passport_strict_30kb",
            label = "Passport Photo (Strict 30KB)",
            hindiHint = "200×230 px · 15KB–30KB",
            targetWidth = 200,
            targetHeight = 230,
            minKb = 15,
            maxKb = 30,
            exactDimensions = true
        ),
        ResizerPreset(
            id = "thumb_impression",
            label = "Thumb Impression (UPSC / State)",
            hindiHint = "240×240 px · 10KB–30KB",
            targetWidth = 240,
            targetHeight = 240,
            minKb = 10,
            maxKb = 30,
            exactDimensions = true
        ),
        ResizerPreset(
            id = "doc_under_100kb",
            label = "Document / Certificate JPG (<100KB)",
            hindiHint = "1000×1400 px · Under 100KB",
            targetWidth = 1000,
            targetHeight = 1400,
            minKb = 15,
            maxKb = 100,
            exactDimensions = false
        ),
        ResizerPreset(
            id = "doc_under_200kb",
            label = "Document / Certificate JPG (<200KB)",
            hindiHint = "1200×1680 px · Under 200KB",
            targetWidth = 1200,
            targetHeight = 1680,
            minKb = 30,
            maxKb = 200,
            exactDimensions = false
        ),
        ResizerPreset(
            id = "custom",
            label = "Custom KB & Size",
            hindiHint = "अपना मनचाहा KB और Width×Height चुनें",
            targetWidth = 400,
            targetHeight = 400,
            minKb = 10,
            maxKb = 50,
            exactDimensions = false,
            isCustom = true
        )
    )
}
