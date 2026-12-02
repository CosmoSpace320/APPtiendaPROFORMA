package com.example.tacnalaptop_servicios_web.ui.showcase

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.webkit.WebViewAssetLoader
import com.example.tacnalaptop_servicios_web.R
import com.example.tacnalaptop_servicios_web.ui.motion.Motion
import com.example.tacnalaptop_servicios_web.ui.motion.animationsEnabled
import com.example.tacnalaptop_servicios_web.ui.motion.dp
import org.json.JSONObject
import org.json.JSONArray
import java.io.ByteArrayInputStream
import java.io.IOException
import java.util.Locale

class PcStageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val fallback = ImageView(context).apply {
        scaleType = ImageView.ScaleType.FIT_CENTER
        visibility = View.GONE
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    private val loader = ThreeDotsLoaderView(context).apply {
        visibility = View.GONE
    }
    private var webView: WebView? = null
    private var ready = false
    private var released = false
    private var loading = false
    private var pendingFallback = R.drawable.clay_gabinete
    private val pendingCommands = mutableListOf<String>()
    var onPartTapped: ((String) -> Unit)? = null
    var onSceneReady: (() -> Unit)? = null
    var onFatalError: ((String) -> Unit)? = null

    init {
        setBackgroundResource(R.drawable.bg_hardware_stage_container)
        clipChildren = true
        clipToPadding = true
        clipToOutline = true
        outlineProvider = ViewOutlineProvider.BACKGROUND
        addView(
            fallback,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        )
        fallback.setImageResource(pendingFallback)
        fallback.visibility = View.VISIBLE
        addView(
            loader,
            LayoutParams(96.dp.toInt(), 48.dp.toInt(), android.view.Gravity.CENTER)
        )
    }

    fun configureAssembler(fallbackDrawable: Int = R.drawable.clay_gabinete) {
        pendingFallback = fallbackDrawable
        showLoading()
        if (!hasAsset("3d/parts/gabinete.glb") ||
            !hasAsset("3d/parts_manifest.json")
        ) {
            fail("Required local 3D assets are missing.")
            return
        }
        openStage("mode=assembler")
    }

    fun showSingleModel(
        primaryAsset: String,
        fallbackAsset: String,
        fallbackDrawable: Int,
        rotationDegreesPerSecond: Float = 0f
    ) {
        pendingFallback = fallbackDrawable
        showLoading()
        val selectedAsset = when {
            hasAsset(primaryAsset) -> primaryAsset
            hasAsset(fallbackAsset) -> fallbackAsset
            else -> null
        }
        if (selectedAsset == null) {
            fail("No local model or fallback asset was found.")
            return
        }
        val params = buildString {
            append("mode=single&model=")
            append(Uri.encode(selectedAsset))
            append("&rotationSpeed=")
            append(rotationDegreesPerSecond)
        }
        openStage(params)
    }

    fun useTransparentBackground() {
        setBackgroundColor(Color.TRANSPARENT)
        clipToOutline = false
        outlineProvider = null
        clipChildren = false
        clipToPadding = false
    }

    fun setPart(slot: String, variant: String?) {
        val variantValue = variant?.let(JSONObject::quote) ?: "null"
        enqueue("window.TacnaStage?.setPart(${JSONObject.quote(slot)}, $variantValue)")
    }

    fun setCase(variant: String?) {
        val variantValue = variant?.let(JSONObject::quote) ?: "null"
        enqueue("window.TacnaStage?.setCase($variantValue)")
    }

    fun setRamVariants(variants: List<String>) {
        val jsonVariants = JSONArray().apply { variants.take(2).forEach(::put) }
        enqueue("window.TacnaStage?.setRamVariants($jsonVariants)")
    }

    fun setStorageVariants(variants: List<String>) {
        val jsonVariants = JSONArray().apply { variants.take(2).forEach(::put) }
        enqueue("window.TacnaStage?.setStorageVariants($jsonVariants)")
    }

    fun toggleViewMode() {
        enqueue("window.TacnaStage?.toggleViewMode()")
    }

    fun startFinalShowcase() {
        enqueue("window.TacnaStage?.startFinalShowcase()")
    }

    fun setGhostSlots(slots: List<String>) {
        val jsonSlots = JSONArray().apply { slots.forEach(::put) }
        enqueue("window.TacnaStage?.setGhostSlots($jsonSlots)")
    }

