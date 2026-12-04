package com.example.tacnalaptop_servicios_web.ui.showcase

import android.annotation.SuppressLint
import android.content.Context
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
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebChromeClient
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.webkit.WebViewAssetLoader
import com.example.tacnalaptop_servicios_web.BuildConfig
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
    private var isPageReady = false
    private var released = false
    private var loading = false
    private var pendingFallback = R.drawable.clay_gabinete
    private val pendingJsCalls = mutableListOf<String>()
    private val partVariants = linkedMapOf<String, String>()
    private var caseStateKnown = false
    private var caseVariant: String? = null
    private var ramVariants: List<String> = emptyList()
    private var storageVariants: List<String> = emptyList()
    private var ghostSlots: List<String> = emptyList()
    private var focusPreset = "general"
    private var buildCompleteMode = false
    private var highlightSlot: String? = null
    private var highlightColor = Color.rgb(46, 209, 139)
    private var reduceMotion = !context.animationsEnabled()
    private var lastLoadingState = false
    private var stageTapPointerId = MotionEvent.INVALID_POINTER_ID
    private var stageTapStartedAt = 0L
    private var stageTapStartX = 0f
    private var stageTapStartY = 0f
    private var stageTapEligible = false
    var onPartTapped: ((String) -> Unit)? = null
    var onStageTap: (() -> Unit)? = null
    var onSceneReady: (() -> Unit)? = null
    var onFatalError: ((String) -> Unit)? = null
    var onLoadingStateChanged: ((Boolean) -> Unit)? = null
    var onDiagnostic: ((String) -> Unit)? = null
    var onShowcasePinsUpdated: ((String) -> Unit)? = null
    private var fullShowcaseMode = false
    private var hudHidden = false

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
        when (slot) {
            "ram" -> {
                setRamVariants(if (variant == null) emptyList() else listOf(variant))
                return
            }
            "ssd" -> {
                setStorageVariants(if (variant == null) emptyList() else listOf(variant))
                return
            }
            else -> if (variant == null) partVariants.remove(slot)
            else partVariants[slot] = variant
        }
        val variantValue = variant?.let(JSONObject::quote) ?: "null"
        enqueue("window.TacnaStage?.setPart(${JSONObject.quote(slot)}, $variantValue)")
    }

    fun setCase(variant: String?) {
        caseStateKnown = true
        caseVariant = variant
        val variantValue = variant?.let(JSONObject::quote) ?: "null"
        enqueue("window.TacnaStage?.setCase($variantValue)")
    }

    fun setRamVariants(variants: List<String>) {
        ramVariants = variants.take(2).toList()
        val jsonVariants = JSONArray().apply { ramVariants.forEach(::put) }
        enqueue("window.TacnaStage?.setRamVariants($jsonVariants)")
    }

    fun setStorageVariants(variants: List<String>) {
        storageVariants = variants.take(2).toList()
        val jsonVariants = JSONArray().apply { storageVariants.forEach(::put) }
        enqueue("window.TacnaStage?.setStorageVariants($jsonVariants)")
    }

    fun toggleViewMode() {
        enqueue("window.TacnaStage?.toggleViewMode()")
    }

    fun startFinalShowcase() {
        setBuildCompleteMode(true)
    }

    fun focusComponent(slot: String) {
        focusPreset = slot
        enqueue("window.TacnaStage?.focusComponent(${JSONObject.quote(slot)})")
    }

    fun setBuildCompleteMode(enabled: Boolean) {
        buildCompleteMode = enabled
        enqueue("window.TacnaStage?.setBuildCompleteMode($enabled)")
    }

    fun setFullShowcaseMode(enabled: Boolean) {
        fullShowcaseMode = enabled
        enqueue("window.TacnaStage?.setFullShowcaseMode($enabled)")
    }

    fun setHudHidden(enabled: Boolean) {
        hudHidden = enabled
        enqueue("window.TacnaStage?.setHudHidden($enabled)")
    }

    fun setGhostSlots(slots: List<String>) {
        ghostSlots = slots.toList()
        val jsonSlots = JSONArray().apply { ghostSlots.forEach(::put) }
        enqueue("window.TacnaStage?.setGhostSlots($jsonSlots)")
    }

    fun highlight(slot: String?, color: Int = Color.rgb(46, 209, 139)) {
        highlightSlot = slot
        highlightColor = color and 0xFFFFFF
        val colorValue = String.format(Locale.US, "0x%06x", highlightColor)
        val slotValue = slot?.let(JSONObject::quote) ?: "null"
        enqueue("window.TacnaStage?.highlight($slotValue, $colorValue)")
    }

    fun focus(preset: String) {
        focusPreset = preset
        enqueue("window.TacnaStage?.focus(${JSONObject.quote(preset)})")
    }

    fun clear() {
        partVariants.clear()
        ramVariants = emptyList()
        storageVariants = emptyList()
        ghostSlots = emptyList()
        focusPreset = "general"
        buildCompleteMode = false
        highlightSlot = null
        caseStateKnown = false
        caseVariant = null
        enqueue("window.TacnaStage?.clear()")
    }

    fun setReduceMotion(reduceMotion: Boolean = !context.animationsEnabled()) {
        this.reduceMotion = reduceMotion
        enqueue("window.TacnaStage?.setReduceMotion($reduceMotion)")
    }

    fun pauseStage() {
        resetStageTap()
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
        resetStageTap()
        if (lastLoadingState) {
            lastLoadingState = false
            onLoadingStateChanged?.invoke(false)
        }
        released = true
        loader.hideLoading()
        pendingJsCalls.clear()
        webView?.apply {
            evaluateJavascript("window.TacnaStage?.pause()", null)
            onPause()
            stopLoading()
            removeJavascriptInterface(BRIDGE_NAME)
            (parent as? ViewGroup)?.removeView(this)
            destroy()
        }
        webView = null
        isPageReady = false
    }

    override fun onDetachedFromWindow() {
        release()
        super.onDetachedFromWindow()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        val simpleTap = trackStageTap(event)
        if (event.actionMasked == MotionEvent.ACTION_DOWN ||
            event.actionMasked == MotionEvent.ACTION_MOVE
        ) {
            parent?.requestDisallowInterceptTouchEvent(true)
        }
        val handled = super.dispatchTouchEvent(event)
        if (simpleTap) onStageTap?.invoke()
        if (event.actionMasked == MotionEvent.ACTION_UP ||
            event.actionMasked == MotionEvent.ACTION_CANCEL
        ) {
            parent?.requestDisallowInterceptTouchEvent(false)
        }
        return handled
    }

    private fun trackStageTap(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                stageTapPointerId = event.getPointerId(0)
                stageTapStartedAt = event.eventTime
                stageTapStartX = event.x
                stageTapStartY = event.y
                stageTapEligible = true
            }
            MotionEvent.ACTION_POINTER_DOWN -> stageTapEligible = false
            MotionEvent.ACTION_MOVE -> {
                val pointerIndex = event.findPointerIndex(stageTapPointerId)
                if (pointerIndex < 0) {
                    stageTapEligible = false
                } else {
                    val dx = event.getX(pointerIndex) - stageTapStartX
                    val dy = event.getY(pointerIndex) - stageTapStartY
                    if (dx * dx + dy * dy >= TAP_SLOP_PX * TAP_SLOP_PX) {
                        stageTapEligible = false
                    }
                }
            }
            MotionEvent.ACTION_UP -> {
                val isSimpleTap = stageTapEligible &&
                    event.getPointerId(0) == stageTapPointerId &&
                    event.eventTime - stageTapStartedAt < TAP_TIMEOUT_MS
                resetStageTap()
                return isSimpleTap
            }
            MotionEvent.ACTION_CANCEL -> resetStageTap()
        }
        return false
    }

    private fun resetStageTap() {
        stageTapPointerId = MotionEvent.INVALID_POINTER_ID
        stageTapStartedAt = 0L
        stageTapEligible = false
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun openStage(query: String) {
        released = false
        isPageReady = false
        pendingJsCalls.clear()
        updateLoadingState(false)
        val viewer = ensureWebView()
        viewer.animate().cancel()
        viewer.alpha = 0f
        viewer.isClickable = false
        viewer.visibility = View.VISIBLE
        val reduceMotion = if (context.animationsEnabled()) "0" else "1"
        val diagnostics = if (BuildConfig.DEBUG) "&diagnostics=1" else ""
        val debug = if (BuildConfig.DEBUG) "&debug=1" else ""
        viewer.loadUrl("$STAGE_URL?$query&reduceMotion=$reduceMotion$diagnostics$debug")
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
            webChromeClient = if (BuildConfig.DEBUG) {
                object : WebChromeClient() {
                    override fun onConsoleMessage(consoleMessage: ConsoleMessage): Boolean {
                        val severity = when (consoleMessage.messageLevel()) {
                            ConsoleMessage.MessageLevel.ERROR -> "ERROR"
                            ConsoleMessage.MessageLevel.WARNING -> "WARN"
                            else -> "INFO"
                        }
                        publishDiagnostic(
                            "$severity: console ${consoleMessage.messageLevel()} " +
                                "${consoleMessage.message()} " +
                                "(${consoleMessage.sourceId()}:${consoleMessage.lineNumber()})"
                        )
                        return true
                    }
                }
            } else {
                null
            }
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
        if (isPageReady && viewer != null) {
            viewer.evaluateJavascript(script, null)
        } else {
            pendingJsCalls += script
        }
    }

    private fun flushPendingCommands() {
        val viewer = webView ?: return
        while (pendingJsCalls.isNotEmpty()) {
            val calls = pendingJsCalls.toList()
            pendingJsCalls.clear()
            calls.forEach { script -> viewer.evaluateJavascript(script, null) }
        }
    }

    private fun markStageReady() {
        if (released || isPageReady) return
        isPageReady = true
        flushPendingCommands()
        syncState()
    }

    private fun syncState() {
        val state = JSONObject()
            .put("caseStateKnown", caseStateKnown)
            .put("caseVariant", caseVariant ?: JSONObject.NULL)
            .put("parts", JSONObject().apply {
                partVariants.forEach { (slot, variant) -> put(slot, variant) }
            })
            .put("ramVariants", JSONArray().apply { ramVariants.forEach(::put) })
            .put("storageVariants", JSONArray().apply { storageVariants.forEach(::put) })
            .put("ghostSlots", JSONArray().apply { ghostSlots.forEach(::put) })
            .put("focus", focusPreset)
            .put("buildCompleteMode", buildCompleteMode)
            .put("highlight", highlightSlot ?: JSONObject.NULL)
            .put("highlightColor", highlightColor)
            .put("reduceMotion", reduceMotion)
        webView?.evaluateJavascript("window.TacnaStage?.syncState($state)", null)
    }

    private fun updateLoadingState(isLoading: Boolean) {
        if (released || lastLoadingState == isLoading) return
        lastLoadingState = isLoading
        onLoadingStateChanged?.invoke(isLoading)
    }

    private fun publishDiagnostic(message: String) {
        if (!BuildConfig.DEBUG) return
        if (Looper.myLooper() == Looper.getMainLooper()) {
            onDiagnostic?.invoke(message)
        } else {
            mainHandler.post { onDiagnostic?.invoke(message) }
        }
    }

    private fun handleEvent(eventJson: String) {
        mainHandler.post {
            if (released) return@post
            val event = JSONObject(eventJson)
            when (event.optString("type")) {
                "ready" -> markStageReady()
                "sceneReady" -> showModel()
                "partTapped" -> event.optString("slot")
                    .takeIf { it.isNotBlank() }
                    ?.let { onPartTapped?.invoke(it) }
                "showcasePinsUpdated" -> {
                    if (fullShowcaseMode) {
                        onShowcasePinsUpdated?.invoke(event.optJSONArray("pins")?.toString() ?: "[]")
                    }
                }
                "fatal" -> fail(event.optString("message").ifBlank { "Error del visor 3D." })
                "partFallback" -> {
                    val message = "slot=${event.optString("slot")} " +
                        "variant=${event.optString("variant")} fallback " +
                        "path=${event.optString("path")}"
                    publishDiagnostic("WARN: partFallback $message")
                    Log.w(TAG, message)
                }
                "partMounted" -> {
                    val slot = event.optString("slot")
                    if (BuildConfig.DEBUG) {
                        val message = "slot=$slot " +
                            "variant=${event.optString("variant")} " +
                            "path=${event.optString("path")} " +
                            "position=${event.optJSONArray("position")} " +
                            "rotation=${event.optJSONArray("rotation")} " +
                            "scale=${event.optJSONArray("scale")}"
                        publishDiagnostic("INFO: partMounted $message")
                        Log.d(
                            TAG,
                            message
                        )
                    }
                }
                "partError" -> {
                    val message = "slot=${event.optString("slot")} " +
                        "path=${event.optString("path")} msg=${event.optString("msg")}"
                    publishDiagnostic("ERROR: partError $message")
                    Log.w(TAG, "3D part failed: $message")
                }
                "jsError" -> {
                    if (BuildConfig.DEBUG) {
                        val source = event.optString("source").ifBlank { "unknown source" }
                        val line = event.optInt("line").takeIf { it > 0 }?.let { ":$it" }.orEmpty()
                        val message = "JavaScript: ${event.optString("message")} ($source$line)"
                        publishDiagnostic("ERROR: $message")
                        Log.e(TAG, message)
                    }
                }
                "loadingStateChanged" ->
                    updateLoadingState(event.optBoolean("isLoading"))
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
        isPageReady = false
        updateLoadingState(false)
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
        fun onStageReady() {
            mainHandler.post { markStageReady() }
        }

        @JavascriptInterface
        fun onLoadingStateChanged(isLoading: Boolean) {
            mainHandler.post { updateLoadingState(isLoading) }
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
        const val TAP_TIMEOUT_MS = 220L
        val TAP_SLOP_PX = 10f * android.content.res.Resources.getSystem()
            .displayMetrics.density
    }
}
