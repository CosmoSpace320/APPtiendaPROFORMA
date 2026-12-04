package com.example.tacnalaptop_servicios_web

import android.content.Intent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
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
import android.view.animation.PathInterpolator
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ImageView
import android.widget.Spinner
import android.widget.ScrollView
import android.widget.TextView
import android.util.LruCache
import android.util.Log
import androidx.appcompat.widget.SwitchCompat
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.IntentCompat
import com.android.volley.Request
import com.android.volley.RequestQueue
import com.android.volley.toolbox.JsonArrayRequest
import com.android.volley.toolbox.ImageLoader
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.Volley
import com.example.tacnalaptop_servicios_web.ui.applyBrandSystemBars
import com.example.tacnalaptop_servicios_web.ui.motion.Haptic
import com.example.tacnalaptop_servicios_web.ui.motion.Motion
import com.example.tacnalaptop_servicios_web.ui.motion.animationsEnabled
import com.example.tacnalaptop_servicios_web.ui.motion.animatePrice
import com.example.tacnalaptop_servicios_web.ui.motion.dp
import com.example.tacnalaptop_servicios_web.ui.motion.formatPrice
import com.example.tacnalaptop_servicios_web.ui.motion.haptic
import com.example.tacnalaptop_servicios_web.ui.motion.pressScale
import com.example.tacnalaptop_servicios_web.ui.showcase.PcStageView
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
    private lateinit var selectProductButton: MaterialButton
    private lateinit var selectSecondProductButton: MaterialButton
    private lateinit var caseSelector: Spinner
    private lateinit var unit1Spinner: Spinner
    private lateinit var unit2Spinner: Spinner
    private lateinit var stepText: TextView
    private lateinit var hintText: TextView
    private lateinit var totalText: TextView
    private lateinit var callout: View
    private lateinit var calloutName: TextView
    private lateinit var calloutSpec: TextView
    private lateinit var stepChips: LinearLayout
    private lateinit var stepSelector: View
    private lateinit var controlsScroll: ScrollView
    private lateinit var finalizeButton: MaterialButton
    private lateinit var editPiecesButton: MaterialButton
    private lateinit var session: SessionManager
    private lateinit var queue: RequestQueue
    private lateinit var imageLoader: ImageLoader
    private lateinit var stageView: PcStageView
    private lateinit var checkResults: LinearLayout
    private lateinit var selectedProductCard: View
    private lateinit var showAllOptionsButton: View
    private lateinit var quantityLayout: View
    private lateinit var retryStageButton: MaterialButton
    private lateinit var loadingBadge: View
    private lateinit var loadingProgress: View
    private var currentStage = 0
    private var currentTotal = 0.0
    private var lastNavClickElapsedMs = 0L
    private var activePickerDialog: BottomSheetDialog? = null
    private var stageLoading = false
    private var showAllOptions = false
    private var orderRequestInFlight = false
    private var products: List<Product> = emptyList()
    private var stageHintText = ""
    private var diagnosticPanel: View? = null
    private var diagnosticScroll: ScrollView? = null
    private var diagnosticText: TextView? = null
    private var diagnosticCollapsedText: TextView? = null
    private var showOnlyErrors = false
    private var showOnlyPartMounted = false
    private var buildComplete = false
    private var multiSpinnerGeneration = 0
    private var caseSpinnerGeneration = 0
    private var calloutContentKey: String? = null
    private var calloutAnimationGeneration = 0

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
        installAmbientGlassBackdrop()
        applyBrandSystemBars()
        queue = Volley.newRequestQueue(applicationContext)
        imageLoader = ImageLoader(queue, object : ImageLoader.ImageCache {
            private val cache = LruCache<String, Bitmap>(12)
            override fun getBitmap(url: String): Bitmap? = cache.get(url)
            override fun putBitmap(url: String, bitmap: Bitmap) {
                cache.put(url, bitmap)
            }
        })
        products = IntentCompat.getSerializableExtra(
            intent,
            EXTRA_PRODUCTS,
            ArrayList::class.java
        )
            ?.mapNotNull { it as? Product }
            .orEmpty()
            .filter { it.activo == 1 }
        log5600gClassification(products)

        selectProductButton = findViewById(R.id.btnSelectBuildProduct)
        selectSecondProductButton = findViewById(R.id.btnSelectBuildSecondProduct)
        caseSelector = findViewById(R.id.spBuildQuickCase)
        unit1Spinner = findViewById(R.id.spBuildUnit1)
        unit2Spinner = findViewById(R.id.spBuildUnit2)
        stepText = findViewById(R.id.tvBuildPcStep)
        hintText = findViewById(R.id.tvBuildPcHint)
        totalText = findViewById(R.id.tvBuildPcTotal)
        callout = findViewById(R.id.cardBuildCallout)
        calloutName = findViewById(R.id.tvBuildCalloutName)
        calloutSpec = findViewById(R.id.tvBuildCalloutSpec)
        stepChips = findViewById(R.id.buildStepChips)
        stepSelector = findViewById(R.id.buildStepSelector)
        controlsScroll = findViewById(R.id.buildControlsScroll)
        finalizeButton = findViewById(R.id.btnBuildPcFinalize)
        editPiecesButton = findViewById(R.id.btnBuildEditPieces)
        checkResults = findViewById(R.id.layoutBuildChecks)
        selectedProductCard = findViewById(R.id.cardSelectedBuildProduct)
        showAllOptionsButton = findViewById(R.id.btnShowAllBuildOptions)
        quantityLayout = findViewById(R.id.layoutBuildQuantity)
        quantityLayout.visibility = View.GONE
        stageView = findViewById(R.id.pcBuildStage)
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
            retryStageButton.visibility = View.GONE
            syncCoolerPreview()
            renderCoolerStatus()
        }
        stageView.onFatalError = {
            updateStageLoadingBadge(false)
            retryStageButton.visibility = View.VISIBLE
            hintText.text = "No se pudo cargar el visor 3D. Puedes reintentarlo."
        }
        stageView.configureAssembler()
        stageView.setGhostSlots(requiredGhostSlots)
        stageView.setReduceMotion()
        stageView.onPartTapped = ::onStagePartTapped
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
        selectProductButton.apply {
            pressScale()
            setOnClickListener { openProductPicker(isSecondUnit = false) }
        }
        selectSecondProductButton.apply {
            pressScale()
            setOnClickListener {
                val slot = stages[currentStage].slot
                if (multiSelections[slot].orEmpty().size >= 2) {
                    removeSecondSelection()
                } else {
                    openProductPicker(isSecondUnit = true)
                }
            }
        }
        findViewById<View>(R.id.btnBuildChecker).apply {
            pressScale()
            setOnClickListener { renderCompatibility() }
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
        findViewById<View>(R.id.btnBuildSection).apply {
            pressScale()
            setOnClickListener { showQuickSectionSheet() }
        }
        findViewById<View>(R.id.btnBuildRemoveSecond).apply {
            pressScale()
            setOnClickListener { removeSecondSelection() }
        }
        showAllOptionsButton.setOnClickListener {
            showAllOptions = true
            renderStage()
        }
        findViewById<View>(R.id.btnBuildQuantityMinus).apply {
            pressScale()
            setOnClickListener { changeQuantity(-1) }
        }
        findViewById<View>(R.id.btnBuildQuantityPlus).apply {
            pressScale()
            setOnClickListener { changeQuantity(1) }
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
        if (::callout.isInitialized) {
            calloutAnimationGeneration += 1
            callout.animate().cancel()
            callout.alpha = 1f
            callout.translationY = 0f
            if (!buildComplete && ::stepText.isInitialized) {
                renderCallout(stages[currentStage], selectedProducts[stages[currentStage].slot], false)
            }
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

    private fun setupDiagnosticPanel() {
        val frame = findViewById<FrameLayout>(R.id.buildStageFrame)
        val panel = MaterialCardView(this).apply {
            setCardBackgroundColor(getColor(R.color.glass_card_elevated))
            strokeColor = getColor(R.color.glass_border_subtle)
            strokeWidth = 1.dp.toInt()
            radius = 14.dp
            visibility = View.GONE
        }
        val collapsedText = TextView(this).apply {
            textSize = 11f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            gravity = Gravity.CENTER_VERTICAL
            setTextColor(getColor(R.color.text_primary))
            setPadding(12.dp.toInt(), 0, 12.dp.toInt(), 0)
        }
        val collapsedBar = MaterialCardView(this).apply {
            setCardBackgroundColor(getColor(R.color.glass_card_elevated))
            strokeColor = getColor(R.color.glass_border_subtle)
            strokeWidth = 1.dp.toInt()
            radius = 14.dp
            isClickable = true
            isFocusable = true
            contentDescription = "Expandir panel de diagnóstico 3D"
            addView(collapsedText)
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
            text = "Diagnóstico 3D"
            textSize = 13f
            setTextColor(getColor(R.color.text_primary))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(MaterialButton(this).apply {
            text = "Copiar todo"
            isAllCaps = false
            textSize = 11f
            minWidth = 0
            setPadding(4.dp.toInt(), 0, 4.dp.toInt(), 0)
            layoutParams = LinearLayout.LayoutParams(104.dp.toInt(), 48.dp.toInt())
            setOnClickListener { copyDiagnostics() }
        })
        header.addView(MaterialButton(this).apply {
            text = "Contraer"
            contentDescription = "Contraer panel de diagnóstico"
            isAllCaps = false
            textSize = 11f
            minWidth = 0
            setPadding(4.dp.toInt(), 0, 4.dp.toInt(), 0)
            layoutParams = LinearLayout.LayoutParams(72.dp.toInt(), 48.dp.toInt()).apply {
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

        val filters = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            orientation = LinearLayout.HORIZONTAL
        }
        filters.addView(SwitchCompat(this).apply {
            text = "Solo errores"
            textSize = 11f
            setTextColor(getColor(R.color.text_primary))
            isChecked = showOnlyErrors
            setOnCheckedChangeListener { _, checked ->
                showOnlyErrors = checked
                renderDiagnosticPanel()
            }
        }, LinearLayout.LayoutParams(0, 48.dp.toInt(), 1f))
        filters.addView(SwitchCompat(this).apply {
            text = "Solo partMounted"
            textSize = 11f
            setTextColor(getColor(R.color.text_primary))
            isChecked = showOnlyPartMounted
            setOnCheckedChangeListener { _, checked ->
                showOnlyPartMounted = checked
                renderDiagnosticPanel()
            }
        }, LinearLayout.LayoutParams(0, 48.dp.toInt(), 1f).apply {
            marginStart = 4.dp.toInt()
        })
        content.addView(filters, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            48.dp.toInt()
        ))

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val lines = TextView(this).apply {
            textSize = 10f
            typeface = android.graphics.Typeface.MONOSPACE
            setTextColor(getColor(R.color.text_primary))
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
            208.dp.toInt(),
            Gravity.BOTTOM or Gravity.START
        ).apply {
            setMargins(8.dp.toInt(), 8.dp.toInt(), 8.dp.toInt(), 8.dp.toInt())
        })
        frame.addView(collapsedBar, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            48.dp.toInt(),
            Gravity.BOTTOM or Gravity.START
        ).apply {
            setMargins(8.dp.toInt(), 8.dp.toInt(), 8.dp.toInt(), 8.dp.toInt())
        })
        retryStageButton.bringToFront()
        diagnosticPanel = panel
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
        val visibleLines = allLines.filter { line ->
            (!showOnlyErrors || line.isError) &&
                (!showOnlyPartMounted || line.isPartMounted)
        }
        val rendered = SpannableStringBuilder()
        visibleLines.forEachIndexed { index, line ->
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
        } ?: "Diagnóstico 3D · Sin eventos"
        diagnosticCollapsedText?.text = if (summary?.isError == true) {
            SpannableStringBuilder(summaryText).apply {
                setSpan(
                    ForegroundColorSpan(getColor(R.color.danger_rose)),
                    0,
                    length,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
        } else {
            summaryText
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
                log5600gClassification(products)
                renderStage()
                if (products.isEmpty()) {
                    hintText.text = "El catálogo no tiene productos activos para armar una PC."
                }
            },
            { error ->
                hintText.text = ApiErrorParser.message(error)
            }
        )
        queue.add(request)
    }

    private fun renderStage(animateCallout: Boolean = false) {
        val step = stages[currentStage]
        stepText.text = step.title
        (findViewById<View>(R.id.btnBuildSection) as? MaterialButton)?.text = step.title
        renderStepSelector()
        renderQuickCaseSelector()
        val candidates = products.filter { PcCompatibilityBrain.slotForProduct(it) == step.slot }
        val compatible = filterCompatible(step.slot, candidates)
        val matching = if (showAllOptions) candidates else compatible
        val selected = selectedProducts[step.slot]
        renderCallout(step, selected, animate = animateCallout)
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
        selectProductButton.text = selected?.let { product ->
            val isUnavailable = matching.none { it.id == product.id }
            val note = if (isUnavailable && !showAllOptions) " · No compatible" else ""
            "${product.nombre} · ${formatPrice(product.precio)}$note  ▾"
        } ?: "Elegir componente (Omitido)  ▾"
        val isMulti = step.slot == "ram" || step.slot == "ssd"
        selectProductButton.visibility = if (isMulti) View.GONE else View.VISIBLE
        val multiUnits = multiSelections[step.slot].orEmpty()
        selectSecondProductButton.visibility = View.GONE
        selectSecondProductButton.text =
            if (multiUnits.size > 1) "✕ Quitar 2da unidad"
            else "+ Agregar 2da unidad (opcional)  ▾"
        val previousButton = findViewById<MaterialButton>(R.id.btnBuildPcPrevious)
        val nextButton = findViewById<MaterialButton>(R.id.btnBuildPcNext)
        previousButton.isEnabled = currentStage > 0
        previousButton.alpha = if (currentStage > 0) 1f else 0.45f
        nextButton.isEnabled = true
        nextButton.alpha = 1f
        nextButton.text = if (currentStage < stages.lastIndex) "Siguiente ›" else "Ver resumen ✓"
        showAllOptionsButton.visibility =
            if (candidates.isNotEmpty() && compatible.isEmpty() && !showAllOptions) View.VISIBLE
            else View.GONE
        (showAllOptionsButton as? MaterialButton)?.text =
            "Ver todos los productos (${candidates.size})"
        renderSelectedProduct(step.slot, matching)
        renderStorageModelWarning()
    }

    private fun renderStepSelector() {
        stepChips.removeAllViews()
        stages.forEachIndexed { index, step ->
            val isCurrent = currentStage == index
            val isSelected = if (step.slot == "ram" || step.slot == "ssd") {
                multiSelections[step.slot].orEmpty().isNotEmpty()
            } else {
                selectedProducts.containsKey(step.slot)
            }
            val label = step.title.substringAfter("·").trim()
            val chip = MaterialButton(this).apply {
                text = if (isSelected) "$label  ✓" else label
                isAllCaps = false
                textSize = 12f
                minWidth = 0
                minHeight = 48.dp.toInt()
                insetTop = 0
                insetBottom = 0
                contentDescription = "${step.title}${if (isSelected) ", seleccionado" else ""}"
                setBackgroundColor(
                    when {
                        isCurrent -> getColor(R.color.brand_blue)
                        isSelected -> getColor(R.color.admin_emerald)
                        else -> getColor(R.color.glass_card_elevated)
                    }
                )
                setTextColor(
                    if (isCurrent || isSelected) Color.WHITE
                    else getColor(R.color.text_primary)
                )
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    48.dp.toInt()
                ).apply {
                    marginEnd = 6.dp.toInt()
                }
                pressScale()
                setOnClickListener {
                    currentStage = index
                    showAllOptions = false
                    renderStage(animateCallout = true)
                    stageView.focusComponent(step.slot)
                    stageView.highlight(step.slot)
                }
            }
            stepChips.addView(chip)
        }
    }

    private fun renderQuickCaseSelector() {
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
        caseSelector.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            labels
        ).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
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
        renderCallout(stages[caseIndex], product, animate = true)
    }

    private fun renderCallout(step: BuildStep, product: Product?, animate: Boolean) {
        val cooler = if (step.slot == "cooler") selectedProducts["cooler"] else null
        val effectiveProduct = product ?: cooler
        val name = effectiveProduct?.nombre ?: when {
            step.slot == "cooler" && selectedProducts["cpu"]?.let(
                PcCompatibilityBrain::isOemProcessor
            ) == true -> "Procesador OEM"
            step.slot == "cooler" && selectedProducts["cpu"] != null ->
                "Cooler de stock incluido"
            else -> step.title
        }
        val spec = when {
            effectiveProduct != null -> listOfNotNull(
                effectiveProduct.marca,
                effectiveProduct.modelo
            ).filter(String::isNotBlank).joinToString(" · ")
                .ifBlank { effectiveProduct.descripcion?.take(78).orEmpty() }
                .ifBlank { formatPrice(effectiveProduct.precio) }
            step.slot == "cooler" && selectedProducts["cpu"]?.let(
                PcCompatibilityBrain::isOemProcessor
            ) == true -> "Versión OEM · requiere agregar un cooler compatible"
            step.slot == "cooler" && selectedProducts["cpu"] != null ->
                "Refrigeración de fábrica sin costo adicional"
            else -> "Elige una pieza o continúa sin este componente"
        }
        val contentKey = "$name\u0000$spec"
        callout.visibility = View.VISIBLE
        if (contentKey == calloutContentKey &&
            name == calloutName.text.toString() &&
            spec == calloutSpec.text.toString()
        ) return
        calloutContentKey = contentKey
        val canAnimate = animate && animationsEnabled()
        val generation = ++calloutAnimationGeneration
        callout.animate().cancel()
        if (!canAnimate) {
            calloutName.text = name
            calloutSpec.text = spec
            callout.alpha = 1f
            callout.translationY = 0f
            return
        }
        callout.animate()
            .alpha(0.72f)
            .translationY(5.dp)
            .setDuration(70L)
            .setInterpolator(PathInterpolator(0.22f, 1f, 0.36f, 1f))
            .withEndAction {
                if (generation != calloutAnimationGeneration) return@withEndAction
                calloutName.text = name
                calloutSpec.text = spec
                callout.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(150L)
                    .setInterpolator(PathInterpolator(0.22f, 1f, 0.36f, 1f))
                    .start()
            }
            .start()
    }

    private fun finalizeBuild() {
        if (selectedProducts.isEmpty()) {
            hintText.text = "Selecciona al menos un componente del catálogo."
            return
        }
        buildComplete = true
        stageView.setBuildCompleteMode(true)
        caseSelector.visibility = View.GONE
        stepSelector.visibility = View.GONE
        controlsScroll.visibility = View.GONE
        callout.visibility = View.GONE
        finalizeButton.visibility = View.GONE
        editPiecesButton.visibility = View.VISIBLE
        findViewById<View>(R.id.btnCreateOrder).visibility = View.VISIBLE
        calloutAnimationGeneration += 1
        callout.animate().cancel()
        callout.alpha = 1f
        callout.translationY = 0f
    }

    private fun editBuild() {
        buildComplete = false
        stageView.setBuildCompleteMode(false)
        stageView.focusComponent(stages[currentStage].slot)
        caseSelector.visibility = View.VISIBLE
        stepSelector.visibility = View.VISIBLE
        controlsScroll.visibility = View.VISIBLE
        callout.visibility = View.VISIBLE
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

    private fun openProductPicker(isSecondUnit: Boolean) {
        if (activePickerDialog?.isShowing == true) return
        val step = stages[currentStage]
        val candidates = products.filter { PcCompatibilityBrain.slotForProduct(it) == step.slot }
        val compatible = filterCompatible(
            step.slot,
            candidates,
            quantityOverride = if (isSecondUnit && step.slot == "ssd") 2 else null
        )
        val current = if (isSecondUnit) {
            multiSelections[step.slot]?.getOrNull(1)
        } else {
            selectedProducts[step.slot]
        }
        val options = (if (showAllOptions) candidates else compatible).toMutableList()
        if (current != null && options.none { it.id == current.id }) options += current

        val dialog = BottomSheetDialog(this)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20.dp.toInt(), 20.dp.toInt(), 20.dp.toInt(), 24.dp.toInt())
        }
        container.addView(TextView(this).apply {
            text = if (isSecondUnit) "Segunda unidad · ${step.title}" else step.title
            textSize = 18f
            setTextColor(getColor(R.color.text_primary))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, 0, 0, 12.dp.toInt())
        })
        container.addView(MaterialButton(this).apply {
            text = if (isSecondUnit) "Quitar segunda unidad" else "Omitir esta categoría"
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                50.dp.toInt()
            ).apply { bottomMargin = 8.dp.toInt() }
            setBackgroundColor(getColor(R.color.glass_card_elevated))
            setTextColor(getColor(R.color.text_secondary))
            pressScale()
            setOnClickListener {
                dialog.dismiss()
                if (isSecondUnit) removeSecondSelection() else applyPrimarySelection(null)
            }
        })
        options.forEach { product ->
            val isSelected = product.id == current?.id
            val isIncompatibleSelection = !showAllOptions &&
                compatible.none { it.id == product.id }
            container.addView(MaterialButton(this).apply {
                text = "${product.nombre}  ·  ${formatPrice(product.precio)}" +
                    if (isSelected) "  ✓" else if (isIncompatibleSelection) {
                        "  · No compatible con selección actual"
                    } else {
                        ""
                    }
                isAllCaps = false
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    54.dp.toInt()
                ).apply { topMargin = 6.dp.toInt() }
                setBackgroundColor(
                    if (isSelected) getColor(R.color.brand_blue)
                    else getColor(R.color.glass_card_fill)
                )
                setTextColor(
                    if (isSelected) Color.WHITE else getColor(R.color.text_primary)
                )
                pressScale()
                setOnClickListener {
                    dialog.dismiss()
                    if (isSecondUnit) applySecondSelection(product)
                    else applyPrimarySelection(product)
                }
            })
        }
        dialog.setContentView(ScrollView(this).apply {
            isFillViewport = true
            addView(container)
        })
        activePickerDialog = dialog
        dialog.setOnDismissListener {
            if (activePickerDialog === dialog) activePickerDialog = null
        }
        dialog.show()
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
        renderStage(animateCallout = true)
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
        renderStage(animateCallout = true)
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
                else -> "negro"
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

    private fun showQuickSectionSheet() {
        val dialog = com.google.android.material.bottomsheet.BottomSheetDialog(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20.dp.toInt(), 20.dp.toInt(), 20.dp.toInt(), 24.dp.toInt())
        }
        stages.forEachIndexed { index, step ->
            val selected = when (step.slot) {
                "ram", "ssd" -> multiSelections[step.slot]?.isNotEmpty() == true
                else -> selectedProducts.containsKey(step.slot)
            }
            content.addView(MaterialButton(this).apply {
                text = "${step.title}${if (selected) "  ✓" else ""}"
                isAllCaps = false
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    52.dp.toInt()
                ).apply { topMargin = 6.dp.toInt() }
                setBackgroundColor(
                    if (selected) getColor(R.color.admin_emerald)
                    else getColor(R.color.glass_card_elevated)
                )
                setTextColor(
                    if (selected) getColor(R.color.glass_card_elevated)
                    else getColor(R.color.text_primary)
                )
                pressScale()
                setOnClickListener {
                    currentStage = index
                    showAllOptions = false
                    renderStage(animateCallout = true)
                    dialog.dismiss()
                }
            })
        }
        dialog.setContentView(content)
        dialog.show()
    }

    private fun goToNextStage() {
        if (activePickerDialog?.isShowing == true || !consumeNavClick()) return
        if (currentStage < stages.lastIndex) {
            currentStage++
            showAllOptions = false
            renderStage(animateCallout = true)
        }
    }

    private fun goToPreviousStage() {
        if (activePickerDialog?.isShowing == true || !consumeNavClick()) return
        if (currentStage > 0) {
            currentStage--
            showAllOptions = false
            renderStage(animateCallout = true)
        }
    }

    private fun consumeNavClick(): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (now - lastNavClickElapsedMs < NAV_CLICK_DEBOUNCE_MS) return false
        lastNavClickElapsedMs = now
        return true
    }

    private fun onStagePartTapped(slot: String) {
        val index = stages.indexOfFirst { it.slot == slot }
        if (index >= 0) {
            currentStage = index
            renderStage(animateCallout = true)
            stageView.focusComponent(slot)
            stageView.highlight(slot)
        }
    }

    private fun renderSelectedProduct(slot: String, matching: List<Product>) {
        val product = selectedProducts[slot]
        val isMulti = slot == "ram" || slot == "ssd"
        val units = multiSelections[slot].orEmpty()
        selectedProductCard.visibility =
            if (product != null && !isMulti) View.VISIBLE else View.GONE
        val multiCards = findViewById<View>(R.id.layoutBuildMultiCards)
        multiCards.visibility = if (isMulti) View.VISIBLE else View.GONE
        quantityLayout.visibility = View.GONE
        if (isMulti) {
            val first = units.firstOrNull()
            val second = units.getOrNull(1)
            findViewById<View>(R.id.cardBuildUnit1).visibility = View.VISIBLE
            findViewById<TextView>(R.id.tvBuildUnit1Name).text =
                first?.nombre ?: "Selecciona la primera unidad"
            findViewById<TextView>(R.id.tvBuildUnit1Price).text =
                first?.precio?.let(::formatPrice).orEmpty()
            findViewById<View>(R.id.cardBuildUnit2).visibility =
                if (first != null) View.VISIBLE else View.GONE
            findViewById<TextView>(R.id.tvBuildUnit2Name).text =
                second?.nombre ?: "Segunda unidad opcional"
            findViewById<TextView>(R.id.tvBuildUnit2Price).text =
                second?.precio?.let(::formatPrice).orEmpty()
            findViewById<TextView>(R.id.tvBuildMultiCount).text =
                "${units.size} / 2 seleccionados"
            bindBuildProductImage(R.id.ivBuildUnit1, first)
            bindBuildProductImage(R.id.ivBuildUnit2, second)
            findViewById<View>(R.id.btnBuildRemoveSecond).visibility = View.GONE
            bindMultiUnitSpinners(slot, matching)
        } else {
            findViewById<View>(R.id.btnBuildRemoveSecond).visibility = View.GONE
            unit1Spinner.visibility = View.GONE
            unit2Spinner.visibility = View.GONE
            multiSpinnerGeneration += 1
        }
        if (product == null) return
        findViewById<TextView>(R.id.tvSelectedBuildProductName).text = product.nombre
        findViewById<TextView>(R.id.tvSelectedBuildProductBrand).text =
            listOfNotNull(product.marca, product.modelo).filter(String::isNotBlank).joinToString(" · ")
        val quantity = quantities[slot] ?: 1
        val unitTotal = if (isMulti) units.sumOf { it.precio } else product.precio
        findViewById<TextView>(R.id.tvSelectedBuildProductPrice).text =
            if (isMulti) "${quantity} seleccionados · ${formatPrice(unitTotal)}"
            else formatPrice(product.precio)
        findViewById<TextView>(R.id.tvBuildQuantity).text = quantity.toString()
        findViewById<TextView>(R.id.tvBuildQuantityLabel).text =
            if (slot == "ram") {
                "Módulos RAM (1–${ramSlotLimit()})"
            } else {
                "Almacenamiento (1–2)"
            }
        val image = findViewById<com.android.volley.toolbox.NetworkImageView>(
            R.id.ivSelectedBuildProduct
        )
        image.setBackgroundResource(R.drawable.bg_image_placeholder_light)
        image.setDefaultImageResId(0)
        image.setErrorImageResId(0)
        if (product.imagen.isNullOrBlank()) {
            image.setImageUrl(null, imageLoader)
        } else {
            image.setImageUrl(product.imagen, imageLoader)
        }
    }

    private fun bindMultiUnitSpinners(slot: String, matching: List<Product>) {
        val generation = ++multiSpinnerGeneration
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
        onSelected: (Product?) -> Unit
    ) {
        val labels = choices.map { product ->
            product?.let { "${it.nombre} · ${formatPrice(it.precio)}" } ?: emptyLabel
        }
        val selectedPosition = choices.indexOfFirst { it?.id == selectedId }.coerceAtLeast(0)
        spinner.onItemSelectedListener = null
        spinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            labels
        ).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        spinner.setSelection(selectedPosition, false)
        var boundPosition = selectedPosition
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit

            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                if (generation != multiSpinnerGeneration ||
                    stages.getOrNull(currentStage)?.slot != slot ||
                    position == boundPosition
                ) return
                boundPosition = position
                onSelected(choices.getOrNull(position))
            }
        }
    }

    private fun bindBuildProductImage(viewId: Int, product: Product?) {
        val image = findViewById<com.android.volley.toolbox.NetworkImageView>(viewId)
        image.setBackgroundResource(R.drawable.bg_image_placeholder_light)
        image.setDefaultImageResId(0)
        image.setErrorImageResId(0)
        image.setImageUrl(product?.imagen?.takeIf(String::isNotBlank), imageLoader)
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
        renderStage(animateCallout = true)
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

    private fun changeQuantity(delta: Int) {
        val slot = stages[currentStage].slot
        if (slot == "ram" || slot == "ssd") return
        if (selectedProducts[slot] == null) return
        val currentQuantity = quantities[slot] ?: 1
        if (currentQuantity <= 1 || delta == 0) return
        val previousTotal = currentTotal
        quantities[slot] = 1
        currentTotal = calculateTotal()
        totalText.animatePrice(previousTotal, currentTotal)
        val candidates = products.filter { PcCompatibilityBrain.slotForProduct(it) == slot }
        val matching = if (showAllOptions) candidates else filterCompatible(slot, candidates)
        renderSelectedProduct(slot, matching)
        renderCompatibility()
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
        val count = issues.count { it.severity != PcCompatibilityBrain.Severity.OK }
        (findViewById<View>(R.id.btnBuildChecker) as? MaterialButton)?.text =
            "Consejos y estado · $count"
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
