package com.example.tacnalaptop_servicios_web

import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.android.volley.Request
import com.android.volley.RequestQueue
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.Volley
import com.example.tacnalaptop_servicios_web.ui.applyBrandSystemBars
import com.example.tacnalaptop_servicios_web.ui.motion.dp
import com.example.tacnalaptop_servicios_web.ui.motion.pressScale
import com.example.tacnalaptop_servicios_web.ui.showcase.installAmbientGlassBackdrop
import com.google.android.material.button.MaterialButton

class AdminOrdersActivity : AppCompatActivity() {
    private lateinit var adapter: OrderAdapter
    private lateinit var recycler: RecyclerView
    private lateinit var emptyText: TextView
    private lateinit var emptyState: View
    private lateinit var session: SessionManager
    private lateinit var queue: RequestQueue
    private var allOrders: List<ApiOrder> = emptyList()
    private var selectedStatus: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = SessionManager(this)
        if (!session.isAdmin()) {
            finish()
            return
        }
        queue = Volley.newRequestQueue(applicationContext)
        setContentView(R.layout.activity_orders)
        installAmbientGlassBackdrop()
        applyBrandSystemBars()
        findViewById<TextView>(R.id.tvOrdersTitle).text = "Bandeja de Pedidos"
        findViewById<View>(R.id.btnOrdersBack).apply {
            pressScale()
            setOnClickListener { finish() }
        }
        recycler = findViewById(R.id.rvOrders)
        emptyText = findViewById(R.id.tvOrdersEmpty)
        emptyState = findViewById(R.id.orderEmptyState)
        findViewById<View>(R.id.btnRetryOrders).apply {
            pressScale()
            setOnClickListener { refreshOrders() }
        }
        adapter = OrderAdapter(isAdmin = true, onOrderClick = ::openOrder)
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapter
        renderFilters()
    }

    override fun onResume() {
        super.onResume()
        if (::adapter.isInitialized) refreshOrders()
    }

    private fun renderFilters() {
        val container = findViewById<LinearLayout>(R.id.layoutOrderFilters)
        val filters = listOf(
            "Todos" to null,
            "Pago pendiente" to "pago_pendiente",
            "Preparando" to "preparando",
            "En camino" to "en_camino",
            "Entregado" to "entregado"
        )
        filters.forEach { (label, status) ->
            val button = MaterialButton(this).apply {
                text = label
                isAllCaps = false
                insetTop = 0
                insetBottom = 0
                cornerRadius = 50.dp.toInt()
                minHeight = 48.dp.toInt()
                minimumHeight = 48.dp.toInt()
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    48.dp.toInt()
                ).apply {
                    marginEnd = 8.dp.toInt()
                }
                pressScale()
                setOnClickListener {
                    selectedStatus = status
                    filtersSelected(container, filters)
                    renderOrders()
                }
            }
            container.addView(button)
        }
        filtersSelected(container, filters)
    }

    private fun filtersSelected(
        container: LinearLayout,
        filters: List<Pair<String, String?>>
    ) {
        filters.forEachIndexed { index, (_, status) ->
            val button = container.getChildAt(index) as MaterialButton
            val selected = selectedStatus == status
            button.backgroundTintList = ColorStateList.valueOf(
                getColor(if (selected) R.color.brand_blue else R.color.brand_surface)
            )
            button.setTextColor(
                getColor(if (selected) R.color.brand_text_primary else R.color.brand_text_secondary)
            )
        }
    }

    private fun refreshOrders() {
        val request = object : JsonObjectRequest(
            Request.Method.GET,
            ApiConfig.BASE_URL + MobileApiRoutes.ADMIN_ORDERS,
            null,
            { response ->
                val items = response.dataArray()
                if (response.optString("status") != "success" || items == null) {
                    allOrders = emptyList()
                    adapter.submitOrders(emptyList())
                    showEmptyState(response.apiMessage() ?: "No se pudo leer la bandeja de pedidos.")
                } else {
                    allOrders = (0 until items.length()).mapNotNull { index ->
                        items.optJSONObject(index)?.let(ApiOrder::fromJson)
                    }
                    renderOrders()
                }
            },
            { error ->
                when {
                    ApiErrorParser.isUnauthorized(error) -> expireSession()
                    error.isNotFound() -> {
                        allOrders = emptyList()
                        adapter.submitOrders(emptyList())
                        renderOrders()
                    }
                    else -> {
                        allOrders = emptyList()
                        adapter.submitOrders(emptyList())
                        showEmptyState(ApiErrorParser.message(error))
                    }
                }
            }
        ) {
            override fun getHeaders(): MutableMap<String, String> = session.authorizationHeaders()
        }
        queue.add(request)
    }

    private fun renderOrders() {
        val orders = allOrders.filter { order ->
            selectedStatus == null || order.status == selectedStatus
        }
        adapter.submitOrders(orders)
        if (orders.isEmpty()) {
            showEmptyState(
                if (selectedStatus == "pago_pendiente") {
                    "No hay vouchers pendientes por revisar"
                } else {
                    "No hay pedidos pendientes por revisar"
                }
            )
        } else {
            emptyState.visibility = View.GONE
            recycler.visibility = View.VISIBLE
        }
    }

    private fun showEmptyState(message: String) {
        emptyText.text = message
        emptyState.visibility = View.VISIBLE
        recycler.visibility = View.GONE
    }

    private fun openOrder(order: ApiOrder) {
        val target = if (order.status == "pago_pendiente") {
            Intent(this, AdminVoucherReviewActivity::class.java)
        } else {
            Intent(this, OrderDetailActivity::class.java)
        }
        val key = if (order.status == "pago_pendiente") {
            AdminVoucherReviewActivity.EXTRA_ORDER_ID
        } else {
            OrderDetailActivity.EXTRA_ORDER_ID
        }
        startActivity(target.putExtra(key, order.id))
    }

    private fun expireSession() {
        session.clearSession()
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }

    override fun onStop() {
        if (::adapter.isInitialized && ::recycler.isInitialized) {
            adapter.stopAnimations(recycler)
        }
        super.onStop()
    }
}
