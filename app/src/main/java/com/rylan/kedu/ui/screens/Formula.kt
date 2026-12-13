package com.rylan.kedu.ui.screens

import android.annotation.SuppressLint
import android.util.Base64
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun Formula(raw: String) {
    val source = raw.trim().removeSurrounding("$$").removeSurrounding("$")
        .removeSurrounding("\\[", "\\]").removeSurrounding("\\(", "\\)")
    if (source.isBlank()) return
    if (source.length > 8000) {
        Text(raw)
        return
    }
    // Only packaged code runs. The fragment carries data, never executable source.
    val url = "file:///android_asset/katex/index.html#" +
        Base64.encodeToString(source.toByteArray(), Base64.NO_WRAP)
    AndroidView(
        modifier = Modifier.fillMaxWidth().height(124.dp).clip(RoundedCornerShape(14.dp)),
        factory = { ctx ->
            WebView(ctx).apply {
                settings.apply {
                    javaScriptEnabled = true
                    allowFileAccess = false
                    allowContentAccess = false
                    blockNetworkLoads = true
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: android.webkit.WebResourceRequest) = true
                }
            }
        },
        update = { if (it.tag != url) { it.tag = url; it.loadUrl(url) } },
        onRelease = { it.destroy() },
    )
}
