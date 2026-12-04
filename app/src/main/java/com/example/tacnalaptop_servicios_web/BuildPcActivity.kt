package com.example.tacnalaptop_servicios_web

import android.content.Intent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ImageView
import android.widget.Spinner
import android.widget.ScrollView
import android.widget.TextView
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.IntentCompat
import com.android.volley.Request
import com.android.volley.RequestQueue
import com.android.volley.toolbox.JsonArrayRequest
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.Volley
import com.example.tacnalaptop_servicios_web.ui.applyBrandSystemBars
import com.example.tacnalaptop_servicios_web.ui.components.LiquidLoadingOverlay
import com.example.tacnalaptop_servicios_web.ui.motion.Haptic
import com.example.tacnalaptop_servicios_web.ui.motion.Motion
import com.example.tacnalaptop_servicios_web.ui.motion.animationsEnabled
import com.example.tacnalaptop_servicios_web.ui.motion.animatePrice
import com.example.tacnalaptop_servicios_web.ui.motion.dp
import com.example.tacnalaptop_servicios_web.ui.motion.formatPrice
import com.example.tacnalaptop_servicios_web.ui.motion.haptic
import com.example.tacnalaptop_servicios_web.ui.motion.pressScale
import com.example.tacnalaptop_servicios_web.ui.showcase.PcStageView
import com.example.tacnalaptop_servicios_web.ui.showcase.CalloutPinView
import com.example.tacnalaptop_servicios_web.ui.showcase.ShowcasePin
import com.example.tacnalaptop_servicios_web.ui.showcase.installAmbientGlassBackdrop
import com.example.tacnalaptop_servicios_web.ui.showcase.loadAnimatedWebp
import com.google.android.material.button.MaterialButton
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.card.MaterialCardView
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BuildPcActivity : AppCompatActivity() {
    private val requiredGhostSlots = listOf("placa", "cpu", "ram", "ssd", "psu")
    private val stages = listOf(
        BuildStep("placa", "01 · Placa madre"),
        BuildStep("cpu", "02 · Procesador"),
        BuildStep("ram", "03 · Memoria RAM"),
        BuildStep("gpu", "04 · Tarjeta gráfica"),
        BuildStep("ssd", "05 · Almacenamiento"),
        BuildStep("cooler", "06 · Refrigeración"),
        BuildStep("psu", "07 · Fuente de poder"),
        BuildStep("case", "08 · Gabinete")
    )
    private val selectedProducts = mutableMapOf<String, Product>()
    private val multiSelections = mutableMapOf<String, MutableList<Product>>()
    private val quantities = mutableMapOf<String, Int>()
    private lateinit var caseSelector: Spinner
    private lateinit var productSpinner: Spinner
    private lateinit var unit1Spinner: Spinner
    private lateinit var unit2Spinner: Spinner
    private lateinit var stepText: TextView
    private lateinit var hudTitle: TextView
    private lateinit var hintText: TextView
    private lateinit var totalText: TextView
    private lateinit var selectionSummary: TextView
    private lateinit var productChooser: TextView
    private lateinit var productSelector: View
    private lateinit var selectionControls: View
    private lateinit var controlsScroll: ScrollView
    private lateinit var finalizeButton: MaterialButton
    private lateinit var editPiecesButton: MaterialButton
    private lateinit var session: SessionManager
    private lateinit var queue: RequestQueue
    private lateinit var stageView: PcStageView
    private lateinit var showcasePinOverlay: CalloutPinView
    private lateinit var fullShowcaseBottom: View
    private lateinit var buildHudLayout: View
    private lateinit var checkResults: LinearLayout
    private lateinit var showAllOptionsButton: View
    private lateinit var retryStageButton: MaterialButton
    private lateinit var loadingBadge: View
    private lateinit var loadingProgress: View
    private var liquidOverlay: LiquidLoadingOverlay? = null
    private var liquidStageReady = false
    private var liquidProductsReady = false
    private var currentStage = 0
    private var currentTotal = 0.0
    private var lastNavClickElapsedMs = 0L
    private var stageLoading = false
    private var showAllOptions = false
    private var orderRequestInFlight = false
    private var products: List<Product> = emptyList()
    private var stageHintText = ""
    private var diagnosticScroll: ScrollView? = null
    private var diagnosticText: TextView? = null
    private var diagnosticCollapsedText: TextView? = null
    private var buildComplete = false
    private var selectionSpinnerGeneration = 0
    private var caseSpinnerGeneration = 0
    private var controlsHidden = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = SessionManager(this)
        if (session.isLoggedIn() && !session.isCustomer()) {
            finish()
            return
        }
        if (BuildConfig.DEBUG && savedInstanceState == null) {
            DiagnosticsLog.setCaseName(null)
        }
        PcCompatibilityBrain.initialize(applicationContext)
        setContentView(R.layout.activity_build_pc)
        liquidOverlay = LiquidLoadingOverlay.attachToEnteringActivity(
            this,
            getString(R.string.liquid_loading_build_pc),
            minDurationMs = 2_500L,
            autoDismiss = false
        )
        installAmbientGlassBackdrop()
        applyBrandSystemBars()
        queue = Volley.newRequestQueue(applicationContext)
        products = IntentCompat.getSerializableExtra(
            intent,
            EXTRA_PRODUCTS,
            ArrayList::class.java
        )
            ?.mapNotNull { it as? Product }
            .orEmpty()
            .filter { it.activo == 1 }
        liquidProductsReady = products.isNotEmpty()
        log5600gClassification(products)

        caseSelector = findViewById(R.id.spBuildQuickCase)
        productSpinner = findViewById(R.id.spBuildProduct)
        unit1Spinner = findViewById(R.id.spBuildUnit1)
        unit2Spinner = findViewById(R.id.spBuildUnit2)
        stepText = findViewById(R.id.tvBuildPcStep)
        hudTitle = findViewById(R.id.tvBuildHudTitle)
        hintText = findViewById(R.id.tvBuildPcHint)
        totalText = findViewById(R.id.tvBuildPcTotal)
        selectionSummary = findViewById(R.id.tvBuildSelectionSummary)
        productChooser = findViewById(R.id.tvBuildProductChooser)
        productSelector = findViewById(R.id.buildProductSelector)
        selectionControls = findViewById(R.id.buildSelectionControls)
        controlsScroll = findViewById(R.id.buildControlsScroll)
        finalizeButton = findViewById(R.id.btnBuildPcFinalize)
        editPiecesButton = findViewById(R.id.btnBuildEditPieces)
        checkResults = findViewById(R.id.layoutBuildChecks)
        showAllOptionsButton = findViewById(R.id.btnShowAllBuildOptions)
        stageView = findViewById(R.id.pcBuildStage)
        showcasePinOverlay = findViewById(R.id.showcasePinOverlay)
        fullShowcaseBottom = findViewById(R.id.layoutFullShowcaseBottom)
        buildHudLayout = findViewById(R.id.buildHudLayout)
        retryStageButton = findViewById(R.id.btnRetryBuildStage)
        loadingBadge = findViewById(R.id.layout3dLoadingBadge)
        loadingProgress = findViewById(R.id.progressBuild3dLoading)
        if (BuildConfig.DEBUG) {
            WebView.setWebContentsDebuggingEnabled(true)
            setupDiagnosticPanel()
            stageView.onDiagnostic = ::appendDiagnostic
        }
        stageView.onLoadingStateChanged = ::updateStageLoadingBadge
        stageView.useTransparentBackground()
        stageView.onSceneReady = {
            liquidStageReady = true
            retryStageButton.visibility = View.GONE
            syncCoolerPreview()
            renderCoolerStatus()
            markLiquidContentReadyIfReady()
        }
        stageView.onFatalError = {
            liquidStageReady = true
            updateStageLoadingBadge(false)
            retryStageButton.visibility = View.VISIBLE
            hintText.text = "No se pudo cargar el visor 3D. Puedes reintentarlo."
            markLiquidContentReadyIfReady()
        }
        stageView.onStageTap = ::toggleControlsPanel
        stageView.configureAssembler()
        stageView.setGhostSlots(requiredGhostSlots)
        stageView.setReduceMotion()
        stageView.onPartTapped = ::onStagePartTapped
        stageView.onShowcasePinsUpdated = ::updateShowcasePins
        productSelector.setOnClickListener {
            val slot = stages.getOrNull(currentStage)?.slot
            if (slot == "ram" || slot == "ssd") unit1Spinner.performClick()
            else productSpinner.performClick()
        }
        selectionSummary.setOnClickListener {
            if (unit2Spinner.visibility == View.VISIBLE) unit2Spinner.performClick()
        }
        retryStageButton.apply {
            pressScale()
            setOnClickListener { retryStage() }
        }
        findViewById<View>(R.id.btnBuildPcBack).apply {
            pressScale()
            setOnClickListener { finish() }
        }
        findViewById<View>(R.id.btnBuildPcPrevious).apply {
            pressScale()
            setOnClickListener { goToPreviousStage() }
        }
        findViewById<MaterialButton>(R.id.btnBuildPcNext).apply {
            pressScale()
            setOnClickListener {
                if (currentStage < stages.lastIndex) goToNextStage() else showOrderSummary()
            }
        }
        findViewById<View>(R.id.btnBuildPcSkip).apply {
            pressScale()
            setOnClickListener { applyPrimarySelection(null) }
        }
        findViewById<View>(R.id.btnCreateOrder).apply {
            pressScale()
            setOnClickListener { showOrderSummary() }
        }
        finalizeButton.apply {
            pressScale()
            setOnClickListener { finalizeBuild() }
        }
        editPiecesButton.apply {
            pressScale()
            setOnClickListener { editBuild() }
        }
        findViewById<View>(R.id.btnToggleShowcaseLabels).apply {
            pressScale()
            setOnClickListener {
                val button = it as MaterialButton
                val currentlyVisible = showcasePinOverlay.visibility == View.VISIBLE
                showcasePinOverlay.visibility = if (currentlyVisible) View.GONE else View.VISIBLE
                button.text = if (currentlyVisible) "Mostrar etiquetas" else "Ocultar etiquetas"
            }
        }
        findViewById<View>(R.id.btnExitFullShowcase).apply {
            pressScale()
            setOnClickListener { editBuild() }
        }
        findViewById<View>(R.id.btnFullShowcaseOrder).apply {
            pressScale()
            setOnClickListener { showOrderSummary() }
        }
        showAllOptionsButton.setOnClickListener {
            showAllOptions = true
            renderStage()
        }
        totalText.text = formatPrice(0.0)
        if (products.isEmpty()) {
            hintText.text = "Cargando productos reales del catálogo..."
            loadProducts()
        } else {
            renderStage()
        }
        renderCompatibility()
    }

    override fun onResume() {
        super.onResume()
        if (::stageView.isInitialized) stageView.resumeStage()
    }

    override fun onPause() {
        if (::stageView.isInitialized) stageView.pauseStage()
        if (::controlsScroll.isInitialized) {
            controlsScroll.animate().cancel()
            controlsScroll.translationY = 0f
            controlsScroll.alpha = 1f
            controlsScroll.visibility = if (controlsHidden) View.GONE else View.VISIBLE
        }
        super.onPause()
    }

    override fun onDestroy() {
        if (::stageView.isInitialized) stageView.release()
        super.onDestroy()
    }

    private fun updateStageLoadingBadge(isLoading: Boolean) {
        stageLoading = isLoading
        val animationsEnabled = animationsEnabled()
        loadingProgress.visibility =
            if (isLoading && animationsEnabled) View.VISIBLE else View.GONE
        loadingBadge.animate().cancel()
        if (isLoading) {
            if (loadingBadge.visibility != View.VISIBLE) {
                loadingBadge.alpha = if (animationsEnabled) 0f else 1f
                loadingBadge.visibility = View.VISIBLE
            }
            if (animationsEnabled) {
                loadingBadge.animate()
                    .alpha(1f)
                    .setDuration(180L)
                    .setInterpolator(Motion.EaseOut)
                    .start()
            } else loadingBadge.alpha = 1f
        } else if (loadingBadge.visibility == View.VISIBLE) {
            if (!animationsEnabled) {
                loadingBadge.visibility = View.GONE
                loadingBadge.alpha = 1f
            } else {
                loadingBadge.animate()
                    .alpha(0f)
                    .setDuration(140L)
                    .setInterpolator(Motion.EaseOut)
                    .withEndAction {
                        if (!stageLoading) {
                            loadingBadge.visibility = View.GONE
                            loadingBadge.alpha = 1f
                        }
                    }
                    .start()
            }
        }
    }

    private fun toggleControlsPanel() {
        if (buildComplete) return
        controlsHidden = !controlsHidden
        stageView.setHudHidden(controlsHidden)
        controlsScroll.animate().cancel()
        if (!animationsEnabled()) {
            controlsScroll.visibility = if (controlsHidden) View.GONE else View.VISIBLE
            controlsScroll.alpha = 1f
            controlsScroll.translationY = 0f
            return
        }

        if (controlsHidden) {
            controlsScroll.animate()
                .alpha(0f)
                .translationY(controlsScroll.height + 12.dp)
                .setDuration(220L)
                .setInterpolator(Motion.EaseOut)
                .withLayer()
                .withEndAction {
                    if (controlsHidden) controlsScroll.visibility = View.GONE
                }
                .start()
        } else {
            val wasHidden = controlsScroll.visibility != View.VISIBLE
            controlsScroll.visibility = View.VISIBLE
            if (wasHidden) {
                controlsScroll.alpha = 0f
                controlsScroll.translationY = controlsScroll.height + 12.dp
            }
            controlsScroll.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(220L)
                .setInterpolator(Motion.EaseOut)
                .withLayer()
                .start()
        }
    }

    private fun setupDiagnosticPanel() {
        val frame = findViewById<FrameLayout>(R.id.buildStageFrame)
        val panel = MaterialCardView(this).apply {
            setCardBackgroundColor(Color.parseColor("#CC0D1117"))
            strokeColor = getColor(R.color.glass_border_subtle)
            strokeWidth = 1.dp.toInt()
            radius = 16.dp
            visibility = View.GONE
        }
        val collapsedText = TextView(this).apply {
            text = "Log 3D"
            textSize = 11f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            gravity = Gravity.CENTER_VERTICAL
            setTextColor(Color.WHITE)
            setPadding(10.dp.toInt(), 0, 10.dp.toInt(), 0)
        }
        val collapsedBar = MaterialCardView(this).apply {
            setCardBackgroundColor(Color.parseColor("#CC0D1117"))
            strokeColor = getColor(R.color.glass_border_subtle)
            strokeWidth = 1.dp.toInt()
            radius = 18.dp
            isClickable = true
            isFocusable = true
            contentDescription = "Abrir registro del visor 3D"
            addView(
                collapsedText,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            setOnClickListener {
                visibility = View.GONE
                panel.visibility = View.VISIBLE
                renderDiagnosticPanel()
            }
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(8.dp.toInt(), 6.dp.toInt(), 8.dp.toInt(), 8.dp.toInt())
        }
        val header = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            orientation = LinearLayout.HORIZONTAL
        }
        header.addView(TextView(this).apply {
            text = "Log 3D"
            textSize = 13f
            setTextColor(Color.parseColor("#F8FAFC"))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(MaterialButton(this).apply {
            text = "Copiar"
            isAllCaps = false
            textSize = 11f
            minWidth = 48.dp.toInt()
            layoutParams = LinearLayout.LayoutParams(76.dp.toInt(), 48.dp.toInt())
            setOnClickListener { copyDiagnostics() }
        })
        header.addView(MaterialButton(this).apply {
            text = "Cerrar"
            contentDescription = "Cerrar registro del visor 3D"
            isAllCaps = false
            textSize = 11f
            minWidth = 48.dp.toInt()
            layoutParams = LinearLayout.LayoutParams(76.dp.toInt(), 48.dp.toInt()).apply {
                marginStart = 4.dp.toInt()
            }
            setOnClickListener {
                panel.visibility = View.GONE
                collapsedBar.visibility = View.VISIBLE
            }
        })
        content.addView(header, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            48.dp.toInt()
        ))

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val lines = TextView(this).apply {
            textSize = 11f
            typeface = android.graphics.Typeface.MONOSPACE
            setTextColor(Color.parseColor("#F8FAFC"))
            setPadding(4.dp.toInt(), 2.dp.toInt(), 4.dp.toInt(), 2.dp.toInt())
        }
        scroll.addView(lines)
        content.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            0,
            1f
        ))
        panel.addView(content)
        frame.addView(panel, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            216.dp.toInt(),
            Gravity.TOP or Gravity.END
        ).apply {
            setMargins(72.dp.toInt(), 120.dp.toInt(), 8.dp.toInt(), 0)
        })
        frame.addView(collapsedBar, FrameLayout.LayoutParams(
            80.dp.toInt(),
            48.dp.toInt(),
            Gravity.TOP or Gravity.END
        ).apply {
            setMargins(0, 64.dp.toInt(), 12.dp.toInt(), 0)
        })
        retryStageButton.bringToFront()
        diagnosticCollapsedText = collapsedText
        diagnosticScroll = scroll
        diagnosticText = lines
        renderDiagnosticPanel()
    }

    private fun appendDiagnostic(message: String) {
        if (!BuildConfig.DEBUG || isFinishing || isDestroyed) return
        if (Looper.myLooper() != Looper.getMainLooper()) {
            runOnUiThread { appendDiagnostic(message) }
            return
        }
        val timestamp = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()).format(Date())
        DiagnosticsLog.append(timestamp, message)
        renderDiagnosticPanel()
    }

    private fun renderDiagnosticPanel() {
        val allLines = DiagnosticsLog.snapshot()
        val rendered = SpannableStringBuilder()
        allLines.forEachIndexed { index, line ->
            if (index > 0) rendered.append('\n')
            val start = rendered.length
            rendered.append(line.timestamp).append(' ').append(line.message)
            if (line.count > 1) rendered.append(" ×").append(line.count.toString())
            if (line.isError) {
                rendered.setSpan(
                    ForegroundColorSpan(getColor(R.color.danger_rose)),
                    start,
                    rendered.length,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
        }
        diagnosticText?.text = rendered
        diagnosticScroll?.post { diagnosticScroll?.fullScroll(View.FOCUS_DOWN) }
        val latestError = allLines.lastOrNull { it.isError }
        val summary = latestError ?: allLines.lastOrNull()
        val summaryText = summary?.let {
            "×${it.count} · ${it.message}"
        } ?: "Sin eventos"
        diagnosticCollapsedText?.apply {
            text = "Log 3D"
            contentDescription = "Log 3D · $summaryText"
        }
    }

    private fun copyDiagnostics() {
        val clipboard = getSystemService(ClipboardManager::class.java)
        val allLines = DiagnosticsLog.snapshot()
        val caseName = selectedProducts["case"]?.nombre
            ?: DiagnosticsLog.caseName()
            ?: "No seleccionado"
        val text = buildString {
            append("App: TACNALAPTOP ${BuildConfig.VERSION_NAME}\n")
            append("Gabinete: $caseName")
            if (allLines.isNotEmpty()) {
                append("\n\n")
                append(allLines.joinToString("\n") { line ->
                    buildString {
                        append(line.timestamp).append(' ').append(line.message)
                        if (line.count > 1) append(" ×").append(line.count)
                    }
                })
            }
        }
        clipboard.setPrimaryClip(
            ClipData.newPlainText(
                "Diagnóstico TACNALAPTOP",
                text
            )
        )
    }

    private fun retryStage() {
        retryStageButton.visibility = View.GONE
        hintText.text = "Preparando el visor 3D..."
        stageView.configureAssembler()
        selectedProducts["case"]?.let { product ->
            stageView.setCase(variantFor("case", product))
        }
        selectedProducts.forEach { (slot, product) ->
            if (slot != "case" && slot != "ram" && slot != "ssd" && slot != "cooler") {
                stageView.setPart(slot, variantFor(slot, product))
            }
        }
        syncCoolerPreview()
        selectedProducts["ram"]?.let { first ->
            val units = multiSelections["ram"].orEmpty().ifEmpty { listOf(first) }
            stageView.setRamVariants(units.map { variantFor("ram", it) })
        }
        selectedProducts["ssd"]?.let { first ->
            val units = multiSelections["ssd"].orEmpty().ifEmpty { listOf(first) }
            stageView.setStorageVariants(units.map { variantFor("ssd", it) })
        }
        stageView.setGhostSlots(requiredGhostSlots.filterNot(selectedProducts::containsKey))
        stageView.setReduceMotion()
        stageView.setBuildCompleteMode(buildComplete)
        if (!buildComplete) stageView.focusComponent(stages[currentStage].slot)
    }

    private fun loadProducts() {
        val request = JsonArrayRequest(
            Request.Method.GET,
            ApiConfig.BASE_URL + ApiConfig.PRODUCTOS,
            null,
            { response ->
                products = parseProducts(response).filter { it.activo == 1 }
                liquidProductsReady = true
                log5600gClassification(products)
                renderStage()
                if (products.isEmpty()) {
                    hintText.text = "El catálogo no tiene productos activos para armar una PC."
                }
                markLiquidContentReadyIfReady()
            },
            { error ->
                liquidProductsReady = true
                hintText.text = ApiErrorParser.message(error)
                markLiquidContentReadyIfReady()
            }
        )
        queue.add(request)
    }

    private fun markLiquidContentReadyIfReady() {
        if (liquidStageReady && liquidProductsReady) {
            liquidOverlay?.markContentReady()
        }
    }

    private fun renderStage() {
        val step = stages[currentStage]
        stepText.text = step.title
        hudTitle.text = "Armado 3D · Paso ${currentStage + 1} de ${stages.size}"
        caseSelector.visibility = View.GONE
        renderQuickCaseSelector()
        val candidates = products.filter { PcCompatibilityBrain.slotForProduct(it) == step.slot }
        val compatible = filterCompatible(step.slot, candidates)
        val matching = if (showAllOptions) candidates else compatible
        stageHintText = when {
            products.isEmpty() -> "No se pudieron cargar productos del catálogo."
            candidates.isNotEmpty() && compatible.isEmpty() && !showAllOptions ->
                "No hay opciones compatibles con la selección actual."
            matching.isEmpty() ->
                "Aún no hay productos disponibles en esta categoría. Puedes omitirla y continuar."
            else -> "Elige un componente disponible del catálogo."
        }
        hintText.text = stageHintText
        renderCoolerStatus()
        val isMulti = step.slot == "ram" || step.slot == "ssd"
        productSpinner.visibility = if (isMulti) View.GONE else View.VISIBLE
        if (!isMulti) {
            unit1Spinner.visibility = View.GONE
            unit2Spinner.visibility = View.GONE
            bindProductSpinner(step.slot, candidates, matching)
        }
        val previousButton = findViewById<MaterialButton>(R.id.btnBuildPcPrevious)
        val nextButton = findViewById<MaterialButton>(R.id.btnBuildPcNext)
        previousButton.isEnabled = currentStage > 0
        previousButton.alpha = if (currentStage > 0) 1f else 0.45f
        nextButton.isEnabled = true
        nextButton.alpha = 1f
        nextButton.contentDescription =
            if (currentStage < stages.lastIndex) "Siguiente paso" else "Ver resumen"
        findViewById<View>(R.id.btnBuildPcSkip).contentDescription =
            "Omitir ${step.title.substringAfter("·").trim()}"
        nextButton.text = if (currentStage < stages.lastIndex) "›" else "✓"
        showAllOptionsButton.visibility =
            if (candidates.isNotEmpty() && compatible.isEmpty() && !showAllOptions) View.VISIBLE
            else View.GONE
        (showAllOptionsButton as? MaterialButton)?.text =
            "Ver todos los productos (${candidates.size})"
        renderSelectedProduct(step.slot)
        if (isMulti) bindMultiUnitSpinners(step.slot, matching)
        renderStorageModelWarning()
    }

    private fun renderQuickCaseSelector() {
        caseSelector.visibility = View.GONE
        val selected = selectedProducts["case"]
        val cases = products
            .filter { PcCompatibilityBrain.slotForProduct(it) == "case" }
            .let { candidates ->
                val compatible = filterCompatible("case", candidates).toMutableList()
                if (selected != null && compatible.none { it.id == selected.id }) {
                    compatible += selected
                }
                compatible
            }
        val choices = listOf<Product?>(null) + cases
        val labels = choices.map { it?.nombre ?: "Gabinete" }
        val generation = ++caseSpinnerGeneration
        val selectedPosition = choices.indexOfFirst { it?.id == selected?.id }
            .coerceAtLeast(0)
        caseSelector.onItemSelectedListener = null
        caseSelector.adapter = buildSpinnerAdapter(labels)
        caseSelector.setSelection(selectedPosition, false)
        var boundPosition = selectedPosition
        caseSelector.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit

            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                if (generation != caseSpinnerGeneration || position == boundPosition) return
                boundPosition = position
                selectQuickCase(choices.getOrNull(position))
            }
        }
    }

    private fun selectQuickCase(product: Product?) {
        val caseIndex = stages.indexOfFirst { it.slot == "case" }
        if (caseIndex < 0) return
        val previousStage = currentStage
        currentStage = caseIndex
        try {
            applyPrimarySelection(product)
        } finally {
            currentStage = previousStage
        }
        renderStage()
    }

    private fun updateShowcasePins(pinsJson: String) {
        val pins = JSONArray(pinsJson)
        val slotTitles = mapOf(
            "case" to "Gabinete",
            "placa" to "Placa madre",
            "cpu" to "Procesador",
            "ram" to "Memoria RAM",
            "gpu" to "Tarjeta gráfica",
            "ssd" to "Almacenamiento",
            "cooler" to "Refrigeración",
            "psu" to "Fuente"
        )
        val fallbackBySlot = mapOf(
            "case" to R.drawable.clay_gabinete,
            "placa" to R.drawable.clay_placa,
            "cpu" to R.drawable.clay_cpu,
            "ram" to R.drawable.clay_ram,
            "gpu" to R.drawable.clay_gpu,
            "ssd" to R.drawable.clay_ssd,
            "cooler" to R.drawable.clay_cooler_stock,
            "psu" to R.drawable.clay_gabinete
        )
        val showcasePins = mutableListOf<ShowcasePin>()
        for (index in 0 until pins.length()) {
            val pin = pins.optJSONObject(index) ?: continue
            val slot = pin.optString("slot")
            if (!selectedProducts.containsKey(slot)) continue
            val selectedProduct = selectedProducts[slot] ?: continue
            val units = if (slot == "ram" || slot == "ssd") {
                multiSelections[slot].orEmpty().ifEmpty { listOf(selectedProduct) }
            } else {
                listOf(selectedProduct)
            }
            val product = units.first()
            val price = formatPrice(units.sumOf { it.precio })
            showcasePins += ShowcasePin(
                slot = slot,
                label = product.nombre,
                x = pin.optDouble("x", 0.5).toFloat(),
                y = pin.optDouble("y", 0.5).toFloat(),
                imageUrl = product.imagen,
                fallbackRes = fallbackBySlot[slot] ?: R.drawable.clay_gabinete,
                slotTitle = slotTitles[slot] ?: slot,
                priceText = price
            )
        }
        showcasePinOverlay.setShowcasePins(showcasePins)
    }

    private fun finalizeBuild() {
        if (selectedProducts.isEmpty()) {
            hintText.text = "Selecciona al menos un componente del catálogo."
            return
        }
        buildComplete = true
        stageView.setBuildCompleteMode(true)
        stageView.setFullShowcaseMode(true)
        stageView.setHudHidden(true)
        buildHudLayout.visibility = View.GONE
        showcasePinOverlay.visibility = View.VISIBLE
        fullShowcaseBottom.visibility = View.VISIBLE
        caseSelector.visibility = View.GONE
        selectionControls.visibility = View.GONE
        finalizeButton.visibility = View.GONE
        editPiecesButton.visibility = View.GONE
        findViewById<View>(R.id.btnCreateOrder).visibility = View.GONE
    }

    private fun editBuild() {
        buildComplete = false
        controlsScroll.animate().cancel()
        controlsHidden = false
        controlsScroll.alpha = 1f
        controlsScroll.translationY = 0f
        stageView.setBuildCompleteMode(false)
        stageView.setFullShowcaseMode(false)
        stageView.setHudHidden(false)
        stageView.focusComponent(stages[currentStage].slot)
        buildHudLayout.visibility = View.VISIBLE
        showcasePinOverlay.visibility = View.GONE
        fullShowcaseBottom.visibility = View.GONE
        caseSelector.visibility = View.GONE
        selectionControls.visibility = View.VISIBLE
        controlsScroll.visibility = View.VISIBLE
        finalizeButton.visibility = View.VISIBLE
        editPiecesButton.visibility = View.GONE
        findViewById<View>(R.id.btnCreateOrder).visibility = View.GONE
        renderStage()
        renderCompatibility()
    }

    private fun filterCompatible(
        slot: String,
        candidates: List<Product>,
        quantityOverride: Int? = null
    ): List<Product> {
        return when (slot) {
            "cpu" -> {
                val board = selectedProducts["placa"] ?: return candidates
                candidates.filter { PcCompatibilityBrain.compatible(it, board) }
            }
            "placa" -> {
                val cpu = selectedProducts["cpu"] ?: return candidates
                val case = selectedProducts["case"]
                candidates.filter { board ->
                    PcCompatibilityBrain.compatible(cpu, board) &&
                        (case == null || PcCompatibilityBrain.compatibleFormFactor(board, case))
                }
            }
            "ram" -> {
                val board = selectedProducts["placa"] ?: return candidates
                candidates.filter { PcCompatibilityBrain.compatible(null, board, it) }
            }
            "gpu" -> {
                val cpu = selectedProducts["cpu"]
                val case = selectedProducts["case"]
                candidates.filter { gpu ->
                    (cpu == null || cpu.let(PcCompatibilityBrain::profile).hasIntegratedGraphics != false ||
                        PcCompatibilityBrain.profile(gpu).gpuLengthMm == null ||
                        case == null ||
                        PcCompatibilityBrain.compatibleGpuClearance(gpu, case))
                }
            }
            "ssd" -> {
                val board = selectedProducts["placa"] ?: return candidates
                candidates.filter { drive ->
                    PcCompatibilityBrain.compatibleStorageCapacity(
                        board,
                        quantityOverride ?: quantities["ssd"] ?: 1,
                        drive
                    )
                }
            }
            "case" -> {
                val board = selectedProducts["placa"] ?: return candidates
                candidates.filter { PcCompatibilityBrain.compatibleFormFactor(board, it) }
            }
            else -> candidates
        }
    }

    private fun applyPrimarySelection(product: Product?) {
        val step = stages[currentStage]
        val priorTotal = currentTotal
        if (product == null) {
            selectedProducts.remove(step.slot)
            if (step.slot == "ram" || step.slot == "ssd") {
                multiSelections.remove(step.slot)
                syncMultiStage(step.slot)
            }
            quantities.remove(step.slot)
            if (step.slot == "case") stageView.setCase(null)
            else if (step.slot == "cpu") {
                stageView.setPart("cpu", null)
                syncCoolerPreview()
            } else if (step.slot == "cooler") syncCoolerPreview()
            else if (step.slot != "ram" && step.slot != "ssd") {
                stageView.setPart(step.slot, null)
            }
        } else {
            selectedProducts[step.slot] = product
            if (step.slot == "ram" || step.slot == "ssd") {
                val units = multiSelections.getOrPut(step.slot) { mutableListOf() }
                if (units.isEmpty()) units += product
                else units[0] = product
                if (units.size > 2) units.subList(2, units.size).clear()
                quantities[step.slot] = units.size
                syncMultiStage(step.slot)
            } else {
                quantities[step.slot] = 1
                if (step.slot == "case") stageView.setCase(variantFor("case", product))
                else if (step.slot == "cpu") {
                    stageView.setPart("cpu", variantFor("cpu", product))
                    syncCoolerPreview()
                } else if (step.slot == "cooler") syncCoolerPreview()
                else stageView.setPart(step.slot, variantFor(step.slot, product))
            }
        }
        stageView.highlight(step.slot)
        stageView.focusComponent(step.slot)
        if (BuildConfig.DEBUG && step.slot == "case") {
            DiagnosticsLog.setCaseName(product?.nombre)
        }
        reconcileQuantities()
        stageView.setGhostSlots(requiredGhostSlots.filterNot(selectedProducts::containsKey))
        currentTotal = calculateTotal()
        totalText.animatePrice(priorTotal, currentTotal)
        renderStage()
        renderCompatibility()
        renderStorageModelWarning()
    }

    private fun syncCoolerPreview() {
        val explicitCooler = selectedProducts["cooler"]
        if (explicitCooler != null) {
            stageView.setPart("cooler", variantFor("cooler", explicitCooler))
            return
        }
        val cpu = selectedProducts["cpu"]
        val variant = when {
            cpu == null -> null
            PcCompatibilityBrain.isOemProcessor(cpu) -> null
            else -> "stock"
        }
        stageView.setPart("cooler", variant)
    }

    private fun renderCoolerStatus() {
        if (stages.getOrNull(currentStage)?.slot != "cooler" ||
            selectedProducts["cooler"] != null
        ) return
        val cpu = selectedProducts["cpu"] ?: return
        stageHintText = if (PcCompatibilityBrain.isOemProcessor(cpu)) {
            "El procesador seleccionado es versión OEM y requiere agregar un cooler compatible."
        } else {
            "Se está usando el cooler de stock incluido con el procesador."
        }
        hintText.text = stageHintText
    }

    private fun applySecondSelection(product: Product) {
        val slot = stages[currentStage].slot
        if (slot != "ram" && slot != "ssd") return
        val units = multiSelections[slot] ?: return
        if (units.isEmpty() || units.getOrNull(1)?.id == product.id) return

        val priorTotal = currentTotal
        if (units.size == 1) units += product else units[1] = product
        selectedProducts[slot] = units.first()
        quantities[slot] = units.size
        syncMultiStage(slot)
        stageView.focusComponent(slot)
        currentTotal = calculateTotal()
        totalText.animatePrice(priorTotal, currentTotal)
        renderStage()
        renderCompatibility()
        renderStorageModelWarning()
    }

    private fun syncMultiStage(slot: String) {
        val variants = multiSelections[slot].orEmpty().map { variantFor(slot, it) }
        when (slot) {
            "ram" -> stageView.setRamVariants(variants)
            "ssd" -> stageView.setStorageVariants(variants)
        }
    }

    private fun variantFor(slot: String, product: Product): String {
        if (slot == "ram") {
            val identity = PcCompatibilityBrain.normalizeText(
                "${product.nombre} ${product.modelo.orEmpty()}"
            )
            return if (
                Regex("(?<![a-z0-9])(?:rgb|argb)(?![a-z0-9])").containsMatchIn(identity)
            ) "rgb" else "default"
        }
        if (slot == "ssd" && PcCompatibilityBrain.profile(product).isHdd) return "hdd"
        val name = PcCompatibilityBrain.normalizeText(
            "${product.modelo.orEmpty()} ${product.nombre} ${product.marca.orEmpty()}"
        )
        if (slot == "ssd") {
            val resolved = PcCompatibilityBrain.modelVariant("almacenamiento", product)?.first
            val isKnownSataModel = Regex(
                "(?<![a-z0-9])(?:bx\\s*500|a\\s*400)(?![a-z0-9])"
            ).containsMatchIn(name)
            return when {
                resolved == "sata" || resolved == "ssd_sata" ||
                    isKnownSataModel ||
                    Regex("(?<![a-z0-9])(?:sata|2\\.5)(?![a-z0-9])")
                        .containsMatchIn(name) -> "sata"
                resolved == "nvme" -> "nvme"
                else -> "default"
            }
        }
        if (slot == "case") {
            return when {
                Regex("(?<![a-z0-9])(?:v\\s*2|version\\s*2)(?![a-z0-9])")
                    .containsMatchIn(name) -> "gamer_vidrio_v2"
                Regex("(?<![a-z0-9])(?:vidrio|templado|tempered|glass|cristal|rgb|argb|gamer|antryx)(?![a-z0-9])")
                    .containsMatchIn(name) -> "gamer_vidrio"
                else -> "gamer_vidrio_v2"
            }
        }
        if (slot == "cooler") {
            val resolved = PcCompatibilityBrain.modelVariant("cooler", product)?.first
            val isLiquid360 = Regex(
                "(?<![0-9])360(?![0-9])|(?<![a-z0-9])(?:ls\\s*720|h\\s*150)(?![a-z0-9])"
            ).containsMatchIn(name)
            val isLiquid = resolved in setOf(
                "liquida", "liquid", "aio", "liquida_360", "aio_360"
            ) || isLiquid360 ||
                Regex("(?<![a-z0-9])(?:aio|liquid[ao]?|master\\s*liquid|core\\s*liquid|water(?:\\s*cool(?:er|ing)?)?|kraken|triton|castle|ls\\s*(?:520|720)|le\\s*520|lt\\s*520|ml\\s*240|ml\\s*360|h\\s*(?:100|150)|240\\s*mm|360\\s*mm)(?![a-z0-9])")
                    .containsMatchIn(name)
            val isTower = resolved == "torre" || resolved == "tower" ||
                Regex("(?<![a-z0-9])(?:torre|tower|heat\\s*pipes?|heatpipes?|hyper\\s*212|ak\\s*\\d{3}|assassin|dark\\s*rock|nh-[a-z]\\d{1,2}|peerless|phantom\\s*spirit|fera)")
                    .containsMatchIn(name)
            return when {
                isLiquid && isLiquid360 -> "liquida_360"
                isLiquid -> "liquida"
                isTower -> "torre"
                else -> "stock"
            }
        }
        if (slot == "gpu") {
            return when {
                Regex("(?<![a-z0-9])(?:dual|ventus\\s*2x|2x|mini)(?![a-z0-9])")
                    .containsMatchIn(name) -> "2fan"
                Regex("(?<![a-z0-9])(?:rx\\s*7600|gaming\\s*oc|3x|triple)(?![a-z0-9])")
                    .containsMatchIn(name) -> "3fan"
                else -> PcCompatibilityBrain.modelVariant("gpu", product)?.first ?: "default"
            }
        }

        val category = when (slot) {
            "placa" -> "placa"
            "psu" -> "psu"
            "cpu" -> "cpu"
            else -> slot
        }
        val resolved = PcCompatibilityBrain.modelVariant(category, product)?.first
        if (!resolved.isNullOrBlank()) {
            return resolved
        }
        return "default"
    }

    private fun log5600gClassification(catalog: List<Product>) {
        if ((applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) == 0) return
        catalog.filter {
            val identity = PcCompatibilityBrain.normalizeText(
                "${it.nombre} ${it.modelo.orEmpty()}"
            )
            identity.contains("ryzen 5 5600g")
        }.forEach { product ->
            Log.d(
                "PcCompatibilityBrain",
                "classification id=${product.id} category=${product.categoria.orEmpty()} " +
                    "name=${product.nombre} model=${product.modelo.orEmpty()} " +
                    "coolerIdentityMatch=${PcCompatibilityBrain.isCoolerIdentity(product)} " +
                    "slot=${PcCompatibilityBrain.slotForProduct(product)}"
            )
        }
    }

    private fun goToNextStage() {
        if (!consumeNavClick()) return
        if (currentStage < stages.lastIndex) {
            currentStage++
            showAllOptions = false
            renderStage()
            stageView.focusComponent(stages[currentStage].slot)
        }
    }

    private fun goToPreviousStage() {
        if (!consumeNavClick()) return
        if (currentStage > 0) {
            currentStage--
            showAllOptions = false
            renderStage()
            stageView.focusComponent(stages[currentStage].slot)
        }
    }

    private fun consumeNavClick(): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (now - lastNavClickElapsedMs < NAV_CLICK_DEBOUNCE_MS) return false
        lastNavClickElapsedMs = now
        return true
    }

    private fun onStagePartTapped(slot: String) {
        if (controlsHidden && !buildComplete) toggleControlsPanel()
        val index = stages.indexOfFirst { it.slot == slot }
        if (index >= 0) {
            currentStage = index
            renderStage()
            stageView.focusComponent(slot)
            stageView.highlight(slot)
        }
    }

    private fun bindProductSpinner(
        slot: String,
        candidates: List<Product>,
        matching: List<Product>
    ) {
        val selected = selectedProducts[slot]
        val options = (if (showAllOptions) candidates else matching).toMutableList()
        if (selected != null && options.none { it.id == selected.id }) options += selected
        val choices = listOf<Product?>(null) + options
        val compatibleIds = matching.mapTo(mutableSetOf()) { it.id }
        val generation = ++selectionSpinnerGeneration
        bindUnitSpinner(
            productSpinner,
            slot,
            generation,
            choices,
            selected?.id,
            "Seleccionar componente",
            displayLabel = { product ->
                val incompatible = !showAllOptions && product.id !in compatibleIds
                "${product.nombre} · ${formatPrice(product.precio)}" +
                    if (incompatible) " · No compatible" else ""
            }
        ) { product ->
            applyPrimarySelection(product)
        }
    }

    private fun renderSelectedProduct(slot: String) {
        val isMulti = slot == "ram" || slot == "ssd"
        val productsForSlot = if (isMulti) {
            multiSelections[slot].orEmpty()
        } else {
            listOfNotNull(selectedProducts[slot])
        }
        val first = productsForSlot.firstOrNull()
        productChooser.text = first?.let {
            "${it.nombre} · ${formatPrice(it.precio)}"
        } ?: if (slot == "case") "Seleccionar gabinete" else "Seleccionar componente"
        productSelector.contentDescription = if (slot == "ram" || slot == "ssd") {
            "Seleccionar primera unidad"
        } else {
            "Seleccionar ${stages[currentStage].title.substringAfter("·").trim()}"
        }
        if (isMulti && first != null) {
            val second = productsForSlot.getOrNull(1)
            selectionSummary.text = second?.let {
                "2. ${it.nombre} · ${formatPrice(it.precio)}"
            } ?: "Agregar segunda unidad (opcional)"
            selectionSummary.visibility = View.VISIBLE
        } else {
            selectionSummary.text = ""
            selectionSummary.visibility = View.GONE
        }
    }

    private fun bindMultiUnitSpinners(slot: String, matching: List<Product>) {
        val generation = ++selectionSpinnerGeneration
        val selectedUnits = multiSelections[slot].orEmpty()
        val first = selectedUnits.firstOrNull() ?: selectedProducts[slot]
        val firstOptions = matching.toMutableList().apply {
            if (first != null && none { it.id == first.id }) add(first)
        }
        val candidates = products.filter { PcCompatibilityBrain.slotForProduct(it) == slot }
        val secondOptions = (if (showAllOptions) {
            candidates
        } else {
            filterCompatible(slot, candidates, quantityOverride = 2)
        }).toMutableList().apply {
            selectedUnits.getOrNull(1)?.let { second ->
                if (none { it.id == second.id }) add(second)
            }
        }
        val second = selectedUnits.getOrNull(1)
        productSpinner.visibility = View.GONE
        unit1Spinner.visibility = View.VISIBLE
        unit2Spinner.visibility = if (first != null) View.VISIBLE else View.GONE
        bindUnitSpinner(
            unit1Spinner,
            slot,
            generation,
            listOf<Product?>(null) + firstOptions,
            first?.id,
            "Seleccionar unidad 1"
        ) { product ->
            applyPrimarySelection(product)
        }
        bindUnitSpinner(
            unit2Spinner,
            slot,
            generation,
            listOf<Product?>(null) + secondOptions,
            second?.id,
            "Segunda unidad opcional"
        ) { product ->
            if (product == null) removeSecondSelection()
            else applySecondSelection(product)
        }
    }

    private fun bindUnitSpinner(
        spinner: Spinner,
        slot: String,
        generation: Int,
        choices: List<Product?>,
        selectedId: String?,
        emptyLabel: String,
        displayLabel: ((Product) -> String)? = null,
        onSelected: (Product?) -> Unit
    ) {
        val labels = choices.map { product ->
            product?.let { displayLabel?.invoke(it) ?: "${it.nombre} · ${formatPrice(it.precio)}" }
                ?: emptyLabel
        }
        val selectedPosition = choices.indexOfFirst { it?.id == selectedId }.coerceAtLeast(0)
        spinner.onItemSelectedListener = null
        spinner.adapter = buildSpinnerAdapter(labels)
        spinner.setSelection(selectedPosition, false)
        var boundPosition = selectedPosition
        var bindingStep = true
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit

            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                if (bindingStep ||
                    generation != selectionSpinnerGeneration ||
                    stages.getOrNull(currentStage)?.slot != slot ||
                    position == boundPosition
                ) return
                boundPosition = position
                onSelected(choices.getOrNull(position))
            }
        }
        spinner.post {
            if (generation == selectionSpinnerGeneration) bindingStep = false
        }
    }

    private fun buildSpinnerAdapter(labels: List<String>): ArrayAdapter<String> =
        object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, labels) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View =
                (super.getView(position, convertView, parent) as TextView).apply {
                    setTextColor(getColor(R.color.hud_text_primary))
                    textSize = 13f
                    setPadding(12.dp.toInt(), 8.dp.toInt(), 12.dp.toInt(), 8.dp.toInt())
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                }

            override fun getDropDownView(
                position: Int,
                convertView: View?,
                parent: ViewGroup
            ): View = (super.getDropDownView(position, convertView, parent) as TextView).apply {
                setTextColor(getColor(R.color.hud_text_primary))
                setBackgroundColor(getColor(R.color.hud_dropdown_surface))
                textSize = 13f
                setPadding(12.dp.toInt(), 12.dp.toInt(), 12.dp.toInt(), 12.dp.toInt())
                maxLines = 2
            }
        }.apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }

    private fun removeSecondSelection() {
        val slot = stages[currentStage].slot
        if (slot != "ram" && slot != "ssd") return
        val units = multiSelections[slot] ?: return
        if (units.size <= 1) return
        units.removeAt(units.lastIndex)
        quantities[slot] = units.size
        selectedProducts[slot] = units.first()
        syncMultiStage(slot)
        val priorTotal = currentTotal
        currentTotal = calculateTotal()
        totalText.animatePrice(priorTotal, currentTotal)
        renderStage()
        renderCompatibility()
        renderStorageModelWarning()
    }

    private fun renderStorageModelWarning() {
        if (stages[currentStage].slot != "ssd") return
        val includesHdd = multiSelections["ssd"].orEmpty().any {
            PcCompatibilityBrain.profile(it).isHdd
        }
        hintText.text = if (includesHdd) {
            "Aviso: el HDD se conserva en la proforma, pero no tiene modelo 3D disponible."
        } else {
            stageHintText
        }
    }

    private fun calculateTotal(): Double = selectedProducts.keys.sumOf { slot ->
        if (slot == "ram" || slot == "ssd") {
            multiSelections[slot]?.sumOf { it.precio } ?: (selectedProducts[slot]?.precio ?: 0.0)
        } else {
            val product = selectedProducts[slot] ?: return@sumOf 0.0
            product.precio
        }
    }

    private fun ramSlotLimit(): Int = selectedProducts["placa"]
        ?.let(PcCompatibilityBrain::profile)
        ?.maxRamSlots
        ?.coerceIn(1, 4)
        ?: 4

    private fun reconcileQuantities() {
        val units = multiSelections["ram"] ?: return
        val limit = ramSlotLimit().coerceAtMost(2)
        while (units.size > limit) units.removeAt(units.lastIndex)
        if (units.isEmpty()) {
            multiSelections.remove("ram")
            selectedProducts.remove("ram")
            quantities.remove("ram")
            stageView.setRamVariants(emptyList())
            return
        }
        selectedProducts["ram"] = units.first()
        quantities["ram"] = units.size
        syncMultiStage("ram")
    }

    private fun renderCompatibility() {
        val issues = PcCompatibilityBrain.advice(selectedProducts, quantities, multiSelections)
        checkResults.removeAllViews()
        issues.forEach { issue ->
            val color = when (issue.severity) {
                PcCompatibilityBrain.Severity.REQUIRED -> Color.rgb(255, 152, 0)
                PcCompatibilityBrain.Severity.ADVISORY -> Color.rgb(255, 193, 7)
                PcCompatibilityBrain.Severity.OK -> getColor(R.color.admin_emerald)
            }
            val adviceText = TextView(this).apply {
                text = issue.message
                setTextColor(color)
                textSize = 13f
                setPadding(12.dp.toInt(), 10.dp.toInt(), 12.dp.toInt(), 10.dp.toInt())
                setBackgroundColor(getColor(R.color.glass_card_fill))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = 6.dp.toInt()
                }
            }
            checkResults.addView(adviceText)
        }
    }

    private fun showOrderSummary() {
        if (selectedProducts.isEmpty()) {
            hintText.text = "Selecciona al menos un componente del catálogo."
            return
        }
        stageView.setBuildCompleteMode(true)
        val dialog = com.google.android.material.bottomsheet.BottomSheetDialog(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24.dp.toInt(), 24.dp.toInt(), 24.dp.toInt(), 28.dp.toInt())
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(getColor(R.color.glass_card_elevated))
                cornerRadii = floatArrayOf(24.dp, 24.dp, 24.dp, 24.dp, 0f, 0f, 0f, 0f)
            }
        }
        content.addView(TextView(this).apply {
            text = "Resumen de tu PC"
            textSize = 21f
            setTextColor(getColor(R.color.text_primary))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        content.addView(ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                150.dp.toInt(),
                150.dp.toInt()
            ).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = 8.dp.toInt()
            }
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
            loadAnimatedWebp(R.raw.anim_yape_exito, this@BuildPcActivity)
        })
        selectedProducts.forEach { (slot, product) ->
            val units = if (slot == "ram" || slot == "ssd") multiSelections[slot].orEmpty() else listOf(product)
            units.forEach { unit ->
                content.addView(TextView(this).apply {
                    text = "1× ${unit.nombre}  ·  ${formatPrice(unit.precio)}"
                    textSize = 14f
                    setTextColor(getColor(R.color.text_secondary))
                    setPadding(0, 10.dp.toInt(), 0, 0)
                })
            }
        }
        val advice = PcCompatibilityBrain.advice(selectedProducts, quantities, multiSelections)
        content.addView(TextView(this).apply {
            text = advice.joinToString("\n") { "• ${it.message}" }
            textSize = 13f
            setTextColor(getColor(R.color.text_secondary))
            setPadding(0, 14.dp.toInt(), 0, 0)
        })
        content.addView(TextView(this).apply {
            text = "Total  ${formatPrice(currentTotal)}"
            textSize = 19f
            setTextColor(getColor(R.color.brand_blue))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, 18.dp.toInt(), 0, 0)
        })
        content.addView(MaterialButton(this).apply {
            text = "Confirmar pedido con Yape"
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                52.dp.toInt()
            ).apply { topMargin = 16.dp.toInt() }
            setBackgroundColor(getColor(R.color.admin_emerald))
            pressScale()
            setOnClickListener {
                dialog.dismiss()
                submitOrder()
            }
        })
        dialog.setContentView(ScrollView(this).apply {
            isFillViewport = true
            addView(content)
        })
        dialog.show()
    }

    private fun showYapeSuccess(order: ApiOrder) {
        val dialog = com.google.android.material.bottomsheet.BottomSheetDialog(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(24.dp.toInt(), 24.dp.toInt(), 24.dp.toInt(), 28.dp.toInt())
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(getColor(R.color.glass_card_elevated))
                cornerRadii = floatArrayOf(24.dp, 24.dp, 24.dp, 24.dp, 0f, 0f, 0f, 0f)
            }
        }
        content.addView(ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(150.dp.toInt(), 150.dp.toInt())
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
            loadAnimatedWebp(R.raw.anim_yape_exito, this@BuildPcActivity)
        })
        content.addView(TextView(this).apply {
            text = "¡Pago registrado!"
            textSize = 21f
            setTextColor(getColor(R.color.text_primary))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER
        })
        content.addView(TextView(this).apply {
            text = "Pedido ${order.code}\nTotal ${formatPrice(currentTotal)}"
            textSize = 14f
            setTextColor(getColor(R.color.text_secondary))
            gravity = Gravity.CENTER
            setPadding(0, 8.dp.toInt(), 0, 0)
        })
        content.addView(MaterialButton(this).apply {
            text = "Ver pedido"
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                52.dp.toInt()
            ).apply { topMargin = 16.dp.toInt() }
            setBackgroundColor(getColor(R.color.brand_blue))
            pressScale()
            setOnClickListener {
                dialog.dismiss()
                startActivity(
                    Intent(this@BuildPcActivity, OrderDetailActivity::class.java)
                        .putExtra(OrderDetailActivity.EXTRA_ORDER_ID, order.id)
                )
                finish()
            }
        })
        dialog.setContentView(content)
        dialog.show()
    }

    private fun submitOrder() {
        if (!session.isCustomer()) {
            startActivity(Intent(this, LoginActivity::class.java))
            return
        }
        val items = buildRequestItems() ?: return
        val body = JSONObject()
            .put("items", items)
            .put("metodo_pago", "yape")
            .put("notas", "")
        val button = findViewById<View>(R.id.btnCreateOrder)
        if (orderRequestInFlight) return
        orderRequestInFlight = true
        button.isEnabled = false
        val request = object : JsonObjectRequest(
            Request.Method.POST,
            ApiConfig.BASE_URL + MobileApiRoutes.ORDERS,
            body,
            { response ->
                orderRequestInFlight = false
                button.isEnabled = true
                val order = response.dataObject()?.let(ApiOrder::fromJson)
                if (response.optString("status") != "success" || order == null) {
                    hintText.text = response.apiMessage() ?: "No se pudo crear el pedido."
                } else {
                    button.haptic(Haptic.SUCCESS)
                    showYapeSuccess(order)
                }
            },
            { error ->
                orderRequestInFlight = false
                button.isEnabled = true
                when {
                    ApiErrorParser.isUnauthorized(error) -> expireSession()
                    error.isNotFound() -> hintText.text =
                        "La creación de pedidos aún no está disponible. Inténtalo más tarde."
                    else -> hintText.text = ApiErrorParser.message(error)
                }
            }
        ) {
            override fun getHeaders(): MutableMap<String, String> = session.authorizationHeaders()
        }
        queue.add(request)
    }

    private fun buildRequestItems(): JSONArray? {
        val items = JSONArray()
        selectedProducts.forEach { (slot, product) ->
            val units = if (slot == "ram" || slot == "ssd") multiSelections[slot].orEmpty() else listOf(product)
            units.forEach { unit ->
                val id = unit.id.toIntOrNull()
                if (id == null) {
                    hintText.text = "No se puede incluir “${unit.nombre}”: su ID no es válido."
                    return null
                }
                items.put(
                    JSONObject()
                        .put("id_producto", id)
                        .put("cantidad", 1)
                )
            }
        }
        return items
    }

    private fun parseProducts(response: JSONArray): List<Product> {
        val products = mutableListOf<Product>()
        for (index in 0 until response.length()) {
            val item = response.optJSONObject(index) ?: continue
            products += Product(
                id = item.optString("id", index.toString()),
                nombre = item.stringOrNull("nombre") ?: "Producto sin nombre",
                marca = item.stringOrNull("marca"),
                modelo = item.stringOrNull("modelo"),
                precio = item.numberOrNull("precio")?.toDouble() ?: 0.0,
                stock = item.numberOrNull("stock")?.toInt(),
                descripcion = item.stringOrNull("descripcion"),
                imagen = item.stringOrNull("imagen"),
                idCategoria = item.numberOrNull("id_categoria")?.toInt(),
                categoria = item.stringOrNull("categoria"),
                activo = item.numberOrNull("activo")?.toInt() ?: 1
            )
        }
        return products
    }

    private fun JSONObject.stringOrNull(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).takeIf { it.isNotBlank() && it != "null" }
    }

    private fun JSONObject.numberOrNull(key: String): Number? {
        if (!has(key) || isNull(key)) return null
        return when (val value = opt(key)) {
            is Number -> value
            is String -> value.toDoubleOrNull()
            else -> null
        }
    }

    private fun expireSession() {
        session.clearSession()
        startActivity(Intent(this, LoginActivity::class.java))
    }

    private data class BuildStep(
        val slot: String,
        val title: String
    )

    companion object {
        const val EXTRA_PRODUCTS = "catalog_products"
        private const val NAV_CLICK_DEBOUNCE_MS = 200L
    }
}

private object DiagnosticsLog {
    data class Entry(
        val timestamp: String,
        val message: String,
        var count: Int = 1
    ) {
        val isError: Boolean
            get() = message.startsWith("ERROR:", ignoreCase = true)

        val isPartMounted: Boolean
            get() = message.startsWith("INFO: partMounted", ignoreCase = true)
    }

    private const val MAX_LINES = 300
    private val lines = mutableListOf<Entry>()
    private var selectedCaseName: String? = null

    @Synchronized
    fun append(timestamp: String, message: String) {
        val previous = lines.lastOrNull()
        if (previous?.message == message) {
            previous.count += 1
            return
        }
        lines += Entry(timestamp, message)
        if (lines.size > MAX_LINES) lines.removeAt(0)
    }

    @Synchronized
    fun snapshot(): List<Entry> = lines.map { it.copy() }

    @Synchronized
    fun setCaseName(name: String?) {
        selectedCaseName = name?.takeIf(String::isNotBlank)
    }

    @Synchronized
    fun caseName(): String? = selectedCaseName
}