    fun highlight(slot: String?, color: Int = Color.rgb(46, 209, 139)) {
        val colorValue = String.format(Locale.US, "0x%06x", color and 0xFFFFFF)
        val slotValue = slot?.let(JSONObject::quote) ?: "null"
        enqueue("window.TacnaStage?.highlight($slotValue, $colorValue)")
    }

    fun focus(preset: String) {
        enqueue("window.TacnaStage?.focus(${JSONObject.quote(preset)})")
    }

    fun clear() {
        enqueue("window.TacnaStage?.clear()")
    }

    fun setReduceMotion(reduceMotion: Boolean = !context.animationsEnabled()) {
        enqueue("window.TacnaStage?.setReduceMotion($reduceMotion)")
    }

    fun pauseStage() {
        loader.pauseAnimation()
        webView?.apply {
            evaluateJavascript("window.TacnaStage?.pause()", null)
            onPause()
        }
    }

    fun resumeStage() {
        loader.resumeAnimation()
        webView?.apply {
            onResume()
            evaluateJavascript("window.TacnaStage?.resume()", null)
        }
    }

    fun release() {
        if (released) return
        released = true
        loader.hideLoading()
        pendingCommands.clear()
        webView?.apply {
            stopLoading()
            removeJavascriptInterface(BRIDGE_NAME)
            (parent as? ViewGroup)?.removeView(this)
            destroy()
        }
        webView = null
        ready = false
    }

