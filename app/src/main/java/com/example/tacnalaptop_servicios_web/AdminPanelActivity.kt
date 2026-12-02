package com.example.tacnalaptop_servicios_web

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.android.volley.Request
import com.android.volley.RequestQueue
import com.android.volley.toolbox.JsonArrayRequest
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.Volley
import com.example.tacnalaptop_servicios_web.ui.applyBrandSystemBars
import com.example.tacnalaptop_servicios_web.ui.motion.pressScale
import com.example.tacnalaptop_servicios_web.ui.showcase.PcStageView
import com.example.tacnalaptop_servicios_web.ui.showcase.installAmbientGlassBackdrop

class AdminPanelActivity : AppCompatActivity() {
    private lateinit var session: SessionManager
    private lateinit var queue: RequestQueue
    private lateinit var activeProducts: TextView
    private lateinit var pendingOrders: TextView
    private lateinit var status: TextView
    private lateinit var stage: PcStageView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = SessionManager(this)
        if (!session.isAdmin()) {
            finish()
            return
        }
        setContentView(R.layout.activity_admin_panel)
        installAmbientGlassBackdrop()
        applyBrandSystemBars()
        queue = Volley.newRequestQueue(applicationContext)
        activeProducts = findViewById(R.id.tvAdminActiveProducts)
        pendingOrders = findViewById(R.id.tvAdminPendingOrders)
        status = findViewById(R.id.tvAdminPanelStatus)
        stage = findViewById(R.id.adminPanelStage)
        setPanelIcon(R.id.btnAdminNewProduct, R.drawable.icon_3d_admin)
        setPanelIcon(R.id.btnAdminOrders, R.drawable.icon_3d_pedidos)
        setPanelIcon(R.id.btnAdminNotifications, R.drawable.icon_3d_admin)
        stage.useTransparentBackground()
        stage.showSingleModel(
            primaryAsset = "3d/extras/consola_admin.glb",
            fallbackAsset = "3d/parts/cpu.glb",
            fallbackDrawable = R.drawable.model_consola_admin
        )
        findViewById<TextView>(R.id.tvAdminPanelName).text =
            "${session.getUsername()?.takeIf { it.isNotBlank() } ?: "Administrador"} · Administrador"
        findViewById<TextView>(R.id.tvAdminPanelEmail).text = session.getEmail().orEmpty()

        findViewById<View>(R.id.btnAdminPanelBack).apply {
            pressScale()
            setOnClickListener { finish() }
        }
        findViewById<View>(R.id.btnAdminNewProduct).apply {
            pressScale()
            setOnClickListener { startActivity(Intent(this@AdminPanelActivity, ProductFormActivity::class.java)) }
        }
        findViewById<View>(R.id.btnAdminOrders).apply {
            pressScale()
            setOnClickListener { startActivity(Intent(this@AdminPanelActivity, AdminOrdersActivity::class.java)) }
        }
        findViewById<View>(R.id.btnAdminNotifications).apply {
            pressScale()
            setOnClickListener { startActivity(Intent(this@AdminPanelActivity, NotificationsActivity::class.java)) }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::stage.isInitialized) stage.resumeStage()
        if (::queue.isInitialized && ::activeProducts.isInitialized) loadSummary()
    }

    override fun onPause() {
        if (::stage.isInitialized) stage.pauseStage()
        super.onPause()
    }

    override fun onDestroy() {
        if (::stage.isInitialized) stage.release()
        super.onDestroy()
    }

    private fun loadSummary() {
        loadActiveProducts()
        loadPendingOrders()
    }

    private fun loadActiveProducts() {
        val request = JsonArrayRequest(
            Request.Method.GET,
            ApiConfig.BASE_URL + ApiConfig.PRODUCTOS,
            null,
            { products ->
                var count = 0
                for (index in 0 until products.length()) {
                    val product = products.optJSONObject(index) ?: continue
                    if (product.optInt("activo", 1) == 1) count++
                }
                activeProducts.text = count.toString()
            },
            { error ->
                activeProducts.text = "—"
                status.text = ApiErrorParser.message(error)
            }
        )
        queue.add(request)
    }

    private fun loadPendingOrders() {
        val request = object : JsonObjectRequest(
            Request.Method.GET,
            ApiConfig.BASE_URL + MobileApiRoutes.ADMIN_PENDING_PAYMENTS,
            null,
            { response ->
                val items = response.dataArray()
                if (response.optString("status") != "success" || items == null) {
                    pendingOrders.text = "—"
                    status.text = response.apiMessage() ?: "No se pudo cargar el resumen de pedidos."
                } else {
                    pendingOrders.text = response.optJSONObject("meta")
                        ?.optInt("total", items.length())
                        ?.toString()
                        ?: items.length().toString()
                }
            },
            { error ->
                pendingOrders.text = "—"
                when {
                    ApiErrorParser.isUnauthorized(error) -> expireSession()
                    error.isNotFound() -> status.text = "El resumen de pagos pendientes aún no está disponible."
                    else -> status.text = ApiErrorParser.message(error)
                }
            }
        ) {
            override fun getHeaders(): MutableMap<String, String> = session.authorizationHeaders()
        }
        queue.add(request)
    }

    private fun expireSession() {
        session.clearSession()
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }

    private fun setPanelIcon(buttonId: Int, drawableId: Int) {
        findViewById<com.google.android.material.button.MaterialButton>(buttonId).apply {
            setIconResource(drawableId)
            iconTint = null
            iconGravity = com.google.android.material.button.MaterialButton.ICON_GRAVITY_TEXT_START
            iconSize = (28 * resources.displayMetrics.density).toInt()
            iconPadding = (12 * resources.displayMetrics.density).toInt()
        }
    }
}
