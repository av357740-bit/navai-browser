package com.navai.browser.media

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.os.Build
import android.util.Rational
import android.webkit.WebView

/**
 * Controls native Android Picture-in-Picture (PiP) mode and optional Background Audio playback.
 */
object MediaPlaybackController {

    fun isPipSupported(activity: Activity): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            activity.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }

    fun enterVideoPipMode(activity: Activity): Boolean {
        if (!isPipSupported(activity)) return false
        return runCatching {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            activity.enterPictureInPictureMode(params)
        }.getOrDefault(false)
    }

    /**
     * Requests active HTML5 video to stay playing smoothly in background when user enabled
     * Background Video Audio in Settings.
     */
    fun keepWebViewAudioPlayingInBackground(webView: WebView?) {
        if (webView == null) return
        webView.resumeTimers()
        webView.onResume()
    }
}