    override fun onDetachedFromWindow() {
        release()
        super.onDetachedFromWindow()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN ||
            event.actionMasked == MotionEvent.ACTION_MOVE
        ) {
            parent?.requestDisallowInterceptTouchEvent(true)
        }
        val handled = super.dispatchTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_UP ||
            event.actionMasked == MotionEvent.ACTION_CANCEL
        ) {
            parent?.requestDisallowInterceptTouchEvent(false)
        }
        return handled
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun openStage(query: String) {
        released = false
        ready = false
        pendingCommands.clear()
        val viewer = ensureWebView()
        viewer.animate().cancel()
        viewer.alpha = 0f
        viewer.isClickable = false
        viewer.visibility = View.VISIBLE
        val reduceMotion = if (context.animationsEnabled()) "0" else "1"
        viewer.loadUrl("$STAGE_URL?$query&reduceMotion=$reduceMotion")
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun ensureWebView(): WebView {
        webView?.let { return it }
        val assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler(
                "/assets/",
                WebViewAssetLoader.AssetsPathHandler(context.applicationContext)
            )
            .build()
        val viewer = WebView(context).apply {
            setBackgroundColor(Color.TRANSPARENT)
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = false
                allowFileAccess = false
                allowContentAccess = false
                setSupportZoom(false)
                builtInZoomControls = false
                displayZoomControls = false
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            }
            addJavascriptInterface(StageBridge(), BRIDGE_NAME)
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView,
                    request: WebResourceRequest
                ): WebResourceResponse? {
                    if (request.url.host != ASSET_HOST) return forbiddenResponse()
                    val response = assetLoader.shouldInterceptRequest(request.url)
                    return response ?: notFoundResponse()
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView,
                    request: WebResourceRequest
                ): Boolean = request.url.host != ASSET_HOST

                override fun onReceivedError(
                    view: WebView,
                    request: WebResourceRequest,
                    error: WebResourceError
                ) {
                    if (request.isForMainFrame) fail("No se pudo cargar el escenario 3D.")
                }

                override fun onReceivedHttpError(
                    view: WebView,
                    request: WebResourceRequest,
                    errorResponse: WebResourceResponse
                ) {
                    if (request.isForMainFrame) {
                        fail("The local 3D stage returned HTTP ${errorResponse.statusCode}.")
                    }
                }
            }
            setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> parent?.requestDisallowInterceptTouchEvent(true)
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                        parent?.requestDisallowInterceptTouchEvent(false)
                }
                false
            }
        }
        webView = viewer
        addView(viewer, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        return viewer
    }

    private fun hasAsset(path: String): Boolean {
        return try {
            context.assets.open(path).use { true }
        } catch (_: IOException) {
            false
        }
    }

    private fun enqueue(script: String) {
        val viewer = webView
        if (ready && viewer != null) {
            viewer.evaluateJavascript(script, null)
        } else {
            pendingCommands += script
        }
    }

    private fun flushPendingCommands() {
        val viewer = webView ?: return
        while (pendingCommands.isNotEmpty()) {
            val commands = pendingCommands.toList()
            pendingCommands.clear()
            commands.forEach { script -> viewer.evaluateJavascript(script, null) }
        }
    }

    private fun handleEvent(eventJson: String) {
        mainHandler.post {
            if (released) return@post
            val event = JSONObject(eventJson)
            when (event.optString("type")) {
                "ready" -> {
                    ready = true
                    flushPendingCommands()
                }
                "sceneReady" -> showModel()
                "partTapped" -> event.optString("slot")
                    .takeIf { it.isNotBlank() }
                    ?.let { onPartTapped?.invoke(it) }
                "fatal" -> fail(event.optString("message").ifBlank { "Error del visor 3D." })
                "partFallback" -> Log.w(
                    TAG,
                    "slot=${event.optString("slot")} " +
                        "variant=${event.optString("variant")} fallback " +
                        "path=${event.optString("path")}"
                )
                "partMounted" -> {
                    val slot = event.optString("slot")
                    if (slot.isNotBlank()) {
                        webView?.evaluateJavascript(
                            "window.TacnaStage?.confirmPartMounted(${JSONObject.quote(slot)})",
                            null
                        )
                    }
                    if ((context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
                        Log.d(
                            TAG,
                            "slot=$slot " +
                                "variant=${event.optString("variant")} " +
                                "path=${event.optString("path")} " +
                                "position=${event.optJSONArray("position")} " +
                                "rotation=${event.optJSONArray("rotation")} " +
                                "scale=${event.optJSONArray("scale")}"
                        )
                    }
                }
                "partError" -> Log.w(
                    TAG,
                    "3D part failed: slot=${event.optString("slot")} " +
                        "path=${event.optString("path")} msg=${event.optString("msg")}"
                )
            }
        }
    }

    private fun showModel() {
        loading = false
        loader.hideLoading()
        fallback.visibility = View.GONE
        webView?.apply {
            visibility = View.VISIBLE
            isClickable = true
            if (!context.animationsEnabled()) {
                alpha = 1f
            } else {
                alpha = 0f
                animate().cancel()
                animate()
                    .alpha(1f)
                    .setDuration(180L)
                    .setInterpolator(Motion.EaseOut)
                    .start()
            }
        }
    }

    private fun showLoading() {
        loading = true
        fallback.setImageResource(pendingFallback)
        fallback.alpha = 1f
        fallback.visibility = View.VISIBLE
        webView?.apply {
            animate().cancel()
            alpha = 0f
            isClickable = false
            visibility = View.VISIBLE
        }
        loader.showLoading()
    }

    private fun showFallback() {
        val animateFallback = loading && context.animationsEnabled()
        loading = false
        loader.hideLoading()
        fallback.setImageResource(pendingFallback)
        fallback.animate().cancel()
        fallback.alpha = if (animateFallback) 0f else 1f
        fallback.visibility = View.VISIBLE
        webView?.apply {
            animate().cancel()
            alpha = 0f
            isClickable = false
            visibility = View.GONE
        }
        if (animateFallback) {
            fallback.animate()
                .alpha(1f)
                .setDuration(180L)
                .setInterpolator(Motion.EaseOut)
                .start()
        }
    }

    private fun fail(message: String) {
        ready = false
        showFallback()
        Log.e(TAG, message)
        onFatalError?.invoke(message)
    }

    private fun forbiddenResponse() = WebResourceResponse(
        "text/plain",
        "utf-8",
        403,
        "Forbidden",
        emptyMap(),
        ByteArrayInputStream(ByteArray(0))
    )

    private fun notFoundResponse() = WebResourceResponse(
        "text/plain",
        "utf-8",
        404,
        "Not Found",
        emptyMap(),
        ByteArrayInputStream(ByteArray(0))
    )

    private inner class StageBridge {
        @JavascriptInterface
        fun onEvent(eventJson: String) {
            handleEvent(eventJson)
        }

        @JavascriptInterface
        fun onSceneReady() {
            mainHandler.post {
                if (!released) showModel()
                if (!released) onSceneReady?.invoke()
            }
        }
    }

    private companion object {
        const val ASSET_HOST = "appassets.androidplatform.net"
        const val STAGE_URL = "https://$ASSET_HOST/assets/3d/stage/index.html"
        const val BRIDGE_NAME = "AndroidBridge"
        const val TAG = "PcStageView"
    }
}
