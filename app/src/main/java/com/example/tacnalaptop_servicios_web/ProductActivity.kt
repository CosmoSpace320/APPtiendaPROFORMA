package com.example.tacnalaptop_servicios_web

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.util.LruCache
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.doOnLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.addTextChangedListener
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.android.volley.Request
import com.android.volley.RequestQueue
import com.android.volley.DefaultRetryPolicy
import com.android.volley.toolbox.ImageLoader
import com.android.volley.toolbox.JsonArrayRequest
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.StringRequest
import com.android.volley.toolbox.Volley
import com.example.tacnalaptop_servicios_web.ui.motion.LiquidWaveView
import com.example.tacnalaptop_servicios_web.ui.components.LiquidLoadingOverlay
import com.example.tacnalaptop_servicios_web.ui.components.LiquidNavigator
import com.example.tacnalaptop_servicios_web.ui.motion.attachBottomWaveOverscroll
import com.example.tacnalaptop_servicios_web.ui.motion.animateFirstItems
import com.example.tacnalaptop_servicios_web.ui.motion.dp
import com.example.tacnalaptop_servicios_web.ui.motion.pressScale
import com.example.tacnalaptop_servicios_web.ui.menu.PerspectiveMenuController
import com.example.tacnalaptop_servicios_web.ui.menu.PerspectiveGestureFrameLayout
import com.example.tacnalaptop_servicios_web.ui.network.NetworkMonitor
import com.example.tacnalaptop_servicios_web.ui.showcase.installAmbientGlassBackdrop
import com.example.tacnalaptop_servicios_web.ui.showcase.loadAnimatedWebp
import com.google.android.material.card.MaterialCardView
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import org.json.JSONArray
import org.json.JSONObject
import java.text.Collator
import java.util.Locale

