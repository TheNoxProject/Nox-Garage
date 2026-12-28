package com.noxproject.noxgarage.ui.components

import com.noxproject.noxgarage.i18n.tr
import android.annotation.SuppressLint
import android.view.MotionEvent
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.noxproject.noxgarage.ui.theme.Muted
import java.io.File

private const val HOST = "viewer.nox"

private val assets = mapOf(
    "index.html" to "text/html", "viewer.js" to "text/javascript", "model-viewer.min.js" to "text/javascript",
)

/** Shows a .glb file. Every request is answered from the app or refused, so nothing goes online. */
@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
fun ModelViewer(path: String, modifier: Modifier) {
    val context = LocalContext.current
    // Phones can lack a working WebView; show a note instead of crashing.
    val available = remember { runCatching { WebView.getCurrentWebViewPackage() != null }.getOrDefault(false) }
    if (!available) { Text(tr("3D view needs Android System WebView.", "3D देखने के लिए फ़ोन में Android System WebView चाहिए।"), color = Muted); return }
    key(path) {
        AndroidView(
            modifier = modifier,
            factory = {
                WebView(context).apply {
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    settings.javaScriptEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    // Turning the model must not scroll the page.
                    setOnTouchListener { view, event ->
                        if (event.action == MotionEvent.ACTION_DOWN) view.parent.requestDisallowInterceptTouchEvent(true)
                        false
                    }
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true

                        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                            val url = request.url
                            if (url.scheme == "blob" || url.scheme == "data") return null
                            val name = url.path.orEmpty().removePrefix("/")
                            val stream = runCatching {
                                when {
                                    url.host != HOST -> null
                                    name == "model.glb" -> File(path).inputStream()
                                    name in assets -> context.assets.open("viewer/$name")
                                    else -> null
                                }
                            }.getOrNull()
                            return if (stream == null) {
                                WebResourceResponse("text/plain", "utf-8", 404, "Not found", emptyMap(), "".byteInputStream())
                            } else {
                                WebResourceResponse(assets[name] ?: "model/gltf-binary", "utf-8", stream)
                            }
                        }
                    }
                    loadUrl("https://$HOST/index.html")
                }
            },
            onRelease = { it.destroy() },
        )
    }
}
