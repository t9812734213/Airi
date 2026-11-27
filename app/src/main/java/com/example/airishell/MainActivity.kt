package com.example.airishell

import android.Manifest
import android.app.Activity
import android.os.Bundle
import android.util.Log
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private var web: WebView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
            val w = WebView(this)
            w.settings.javaScriptEnabled = true
            w.settings.domStorageEnabled = true
            w.settings.mediaPlaybackRequiresUserGesture = false
            w.webViewClient = WebViewClient()
            w.webChromeClient = object : WebChromeClient() {
                override fun onPermissionRequest(request: PermissionRequest) {
                    runOnUiThread { request.grant(request.resources) }
                }
            }
            web = w
            setContentView(w)
            w.loadUrl("https://airi.moeru.ai")
        } catch (e: Throwable) {
            val t = TextView(this)
            t.text = Log.getStackTraceString(e)
            t.setTextIsSelectable(true)
            val s = ScrollView(this)
            s.addView(t)
            setContentView(s)
        }
    }

    override fun onBackPressed() {
        val w = web
        if (w != null && w.canGoBack()) w.goBack() else super.onBackPressed()
    }
}
