package com.example.tacnalaptop_servicios_web

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.ImageView
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.util.LruCache
import android.util.Log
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
import com.example.tacnalaptop_servicios_web.ui.motion.animatePrice
import com.example.tacnalaptop_servicios_web.ui.motion.dp
import com.example.tacnalaptop_servicios_web.ui.motion.formatPrice
import com.example.tacnalaptop_servicios_web.ui.motion.haptic
import com.example.tacnalaptop_servicios_web.ui.motion.pressScale
import com.example.tacnalaptop_servicios_web.ui.showcase.PcStageView
import com.example.tacnalaptop_servicios_web.ui.showcase.installAmbientGlassBackdrop
import com.example.tacnalaptop_servicios_web.ui.showcase.loadAnimatedWebp
import com.google.android.material.button.MaterialButton
import org.json.JSONArray
import org.json.JSONObject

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
    private lateinit var spinner: Spinner
    private lateinit var secondSpinner: Spinner
    private lateinit var stepText: TextView
    private lateinit var hintText: TextView
    private lateinit var totalText: TextView
    private lateinit var session: SessionManager
    private lateinit var queue: RequestQueue
    private lateinit var imageLoader: ImageLoader
    private lateinit var stageView: PcStageView
    private lateinit var checkResults: LinearLayout
    private lateinit var selectedProductCard: View
    private lateinit var showAllOptionsButton: View
    private lateinit var quantityLayout: View
    private lateinit var retryStageButton: MaterialButton
    private var currentStage = 0
    private var currentTotal = 0.0
    private var bindingStep = false
    private var bindingSecondStep = false
    private var mainBindingGeneration = 0
    private var secondBindingGeneration = 0
    private var showAllOptions = false
    private var orderRequestInFlight = false
    private var products: List<Product> = emptyList()
    private var stageHintText = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = SessionManager(this)
        if (session.isLoggedIn() && !session.isCustomer()) {
            finish()
            return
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

        spinner = findViewById(R.id.spBuildPcProduct)
        secondSpinner = findViewById(R.id.spBuildPcSecondProduct)
        stepText = findViewById(R.id.tvBuildPcStep)
        hintText = findViewById(R.id.tvBuildPcHint)
        totalText = findViewById(R.id.tvBuildPcTotal)
        checkResults = findViewById(R.id.layoutBuildChecks)
        selectedProductCard = findViewById(R.id.cardSelectedBuildProduct)
        showAllOptionsButton = findViewById(R.id.btnShowAllBuildOptions)
        quantityLayout = findViewById(R.id.layoutBuildQuantity)
        quantityLayout.visibility = View.GONE
        stageView = findViewById(R.id.pcBuildStage)
        retryStageButton = findViewById(R.id.btnRetryBuildStage)
        stageView.useTransparentBackground()
        stageView.onSceneReady = {
            retryStageButton.visibility = View.GONE
        }
        stageView.onFatalError = {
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
        findViewById<View>(R.id.btnBuildPcNext).apply {
            pressScale()
            setOnClickListener { goToNextStage() }
        }
        findViewById<View>(R.id.btnBuildChecker).apply {
            pressScale()
            setOnClickListener { renderCompatibility() }
        }
        findViewById<View>(R.id.btnCreateOrder).apply {
            pressScale()
            setOnClickListener { showOrderSummary() }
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
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit

            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                if (!bindingStep) updateSelection(position)
            }
        }
        secondSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit

            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                if (!bindingSecondStep && position != 0) updateSecondSelection(position)
            }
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
        super.onPause()
    }

    override fun onDestroy() {
        if (::stageView.isInitialized) stageView.release()
        super.onDestroy()
    }

    private fun retryStage() {
        retryStageButton.visibility = View.GONE
        hintText.text = "Preparando el visor 3D..."
        stageView.configureAssembler()
        selectedProducts["case"]?.let { product ->
            stageView.setCase(variantFor("case", product))
        }
        selectedProducts.forEach { (slot, product) ->
            if (slot != "case" && slot != "ram" && slot != "ssd") {
                stageView.setPart(slot, variantFor(slot, product))
            }
        }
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

    private fun renderStage() {
        val step = stages[currentStage]
        stepText.text = step.title
        (findViewById<View>(R.id.btnBuildSection) as? MaterialButton)?.text = step.title
        val candidates = products.filter { PcCompatibilityBrain.slotForProduct(it) == step.slot }
        val compatible = filterCompatible(step.slot, candidates)
        val matching = if (showAllOptions) candidates else compatible
        val selected = selectedProducts[step.slot]
        val options = mutableListOf(ProductOption(null, "Omitir esta categoría"))
        options += matching.map { ProductOption(it, "${it.nombre} · ${formatPrice(it.precio)}") }
        if (selected != null && options.none { it.product?.id == selected.id }) {
            val compatibilityNote =
                if (!showAllOptions) " · No compatible con selección actual" else ""
            options += ProductOption(
                selected,
                "${selected.nombre} · ${formatPrice(selected.precio)}$compatibilityNote"
            )
        }
        stageHintText = when {
            products.isEmpty() -> "No se pudieron cargar productos del catálogo."
            candidates.isNotEmpty() && compatible.isEmpty() && !showAllOptions ->
                "No hay opciones compatibles con la selección actual."
            matching.isEmpty() ->
                "Aún no hay productos disponibles en esta categoría. Puedes omitirla y continuar."
            else -> "Elige un componente disponible del catálogo."
        }
        hintText.text = stageHintText
        bindingStep = true
        val bindingGeneration = ++mainBindingGeneration
        val adapter = ArrayAdapter(this, R.layout.spinner_item, options)
        adapter.setDropDownViewResource(R.layout.spinner_dropdown_item)
        spinner.adapter = adapter
        val optionIndex = options.indexOfFirst { it.product?.id == selected?.id }
        spinner.setSelection(optionIndex.coerceAtLeast(0), false)
        spinner.post {
            if (bindingGeneration == mainBindingGeneration) bindingStep = false
        }
        showAllOptionsButton.visibility =
            if (candidates.isNotEmpty() && compatible.isEmpty() && !showAllOptions) View.VISIBLE
            else View.GONE
        (showAllOptionsButton as? MaterialButton)?.text =
            "Ver todos los productos (${candidates.size})"
        renderSelectedProduct(step.slot)
        findViewById<View>(R.id.btnBuildPcPrevious).isEnabled = currentStage > 0
        findViewById<View>(R.id.btnBuildPcNext).isEnabled = currentStage < stages.lastIndex
        renderStorageModelWarning()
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

    private fun updateSelection(position: Int) {
        val option = spinner.selectedItem as? ProductOption ?: return
        val step = stages[currentStage]
        if (option.product?.id == selectedProducts[step.slot]?.id) return
        val priorTotal = currentTotal
        if (option.product == null) {
            selectedProducts.remove(step.slot)
            if (step.slot == "ram" || step.slot == "ssd") {
                multiSelections.remove(step.slot)
                syncMultiStage(step.slot)
            }
            quantities.remove(step.slot)
            if (step.slot == "case") stageView.setCase(null)
            else if (step.slot != "ram" && step.slot != "ssd") {
                stageView.setPart(step.slot, null)
            }
        } else {
            selectedProducts[step.slot] = option.product
            if (step.slot == "ram" || step.slot == "ssd") {
                val units = multiSelections.getOrPut(step.slot) { mutableListOf() }
                if (units.isEmpty()) units += option.product
                else units[0] = option.product
                if (units.size > 2) units.subList(2, units.size).clear()
                quantities[step.slot] = units.size
                syncMultiStage(step.slot)
            } else {
                quantities[step.slot] = 1
                if (step.slot == "case") stageView.setCase(variantFor("case", option.product))
                else stageView.setPart(step.slot, variantFor(step.slot, option.product))
            }
            stageView.highlight(step.slot)
            stageView.focus(step.slot)
        }
        reconcileQuantities()
        stageView.setGhostSlots(requiredGhostSlots.filterNot(selectedProducts::containsKey))
        currentTotal = calculateTotal()
        totalText.animatePrice(priorTotal, currentTotal)
        renderSelectedProduct(step.slot)
        renderCompatibility()
        renderStorageModelWarning()
    }

    private fun updateSecondSelection(position: Int) {
        if (position == 0) return
        val slot = stages[currentStage].slot
        if (slot != "ram" && slot != "ssd") return
        val option = secondSpinner.selectedItem as? ProductOption ?: return
        val product = option.product ?: return
        val units = multiSelections[slot] ?: return
        if (units.isEmpty() || units.getOrNull(1)?.id == product.id) return

        val priorTotal = currentTotal
        if (units.size == 1) units += product else units[1] = product
        selectedProducts[slot] = units.first()
        quantities[slot] = units.size
        syncMultiStage(slot)
        stageView.focus(slot)
        currentTotal = calculateTotal()
        totalText.animatePrice(priorTotal, currentTotal)
        renderSelectedProduct(slot)
        renderCompatibility()
        renderStorageModelWarning()
    }

    private fun bindSecondSpinner(slot: String) {
        val currentSecond = multiSelections[slot]?.getOrNull(1)
        val candidates = products.filter { PcCompatibilityBrain.slotForProduct(it) == slot }
        val compatible = filterCompatible(
            slot,
            candidates,
            quantityOverride = if (slot == "ssd") 2 else null
        )
        val matching = if (showAllOptions) candidates else compatible
        val options = mutableListOf(ProductOption(null, "Selecciona la segunda unidad"))
        options += matching.map { ProductOption(it, "${it.nombre} · ${formatPrice(it.precio)}") }
        if (currentSecond != null && options.none { it.product?.id == currentSecond.id }) {
            options += ProductOption(
                currentSecond,
                "${currentSecond.nombre} · ${formatPrice(currentSecond.precio)}"
            )
        }
        val selectedIndex = options.indexOfFirst { it.product?.id == currentSecond?.id }
        bindingSecondStep = true
        val bindingGeneration = ++secondBindingGeneration
        secondSpinner.visibility = View.VISIBLE
        val adapter = ArrayAdapter(this, R.layout.spinner_item, options)
        adapter.setDropDownViewResource(R.layout.spinner_dropdown_item)
        secondSpinner.adapter = adapter
        secondSpinner.setSelection(selectedIndex.coerceAtLeast(0), false)
        secondSpinner.post {
            if (bindingGeneration == secondBindingGeneration) bindingSecondStep = false
        }
    }

    private fun hideSecondSpinner() {
        bindingSecondStep = true
        val bindingGeneration = ++secondBindingGeneration
        secondSpinner.visibility = View.GONE
        secondSpinner.post {
            if (bindingGeneration == secondBindingGeneration) bindingSecondStep = false
        }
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
        if (slot == "case") {
            return when {
                Regex("(?<![a-z0-9])(?:v\\s*2|version\\s*2)(?![a-z0-9])")
                    .containsMatchIn(name) -> "gamer_vidrio_v2"
                Regex("(?<![a-z0-9])(?:vidrio|templado|tempered|glass|cristal|rgb|argb|gamer|antryx)(?![a-z0-9])")
                    .containsMatchIn(name) -> "gamer_vidrio"
                else -> "negro"
            }
        }
        if (slot == "cooler" &&
            Regex("(?<![a-z0-9])(?:aio|liquid[ao]?|master\\s*liquid|core\\s*liquid|water(?:\\s*cool(?:er|ing)?)?|kraken|triton|castle|ls\\s*520|le\\s*520|lt\\s*520|ml\\s*240|ml\\s*360|h\\s*(?:100|150)|240\\s*mm|360\\s*mm)(?![a-z0-9])")
                .containsMatchIn(name)
        ) {
            return "liquida"
        }
        if (slot == "gpu") {
            return when {
                Regex("(?<![a-z0-9])(?:dual|ventus\\s*2x|2x|mini)(?![a-z0-9])")
                    .containsMatchIn(name) -> "2fan"
                Regex("(?<![a-z0-9])(?:rx\\s*7600|gaming\\s*oc|3x|triple)(?![a-z0-9])")
                    .containsMatchIn(name) -> "3fan"
                else -> PcCompatibilityBrain.modelVariant("gpu", product)?.first ?: "3fan"
            }
        }

        val category = when (slot) {
        "ssd" -> "almacenamiento"
        "placa" -> "placa"
        "psu" -> "psu"
        "cpu" -> "cpu"
        else -> slot
        }
        val resolved = PcCompatibilityBrain.modelVariant(category, product)?.first
        if (!resolved.isNullOrBlank()) {
            return resolved
        }
        return when {
            slot == "cooler" && Regex("(?<![a-z0-9])(?:torre|tower|heat\\s*pipes?|heatpipes?|hyper\\s*212|ak\\s*\\d{3}|assassin|dark\\s*rock|nh-[a-z]\\d{1,2}|peerless|phantom\\s*spirit|fera)")
                .containsMatchIn(name) -> "torre"
            slot == "ssd" && Regex("^(?!.*(?:nvme|pcie|pci e)).*(?<![a-z0-9])(?:sata|2\\.5)(?![a-z0-9])")
                .containsMatchIn(name) -> "sata"
            slot == "ssd" -> "nvme"
            slot == "cooler" -> "stock"
            else -> "default"
        }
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
                    renderStage()
                    dialog.dismiss()
                }
            })
        }
        dialog.setContentView(content)
        dialog.show()
    }

    private fun goToNextStage() {
        if (currentStage < stages.lastIndex) {
            currentStage++
            showAllOptions = false
            renderStage()
        }
    }

    private fun goToPreviousStage() {
        if (currentStage > 0) {
            currentStage--
            showAllOptions = false
            renderStage()
        }
    }

    private fun onStagePartTapped(slot: String) {
        val index = stages.indexOfFirst { it.slot == slot }
        if (index >= 0) {
            currentStage = index
            renderStage()
            stageView.focus(slot)
            stageView.highlight(slot)
        }
    }

    private fun renderSelectedProduct(slot: String) {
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
            findViewById<View>(R.id.cardBuildUnit2).visibility = View.VISIBLE
            findViewById<TextView>(R.id.tvBuildUnit2Name).text =
                second?.nombre ?: "Segunda unidad opcional"
            findViewById<TextView>(R.id.tvBuildUnit2Price).text =
                second?.precio?.let(::formatPrice).orEmpty()
            findViewById<TextView>(R.id.tvBuildMultiCount).text =
                "${units.size} / 2 seleccionados"
            bindBuildProductImage(R.id.ivBuildUnit1, first)
            bindBuildProductImage(R.id.ivBuildUnit2, second)
            val removeSecond = findViewById<View>(R.id.btnBuildRemoveSecond)
            removeSecond.visibility = if (second != null) View.VISIBLE else View.GONE
            if (first != null) bindSecondSpinner(slot) else hideSecondSpinner()
        } else {
            findViewById<View>(R.id.btnBuildRemoveSecond).visibility = View.GONE
            hideSecondSpinner()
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
        renderSelectedProduct(slot)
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
        renderSelectedProduct(slot)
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
        stageView.startFinalShowcase()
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

    private data class ProductOption(val product: Product?, private val label: String) {
        override fun toString(): String = label
    }

    companion object {
        const val EXTRA_PRODUCTS = "catalog_products"
    }
}