class ProductActivity : AppCompatActivity() {
    private lateinit var requestQueue: RequestQueue
    private lateinit var imageLoader: ImageLoader
    private lateinit var productAdapter: ProductAdapter
    private lateinit var sessionManager: SessionManager
    private lateinit var status: TextView
    private lateinit var progress: ProgressBar
    private lateinit var emptyMessage: TextView
    private lateinit var emptyStateContainer: View
    private lateinit var retryButton: View
    private lateinit var drawerButton: ImageButton
    private lateinit var profileButton: View
    private lateinit var profileAvatar: ImageView
    private lateinit var profileAvatarFallback: TextView
    private lateinit var profileName: TextView
    private lateinit var createButton: View
    private lateinit var categoryPickerButton: View
    private lateinit var categoryPickerLabel: TextView
    private lateinit var viewAllButton: View
    private lateinit var drawerOptions: LinearLayout
    private lateinit var menuController: PerspectiveMenuController
    private lateinit var catalogWave: LiquidWaveView
    private lateinit var productsRecyclerView: RecyclerView
    private lateinit var previousCatalogPage: MaterialButton
    private lateinit var nextCatalogPage: MaterialButton
    private lateinit var catalogPageLabel: TextView
    private lateinit var catalogPagination: View
    private lateinit var catalogHero: ImageView
    private var liquidOverlay: LiquidLoadingOverlay? = null
    private var networkMonitor: NetworkMonitor? = null
    private val categories = mutableListOf<Category>()
    private var selectedCategory: Category? = null
    private var firstLoadDone = false
    private var initialProductsRequestStarted = false
    private var lastNotificationCount: Int? = null
    private var unreadNotificationCount = 0
    private var sessionSyncDone = false
    private var lastPendingVoucherCheckToken: String? = null
    private var autoVoucherReviewOpened = false
    private var refreshCountsOnResume = false
    private var lastObservedToken: String? = null
    private var lastObservedRole: String? = null
    private var lastNetworkAvailable: Boolean? = null
    private var productsRequestFailed = false
    private var categoriesRequestFailed = false
    private var hasProductsResponse = false
    private var catalogErrorMessage: String? = null
    private var products: List<Product> = emptyList()
    private var catalogPage = 0
    private var filteredProductCount = 0
    private val productFormLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        refreshSessionUi()
        if (result.resultCode == RESULT_OK) loadProducts()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_product)
        liquidOverlay = LiquidLoadingOverlay.attachToEnteringActivity(
            this,
            getString(R.string.liquid_loading_catalog),
            minDurationMs = 1_400L,
            autoDismiss = false
        )
        installAmbientGlassBackdrop()
        val catalogToolbar = findViewById<View>(R.id.catalogToolbar)
        ViewCompat.setOnApplyWindowInsetsListener(catalogToolbar) { view, insets ->
            val statusBarInset = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            val toolbarHeight = 68.dp.toInt()
            val layoutParams = view.layoutParams
            layoutParams.height = toolbarHeight + statusBarInset
            view.layoutParams = layoutParams
            view.setPadding(view.paddingLeft, statusBarInset, view.paddingRight, 0)
            insets
        }
        catalogHero = findViewById(R.id.ivStoreHero)
        catalogHero.loadAnimatedWebp(R.raw.anim_hero_tienda, this)
        findViewById<android.widget.ImageView>(R.id.ivCatalogEmpty)
            .loadAnimatedWebp(R.raw.anim_carrito_vacio, this)
        catalogWave = findViewById<LiquidWaveView>(R.id.catalogLiquidWave)
        catalogWave.showBottomStrip()

        sessionManager = SessionManager(this)
        lastObservedToken = sessionManager.getToken()
        lastObservedRole = sessionManager.getRole()
        requestQueue = Volley.newRequestQueue(applicationContext)
        imageLoader = ImageLoader(requestQueue, object : ImageLoader.ImageCache {
            private val cache = LruCache<String, Bitmap>(20)

            override fun getBitmap(url: String): Bitmap? = cache.get(url)

            override fun putBitmap(url: String, bitmap: Bitmap) {
                cache.put(url, bitmap)
            }
        })
        productAdapter = ProductAdapter(
            imageLoader = imageLoader,
            onProductClick = ::openDetails,
            onEditClick = ::openEditForm,
            onDeleteClick = ::confirmDelete
        )
        status = findViewById(R.id.tvEstado)
        progress = findViewById(R.id.progreso)
        emptyMessage = findViewById(R.id.tvSinProductos)
        emptyStateContainer = findViewById(R.id.catalogEmptyState)
        retryButton = findViewById(R.id.btnRetryCatalog)
        drawerButton = findViewById(R.id.btnOpenDrawer)
        profileButton = findViewById(R.id.profilePill)
        profileAvatar = findViewById(R.id.ivProfileAvatar)
        profileAvatarFallback = findViewById(R.id.tvProfileAvatarFallback)
        profileName = findViewById(R.id.tvProfileName)
        createButton = findViewById(R.id.btnCrearProducto)
        categoryPickerButton = findViewById(R.id.btnPickCategories)
        categoryPickerLabel = findViewById(R.id.tvCategorySelection)
        viewAllButton = findViewById(R.id.btnViewAllProducts)
        drawerOptions = findViewById(R.id.drawerOptions)
        val contentSurface = findViewById<MaterialCardView>(R.id.contentSurface)
        contentSurface.setCardBackgroundColor(Color.TRANSPARENT)
        findViewById<View>(R.id.catalogAppBar).setBackgroundColor(Color.TRANSPARENT)
        findViewById<View>(R.id.catalogCollapsibleHeader).setBackgroundColor(Color.TRANSPARENT)
        val menuScrim = findViewById<View>(R.id.menuScrim)
        val menuPanel = findViewById<View>(R.id.menuPanel)
        val estimatedOpenShift = resources.displayMetrics.widthPixels * 0.68f
        menuController = PerspectiveMenuController(
            contentSurface,
            menuPanel,
            menuScrim,
            estimatedOpenShift
        )
        val gestureRoot = findViewById<PerspectiveGestureFrameLayout>(R.id.catalogRoot)
        gestureRoot.isMenuOpen = { menuController.isOpen }
        gestureRoot.onMenuDragStart = { menuController.onDragStart() }
        gestureRoot.onMenuDrag = { menuController.onDrag(it) }
        gestureRoot.onMenuRelease = { menuController.onRelease(it) }
        contentSurface.doOnLayout {
            menuController.updateOpenShiftPx(it.width * 0.68f)
        }
        findViewById<View>(R.id.btnCloseMenu).setOnClickListener { menuController.close() }
        findViewById<View>(R.id.btnCloseMenu).pressScale()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (menuController.isOpen) {
                    menuController.close()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                    isEnabled = true
                }
            }
        })

        drawerButton.pressScale()
        profileButton.pressScale()
        createButton.pressScale()
        categoryPickerButton.pressScale()
        viewAllButton.pressScale()
        findViewById<View>(R.id.btnActualizar).pressScale()
        retryButton.pressScale()
        productsRecyclerView = findViewById<RecyclerView>(R.id.rvProductos).apply {
            layoutManager = GridLayoutManager(this@ProductActivity, 2)
            adapter = productAdapter
            itemAnimator = null
            attachBottomWaveOverscroll(catalogWave)
            addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                    updateCatalogWaveForScroll(recyclerView)
                }
            })
            addItemDecoration(object : RecyclerView.ItemDecoration() {
                private val halfGap = 6.dp.toInt()

                override fun getItemOffsets(
                    outRect: android.graphics.Rect,
                    view: View,
                    parent: RecyclerView,
                    state: RecyclerView.State
                ) {
                    outRect.set(halfGap, halfGap, halfGap, halfGap)
                }
            })
        }
        previousCatalogPage = findViewById(R.id.btnCatalogPreviousPage)
        nextCatalogPage = findViewById(R.id.btnCatalogNextPage)
        catalogPageLabel = findViewById(R.id.tvCatalogPage)
        catalogPagination = findViewById(R.id.catalogPagination)
        previousCatalogPage.pressScale()
        nextCatalogPage.pressScale()
        previousCatalogPage.setOnClickListener { changeCatalogPage(-1) }
        nextCatalogPage.setOnClickListener { changeCatalogPage(1) }
        val catalogAppBar = findViewById<AppBarLayout>(R.id.catalogAppBar)
        val collapsibleHeader = findViewById<View>(R.id.catalogCollapsibleHeader)
        catalogAppBar.addOnOffsetChangedListener(
            AppBarLayout.OnOffsetChangedListener { appBar, verticalOffset ->
                val scrollRange = appBar.totalScrollRange
                val collapseFraction = if (scrollRange > 0) {
                    (-verticalOffset).toFloat() / scrollRange.toFloat()
                } else {
                    0f
                }.coerceIn(0f, 1f)
                collapsibleHeader.alpha = 1f - collapseFraction
                collapsibleHeader.translationY = -12.dp * collapseFraction
                catalogWave.alpha = 1f - collapseFraction

                val heroDrawable = catalogHero.drawable as? AnimatedImageDrawable
                val reducedMotion = Settings.Global.getFloat(
                    contentResolver,
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1f
                ) == 0f
                if (heroDrawable != null) {
                    if (collapseFraction > 0.90f) {
                        heroDrawable.stop()
                    } else if (!reducedMotion && !heroDrawable.isRunning) {
                        heroDrawable.start()
                    }
                }
            }
        )
        findViewById<EditText>(R.id.etBuscar).addTextChangedListener { text ->
            applyCatalogFilter()
        }
        categoryPickerButton.setOnClickListener { showCategoriesSheet() }
        findViewById<View>(R.id.brandHome).apply {
            pressScale()
            setOnClickListener { returnToCatalog() }
        }
        viewAllButton.setOnClickListener {
            selectedCategory = null
            findViewById<EditText>(R.id.etBuscar).text.clear()
            selectCategory(null)
        }
        findViewById<View>(R.id.btnActualizar).setOnClickListener {
            loadProducts()
            loadCategories()
        }
        retryButton.setOnClickListener {
            loadProducts()
            loadCategories()
        }
        drawerButton.setOnClickListener {
            menuController.toggle()
        }
        profileButton.setOnClickListener {
            if (sessionManager.isLoggedIn()) {
                openProfile()
            } else {
                startActivity(Intent(this, LoginActivity::class.java))
            }
        }
        findViewById<View>(R.id.menuProfileHeader).apply {
            pressScale()
            setOnClickListener {
                if (sessionManager.isLoggedIn()) openProfile()
            }
        }
        createButton.setOnClickListener {
            launchProductForm(Intent(this, ProductFormActivity::class.java))
        }
        refreshSessionUi()
        loadCategories()
    }

    override fun onStart() {
        super.onStart()
        networkMonitor = NetworkMonitor(this).also { monitor ->
            monitor.start(::onNetworkStatusChanged)
        }
    }

    override fun onStop() {
        networkMonitor?.stop()
        networkMonitor = null
        if (::menuController.isInitialized) menuController.closeImmediate()
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        if (::sessionManager.isInitialized) {
            val currentToken = sessionManager.getToken()
            val currentRole = sessionManager.getRole()
            val sessionChanged =
                currentToken != lastObservedToken || currentRole != lastObservedRole
            lastObservedToken = currentToken
            lastObservedRole = currentRole
            if (sessionChanged) {
                unreadNotificationCount = 0
                lastNotificationCount = null
            }
            refreshSessionUi()
            if (!initialProductsRequestStarted || sessionChanged) loadProducts()
            val shouldSyncSession = !sessionSyncDone || sessionChanged
            sessionSyncDone = true
            if (sessionManager.isLoggedIn() && shouldSyncSession) {
                loadCurrentUser()
                loadNotificationCount()
            }
            if (refreshCountsOnResume && sessionManager.isLoggedIn()) {
                refreshCountsOnResume = false
                loadNotificationCount()
            }
            if (
                sessionManager.isAdmin() &&
                currentToken != null &&
                currentToken != lastPendingVoucherCheckToken
            ) {
                loadPendingVoucher()
            }
        }
    }

    private fun refreshSessionUi() {
        val loggedIn = sessionManager.isLoggedIn()
        if (!loggedIn) {
            unreadNotificationCount = 0
        }
        drawerButton.contentDescription = "Abrir menú de navegación"
        createButton.visibility = if (sessionManager.isAdmin()) View.VISIBLE else View.GONE
        productAdapter.setAdminMode(sessionManager.isAdmin())
        val username = sessionManager.getUsername()?.trim().orEmpty()
        val shortName = username.takeIf { it.isNotBlank() }?.let {
            if (it.length > 10) "${it.take(9)}…" else it
        }.orEmpty()
        findViewById<View>(R.id.menuProfileHeader).visibility =
            if (loggedIn) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.tvMenuUsername).text = shortName
        findViewById<TextView>(R.id.tvMenuRole).text =
            if (sessionManager.isAdmin()) "Administrador" else "Cliente"
        findViewById<TextView>(R.id.tvMenuAvatar).text =
            username.firstOrNull()?.uppercase() ?: "U"
        profileName.text = if (loggedIn) shortName.ifBlank { "Usuario" } else "Ingresar"
        profileButton.contentDescription = if (loggedIn) {
            "Abrir perfil de $shortName"
        } else {
            "Iniciar sesión"
        }
        bindAvatar(
            profileAvatar,
            profileAvatarFallback,
            sessionManager.getAvatarUrl(),
            loggedIn,
            username
        )
        bindAvatar(
            findViewById(R.id.ivMenuAvatar),
            findViewById(R.id.tvMenuAvatar),
            sessionManager.getAvatarUrl(),
            loggedIn,
            username
        )
        lastNotificationCount = unreadNotificationCount
        renderDrawerOptions()
    }

    private fun renderDrawerOptions() {
        drawerOptions.removeAllViews()
        addDrawerOption("Catálogo", R.drawable.icon_3d_catalogo) { menuController.close() }
        when {
            !sessionManager.isLoggedIn() -> {
                addDrawerOption("Armar una PC", R.drawable.icon_3d_armar_pc) { openBuildPc() }
                addDrawerOption("Iniciar sesión", R.drawable.icon_3d_perfil) {
                    startActivity(Intent(this, LoginActivity::class.java))
                }
            }
            sessionManager.isAdmin() -> {
                addDrawerOption("Notificaciones", R.drawable.icon_3d_admin) {
                    launchFromMenu(Intent(this, NotificationsActivity::class.java))
                }
                addDrawerOption("Bandeja de Pedidos de Clientes", R.drawable.icon_3d_pedidos) {
                    launchFromMenu(Intent(this, AdminOrdersActivity::class.java))
                }
                addDrawerOption("Nuevo Producto (+)", R.drawable.icon_3d_admin) {
                    launchProductForm(Intent(this, ProductFormActivity::class.java))
                }
            }
            else -> {
                addDrawerOption("Mis Pedidos", R.drawable.icon_3d_pedidos) {
                    launchFromMenu(Intent(this, MyOrdersActivity::class.java))
                }
                addDrawerOption("Armar una PC", R.drawable.icon_3d_armar_pc) { openBuildPc() }
            }
        }
        if (sessionManager.isLoggedIn()) {
            addDrawerOption("Cerrar sesión", R.drawable.icon_3d_perfil) { logout() }
        }
    }

    private fun openProfile() {
        if (!sessionManager.isLoggedIn()) {
            startActivity(Intent(this, LoginActivity::class.java))
            return
        }
        if (::menuController.isInitialized) menuController.closeImmediate()
        val destination = if (sessionManager.isAdmin()) {
            AdminPanelActivity::class.java
        } else {
            UserPanelActivity::class.java
        }
        startActivity(Intent(this, destination))
    }

    private fun bindAvatar(
        image: ImageView,
        fallback: TextView,
        avatarUrl: String?,
        isLoggedIn: Boolean,
        username: String
    ) {
        image.setImageResource(R.drawable.ic_account_circle)
        image.visibility = if (isLoggedIn) View.GONE else View.VISIBLE
        fallback.text = username.firstOrNull()?.uppercase() ?: "U"
        fallback.visibility = if (isLoggedIn) View.VISIBLE else View.GONE
        val value = avatarUrl?.trim().orEmpty()
        if (value.isBlank()) return

        if (value.startsWith("content://")) {
            try {
                image.setImageURI(Uri.parse(value))
                image.visibility = if (image.drawable == null) View.GONE else View.VISIBLE
                fallback.visibility = if (image.drawable == null) View.VISIBLE else View.GONE
            } catch (_: SecurityException) {
                image.visibility = View.GONE
                fallback.visibility = View.VISIBLE
            }
            return
        }
        val uri = Uri.parse(value)
        if (uri.scheme != "https" && uri.scheme != "http" || uri.host.isNullOrBlank()) return
        imageLoader.get(
            value,
            object : ImageLoader.ImageListener {
                override fun onResponse(
                    response: ImageLoader.ImageContainer?,
                    isImmediate: Boolean
                ) {
                    val bitmap = response?.bitmap
                    if (bitmap == null) {
                        image.visibility = View.GONE
                        fallback.visibility = if (isLoggedIn) View.VISIBLE else View.GONE
                    } else {
                        image.setImageBitmap(bitmap)
                        image.visibility = View.VISIBLE
                        fallback.visibility = View.GONE
                    }
                }

                override fun onErrorResponse(error: com.android.volley.VolleyError?) {
                    image.visibility = View.GONE
                    fallback.visibility = if (isLoggedIn) View.VISIBLE else View.GONE
                }
            },
            96,
            96
        )
    }

    private fun addDrawerOption(label: String, iconRes: Int, onClick: () -> Unit) {
        val button = com.google.android.material.button.MaterialButton(this).apply {
            text = label
            isAllCaps = false
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            setTextColor(getColor(R.color.brand_text_primary))
            setIconResource(iconRes)
            iconTint = null
            iconSize = 28.dp.toInt()
            iconPadding = 12.dp.toInt()
            iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
            cornerRadius = 14.dp.toInt()
            insetTop = 0
            insetBottom = 0
            setPadding(16.dp.toInt(), 0, 12.dp.toInt(), 0)
            backgroundTintList = ColorStateList.valueOf(getColor(R.color.glass_card_fill))
            strokeColor = ColorStateList.valueOf(getColor(R.color.glass_border_white))
            strokeWidth = (1.5f * resources.displayMetrics.density).toInt().coerceAtLeast(1)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                52.dp.toInt()
            ).apply {
                bottomMargin = 8.dp.toInt()
            }
            pressScale()
            setOnClickListener {
                if (label != "Catálogo" && label != "Cerrar sesión") {
                    menuController.closeImmediate()
                }
                onClick()
            }
        }
        drawerOptions.addView(button)
    }

    private fun openBuildPc() {
        val intent = Intent(this, BuildPcActivity::class.java)
        intent.putExtra(BuildPcActivity.EXTRA_PRODUCTS, ArrayList(products))
        menuController.closeImmediate()
        refreshCountsOnResume = true
        LiquidNavigator.navigate(
            this,
            intent,
            getString(R.string.liquid_loading_build_pc),
            minDurationMs = 2_500L,
            waitForManualReady = true
        )
    }

    private fun launchFromMenu(intent: Intent) {
        menuController.closeImmediate()
        refreshCountsOnResume = true
        startActivity(intent)
    }

    private fun launchProductForm(intent: Intent) {
        menuController.closeImmediate()
        productFormLauncher.launch(intent)
    }

    private fun loadProducts() {
        initialProductsRequestStarted = true
        productsRequestFailed = false
        if (!categoriesRequestFailed) catalogErrorMessage = null
        updateRetryButton()
        progress.visibility = View.VISIBLE
        status.text = "Cargando catálogo..."
        val request = object : JsonArrayRequest(
            Request.Method.GET,
            ApiConfig.BASE_URL + ApiConfig.PRODUCTOS,
            null,
            { response ->
                progress.visibility = View.GONE
                productsRequestFailed = false
                hasProductsResponse = true
                if (!categoriesRequestFailed) catalogErrorMessage = null
                val loadedProducts = parseProducts(response)
                showProducts(loadedProducts)
                liquidOverlay?.markContentReady()
                updateRetryButton()
                status.text = if (categoriesRequestFailed && catalogErrorMessage != null) {
                    catalogErrorMessage
                } else {
                    "Productos disponibles: ${response.length()}"
                }
                if (!firstLoadDone && products.isNotEmpty()) {
                    firstLoadDone = true
                    findViewById<RecyclerView>(R.id.rvProductos).animateFirstItems()
                }
                updateEmptyMessage()
            },
            { error ->
                progress.visibility = View.GONE
                catalogErrorMessage = ApiErrorParser.message(error)
                status.text = catalogErrorMessage
                productsRequestFailed = true
                updateEmptyMessage()
                updateRetryButton()
                updateEmptyMessage()
                liquidOverlay?.markContentReady()
            }
        ) {}
        request.retryPolicy = DefaultRetryPolicy(
            10_000,
            2,
            DefaultRetryPolicy.DEFAULT_BACKOFF_MULT
        )
        requestQueue.add(request)
    }

    private fun loadCurrentUser() {
        val request = object : JsonObjectRequest(
            Request.Method.GET,
            ApiConfig.BASE_URL + MobileApiRoutes.ME,
            null,
            { response ->
                val user = response.dataObject()
                if (response.optString("status") != "success" || user == null) {
                    if (response.apiMessage() != null) status.text = response.apiMessage()
                } else {
                    val role = user.valueString("rol") ?: sessionManager.getRole().orEmpty()
                    if (!sessionManager.isAdminRole(role) && !sessionManager.isCustomerRole(role)) {
                        status.text = "La cuenta no tiene un rol habilitado para la aplicación."
                    } else {
                        val id = user.valueString("id")?.toIntOrNull()
                        sessionManager.saveSession(
                            token = sessionManager.getToken().orEmpty(),
                            rol = role,
                            username = user.valueString("username")
                                ?: sessionManager.getUsername().orEmpty(),
                            email = user.valueString("email") ?: sessionManager.getEmail().orEmpty(),
                            userId = id ?: sessionManager.getUserId(),
                            avatarUrl = user.valueString("avatarUrl")
                                ?: user.valueString("avatar_url")
                        )
                        if (!role.equals(lastObservedRole, ignoreCase = true)) {
                            lastObservedRole = role
                            unreadNotificationCount = 0
                            lastNotificationCount = null
                            loadNotificationCount()
                            if (sessionManager.isAdmin()) loadPendingVoucher()
                        }
                        refreshSessionUi()
                    }
                }
            },
            { error ->
                when {
                    ApiErrorParser.isUnauthorized(error) -> expireSession()
                    error.isNotFound() -> Unit
                    else -> status.text = ApiErrorParser.message(error)
                }
            }
        ) {
            override fun getHeaders(): MutableMap<String, String> = sessionManager.authorizationHeaders()
        }
        requestQueue.add(request)
    }

    private fun loadNotificationCount() {
        val request = object : JsonObjectRequest(
            Request.Method.GET,
            ApiConfig.BASE_URL + MobileApiRoutes.NOTIFICATION_COUNT,
            null,
            { response ->
                val data = response.dataObject()
                if (response.optString("status") == "success" && data != null) {
                    unreadNotificationCount = data.optInt("no_leidas", 0).coerceAtLeast(0)
                    refreshSessionUi()
                } else if (response.apiMessage() != null) {
                    status.text = response.apiMessage()
                }
            },
            { error ->
                when {
                    ApiErrorParser.isUnauthorized(error) -> expireSession()
                    error.isNotFound() -> {
                        unreadNotificationCount = 0
                        refreshSessionUi()
                    }
                    else -> status.text = ApiErrorParser.message(error)
                }
            }
        ) {
            override fun getHeaders(): MutableMap<String, String> = sessionManager.authorizationHeaders()
        }
        requestQueue.add(request)
    }

    private fun loadPendingVoucher() {
        val token = sessionManager.getToken() ?: return
        if (token == lastPendingVoucherCheckToken) return
        lastPendingVoucherCheckToken = token
        val request = object : JsonObjectRequest(
            Request.Method.GET,
            ApiConfig.BASE_URL + MobileApiRoutes.ADMIN_PENDING_PAYMENTS,
            null,
            { response ->
                val data = response.dataArray()
                if (response.optString("status") != "success" || data == null) {
                    if (response.apiMessage() != null) status.text = response.apiMessage()
                } else {
                    val total = response.optJSONObject("meta")?.optInt("total", -1) ?: -1
                    if (total < 0) {
                        status.text = "La respuesta de pedidos pendientes no incluye el conteo."
                    } else if (total > 0 && data.length() > 0 && !autoVoucherReviewOpened) {
                        val firstItem = data.optJSONObject(0)
                        val order = firstItem?.let(ApiOrder::fromJson)
                        if (order?.status == "pago_pendiente") {
                            autoVoucherReviewOpened = true
                            startActivity(
                                Intent(this, AdminVoucherReviewActivity::class.java)
                                    .putExtra(AdminVoucherReviewActivity.EXTRA_ORDER_ID, order.id)
                            )
                        }
                    }
                }
            },
            { error ->
                if (ApiErrorParser.isUnauthorized(error)) expireSession()
                else if (!error.isNotFound()) status.text = ApiErrorParser.message(error)
            }
        ) {
            override fun getHeaders(): MutableMap<String, String> = sessionManager.authorizationHeaders()
        }
        requestQueue.add(request)
    }

    private fun loadCategories() {
        categoriesRequestFailed = false
        if (!productsRequestFailed) catalogErrorMessage = null
        updateRetryButton()
        val request = JsonArrayRequest(
            Request.Method.GET,
            ApiConfig.BASE_URL + ApiConfig.CATEGORIAS,
            null,
            { response ->
                categories.clear()
                for (index in 0 until response.length()) {
                    val item = response.optJSONObject(index) ?: continue
                    val id = when (val value = item.opt("id")) {
                        is Number -> value.toInt()
                        is String -> value.toIntOrNull()
                        else -> null
                    } ?: continue
                    val name = if (item.isNull("nombre")) "" else item.optString("nombre")
                    if (name.isNotBlank()) categories.add(Category(id, name))
                }
                selectedCategory = selectedCategory?.let { selected ->
                    categories.firstOrNull { sameCategory(it, selected) }
                }
                updateCategoryButtonLabel()
                applyCatalogFilter()
                updateEmptyMessage()
                categoriesRequestFailed = false
                if (!productsRequestFailed) {
                    catalogErrorMessage = null
                    if (hasProductsResponse) {
                        status.text = "Productos disponibles: ${products.size}"
                    }
                }
                updateRetryButton()
            },
            { error ->
                categoriesRequestFailed = true
                catalogErrorMessage =
                    "No se pudieron cargar las categorías. ${ApiErrorParser.message(error)}"
                status.text = catalogErrorMessage
                updateRetryButton()
                updateEmptyMessage()
            }
        )
        request.retryPolicy = DefaultRetryPolicy(
            10_000,
            2,
            DefaultRetryPolicy.DEFAULT_BACKOFF_MULT
        )
        requestQueue.add(request)
    }

    private fun selectCategory(category: Category?) {
        selectedCategory = category
        applyCatalogFilter()
        updateCategoryButtonLabel()
    }

    private fun applyCatalogFilter() {
        catalogPage = 0
        filteredProductCount = productAdapter.filter(
            findViewById<EditText>(R.id.etBuscar).text.toString(),
            selectedCategory,
            0,
            PAGE_SIZE
        )
        updateCatalogPager()
        productsRecyclerView.scrollToPosition(0)
        catalogWave.animateBottomRiseToRest()
        updateEmptyMessage()
    }

    private fun changeCatalogPage(direction: Int) {
        val pageCount = ((filteredProductCount + PAGE_SIZE - 1) / PAGE_SIZE).coerceAtLeast(1)
        val nextPage = (catalogPage + direction).coerceIn(0, pageCount - 1)
        if (nextPage == catalogPage) return
        catalogPage = nextPage
        filteredProductCount = productAdapter.filter(
            findViewById<EditText>(R.id.etBuscar).text.toString(),
            selectedCategory,
            catalogPage * PAGE_SIZE,
            PAGE_SIZE
        )
        updateCatalogPager()
        productsRecyclerView.scrollToPosition(0)
        catalogWave.animateBottomRiseToRest()
        productsRecyclerView.post { updateCatalogWaveForScroll(productsRecyclerView) }
        updateEmptyMessage()
    }

    private fun updateCatalogPager() {
        val pageCount = ((filteredProductCount + PAGE_SIZE - 1) / PAGE_SIZE).coerceAtLeast(1)
        val hasMultiplePages = filteredProductCount > PAGE_SIZE
        catalogPagination.visibility = if (hasMultiplePages) View.VISIBLE else View.GONE
        catalogPageLabel.text = "Página ${catalogPage + 1} de $pageCount"
        previousCatalogPage.isEnabled = catalogPage > 0
        nextCatalogPage.isEnabled = catalogPage < pageCount - 1
    }

    private fun updateCatalogWaveForScroll(recyclerView: RecyclerView) {
        val atBottom = !recyclerView.canScrollVertically(1)
        catalogWave.animateBottomRiseToFraction(
            if (atBottom && productAdapter.itemCount > 0) 0.72f else 0f
        )
    }

    private fun updateCategoryButtonLabel() {
        val category = selectedCategory
        val label = category?.nombre ?: "Todos"
        val count = if (category == null) {
            products.size
        } else {
            products.count(category::matches)
        }
        categoryPickerLabel.text = if (category == null) {
            "Categorías: Todos"
        } else {
            "Categorías: $label ($count)"
        }
    }

    private fun returnToCatalog() {
        selectedCategory = null
        findViewById<EditText>(R.id.etBuscar).text.clear()
        selectCategory(null)
        if (::menuController.isInitialized) menuController.closeImmediate()
        findViewById<AppBarLayout>(R.id.catalogAppBar).setExpanded(true, false)
        findViewById<RecyclerView>(R.id.rvProductos).scrollToPosition(0)
    }

    private fun sameCategory(first: Category, second: Category): Boolean =
        (first.id != null && first.id == second.id) ||
            normalizeCategoryName(first.nombre) == normalizeCategoryName(second.nombre)

    private fun showCategoriesSheet() {
        val dialog = BottomSheetDialog(this)
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16.dp.toInt(), 12.dp.toInt(), 16.dp.toInt(), 20.dp.toInt())
            background = GradientDrawable().apply {
                setColor(getColor(R.color.glass_card_elevated))
                setCornerRadii(
                    floatArrayOf(
                        24.dp, 24.dp, 24.dp, 24.dp,
                        0f, 0f, 0f, 0f
                    )
                )
            }
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                minOf((resources.displayMetrics.heightPixels * 0.78f).toInt(), 640.dp.toInt())
            )
        }
        val title = TextView(this).apply {
            text = "Categorías"
            setTextColor(getColor(R.color.brand_text_primary))
            textSize = 20f
            setPadding(4.dp.toInt(), 8.dp.toInt(), 4.dp.toInt(), 12.dp.toInt())
        }
        panel.addView(title)
        val options = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(options)
        }
        panel.addView(
            scroll,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        val availableProducts = products
        fun addOption(category: Category?, label: String, count: Int) {
            val button = MaterialButton(this).apply {
                text = "$label ($count)"
                isAllCaps = false
                minHeight = 48.dp.toInt()
                insetTop = 0
                insetBottom = 0
                cornerRadius = 14.dp.toInt()
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                setPadding(16.dp.toInt(), 0, 12.dp.toInt(), 0)
                backgroundTintList = ColorStateList.valueOf(
                    getColor(
                        if (category != null &&
                            selectedCategory?.let { sameCategory(category, it) } == true
                        ) {
                            R.color.brand_blue
                        } else {
                            R.color.glass_card_fill
                        }
                    )
                )
                setTextColor(
                    getColor(
                        if (category != null &&
                            selectedCategory?.let { sameCategory(category, it) } == true
                        ) {
                            R.color.white
                        } else {
                            R.color.brand_text_primary
                        }
                    )
                )
                strokeColor = ColorStateList.valueOf(getColor(R.color.glass_border_white))
                strokeWidth = (1.5f * resources.displayMetrics.density).toInt().coerceAtLeast(1)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    52.dp.toInt()
                ).apply { bottomMargin = 8.dp.toInt() }
                pressScale()
                setOnClickListener {
                    selectCategory(category)
                    dialog.dismiss()
                }
            }
            options.addView(button)
        }
        addOption(null, "Todos", availableProducts.size)
        val collator = Collator.getInstance(Locale.forLanguageTag("es-PE"))
        categories.sortedWith { first, second -> collator.compare(first.nombre, second.nombre) }
            .forEach { category ->
                val count = availableProducts.count(category::matches)
                addOption(category, category.nombre, count)
            }

        dialog.setContentView(panel)
        dialog.show()
        dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
            ?.setBackgroundColor(Color.TRANSPARENT)
    }

    private fun parseProducts(response: JSONArray): List<Product> {
        val result = mutableListOf<Product>()
        for (index in 0 until response.length()) {
            val item = response.optJSONObject(index) ?: continue
            result.add(
                Product(
                    id = item.optString("id", index.toString()),
                    nombre = nullableString(item, "nombre") ?: "Producto sin nombre",
                    marca = nullableString(item, "marca"),
                    modelo = nullableString(item, "modelo"),
                    precio = nullableDouble(item, "precio") ?: 0.0,
                    stock = nullableInt(item, "stock"),
                    descripcion = nullableString(item, "descripcion"),
                    imagen = nullableString(item, "imagen"),
                    idCategoria = nullableInt(item, "id_categoria"),
                    categoria = nullableString(item, "categoria"),
                    activo = nullableInt(item, "activo") ?: 1
                )
            )
        }
        return result
    }

    private fun nullableString(item: JSONObject, field: String): String? {
        if (!item.has(field) || item.isNull(field)) return null
        return item.optString(field).takeIf { it.isNotBlank() && it != "null" }
    }

    private fun nullableDouble(item: JSONObject, field: String): Double? {
        if (!item.has(field) || item.isNull(field)) return null
        return when (val value = item.opt(field)) {
            is Number -> value.toDouble()
            is String -> value.toDoubleOrNull()
            else -> null
        }
    }

    private fun nullableInt(item: JSONObject, field: String): Int? {
        if (!item.has(field) || item.isNull(field)) return null
        return when (val value = item.opt(field)) {
            is Number -> value.toInt()
            is String -> value.toDoubleOrNull()?.toInt()
            else -> null
        }
    }

    private fun showProducts(newProducts: List<Product>) {
        products = newProducts
        catalogPage = 0
        filteredProductCount = productAdapter.updateProducts(newProducts, 0, PAGE_SIZE)
        updateCatalogPager()
        updateCategoryButtonLabel()
        productsRecyclerView.scrollToPosition(0)
        catalogWave.animateBottomRiseToRest()
        updateEmptyMessage()
    }

    private fun updateEmptyMessage() {
        val isEmpty = productAdapter.itemCount == 0
        val hasError = productsRequestFailed || categoriesRequestFailed
        val showEmptyState = isEmpty && (hasProductsResponse || hasError)
        emptyStateContainer.visibility = if (showEmptyState) View.VISIBLE else View.GONE
        emptyMessage.text = if (hasError) {
            catalogErrorMessage ?: status.text
        } else if (isEmpty && selectedCategory != null) {
            "No hay productos en esta categoría"
        } else {
            getString(R.string.products_empty)
        }
        retryButton.visibility =
            if (isEmpty && hasError) View.VISIBLE else View.GONE
        viewAllButton.visibility =
            if (isEmpty && selectedCategory != null && !hasError) View.VISIBLE else View.GONE
        status.visibility = if (isEmpty && hasError) View.GONE else View.VISIBLE
    }

    private fun updateRetryButton() {
        updateEmptyMessage()
    }

    private fun onNetworkStatusChanged(isAvailable: Boolean) {
        val previous = lastNetworkAvailable
        lastNetworkAvailable = isAvailable
        when {
            !isAvailable -> {
                catalogErrorMessage = getString(R.string.network_offline_message)
                status.text = catalogErrorMessage
                productsRequestFailed = true
                updateEmptyMessage()
            }
            previous == false -> {
                loadProducts()
                loadCategories()
            }
            previous == null -> Unit
        }
    }

    private fun openDetails(product: Product) {
        val intent = Intent(this, ProductDetailActivity::class.java)
        intent.putExtra(ProductDetailActivity.EXTRA_PRODUCT, product)
        intent.putExtra(ProductDetailActivity.EXTRA_PRODUCTS, ArrayList(products))
        startActivity(intent)
    }

    private fun openEditForm(product: Product) {
        val intent = Intent(this, ProductFormActivity::class.java)
        intent.putExtra(ProductFormActivity.EXTRA_PRODUCT, product)
        launchProductForm(intent)
    }

    private fun confirmDelete(product: Product) {
        AlertDialog.Builder(this)
            .setTitle("Eliminar producto")
            .setMessage("¿Deseas eliminar ${product.nombre}?")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Eliminar") { _, _ -> deleteProduct(product) }
            .show()
    }

    private fun deleteProduct(product: Product) {
        val request = object : StringRequest(
            Request.Method.DELETE,
            ApiConfig.BASE_URL + ApiConfig.PRODUCTOS + "/${product.id}",
            { _ ->
                Toast.makeText(this, "Producto eliminado", Toast.LENGTH_SHORT).show()
                loadProducts()
            },
            { error -> handleProtectedError(error) }
        ) {
            override fun getHeaders(): MutableMap<String, String> = protectedHeaders()
            override fun getBodyContentType(): String = "application/json; charset=utf-8"
        }
        requestQueue.add(request)
    }

    private fun logout() {
        val token = sessionManager.getToken()
        if (token.isNullOrBlank()) {
            sessionManager.clearSession()
            menuController.closeImmediate()
            refreshSessionUi()
            return
        }
        val request = object : StringRequest(
            Request.Method.POST,
            ApiConfig.BASE_URL + ApiConfig.LOGOUT,
            {
                sessionManager.clearSession()
                menuController.closeImmediate()
                refreshSessionUi()
                Toast.makeText(this, "Sesión cerrada", Toast.LENGTH_SHORT).show()
            },
            { error ->
                if (ApiErrorParser.isUnauthorized(error)) {
                    sessionManager.clearSession()
                    menuController.closeImmediate()
                    refreshSessionUi()
                    startActivity(Intent(this, LoginActivity::class.java))
                } else {
                    status.text = ApiErrorParser.message(error)
                }
            }
        ) {
            override fun getHeaders(): MutableMap<String, String> = protectedHeaders()
            override fun getBodyContentType(): String = "application/json; charset=utf-8"
        }
        requestQueue.add(request)
    }

    private fun protectedHeaders(): MutableMap<String, String> = hashMapOf(
        "Authorization" to "Bearer ${sessionManager.getToken().orEmpty()}",
        "Content-Type" to "application/json",
        "Accept" to "application/json"
    )

    private fun handleProtectedError(error: com.android.volley.VolleyError) {
        status.text = ApiErrorParser.message(error)
        if (ApiErrorParser.isUnauthorized(error)) {
            sessionManager.clearSession()
            refreshSessionUi()
            startActivity(Intent(this, LoginActivity::class.java))
        }
    }

    private fun expireSession() {
        sessionManager.clearSession()
        unreadNotificationCount = 0
        menuController.closeImmediate()
        refreshSessionUi()
        startActivity(Intent(this, LoginActivity::class.java))
    }

    private companion object {
        const val PAGE_SIZE = 12
    }
}
