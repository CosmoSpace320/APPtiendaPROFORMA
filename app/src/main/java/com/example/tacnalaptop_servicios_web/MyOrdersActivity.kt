package com.example.tacnalaptop_servicios_web

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.android.volley.Request
import com.android.volley.RequestQueue
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.Volley
import com.example.tacnalaptop_servicios_web.ui.applyBrandSystemBars
import com.example.tacnalaptop_servicios_web.ui.motion.pressScale
import com.example.tacnalaptop_servicios_web.ui.showcase.HeroAnimationView
import com.example.tacnalaptop_servicios_web.ui.showcase.installAmbientGlassBackdrop
import org.json.JSONObject

class MyOrdersActivity : AppCompatActivity() {
    private lateinit var adapter: OrderAdapter
    private lateinit var recycler: RecyclerView
    private lateinit var queue: RequestQueue
    private lateinit var session: SessionManager
    private lateinit var emptyState: View
    private lateinit var emptyText: TextView
    private lateinit var hero: HeroAnimationView
    private lateinit var retryButton: View
    private var hasLoadedOrders = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = SessionManager(this)
        if (!session.isLoggedIn() || !session.isCustomer()) {
            finish()
            return
        }
        queue = Volley.newRequestQueue(applicationContext)
        setContentView(R.layout.activity_orders)
        installAmbientGlassBackdrop()
        applyBrandSystemBars()
        findViewById<TextView>(R.id.tvOrdersTitle).text = "Mis Pedidos"
        findViewById<View>(R.id.layoutOrderFilters).visibility = View.GONE
        emptyState = findViewById(R.id.orderEmptyState)
        emptyText = findViewById(R.id.tvOrdersEmpty)
        hero = findViewById(R.id.orderStage)
        hero.setAnimationAssets(
            R.drawable.anim_pedido_yape,
            R.raw.anim_pedido_yape,
            R.drawable.illus_sin_pedidos
        )
        findViewById<View>(R.id.btnOrdersBack).apply {
            pressScale()
            setOnClickListener { finish() }
        }
        retryButton = findViewById<View>(R.id.btnRetryOrders).apply {
            pressScale()
            setOnClickListener { refreshOrders() }
        }
        recycler = findViewById(R.id.rvOrders)
        adapter = OrderAdapter(isAdmin = false, onOrderClick = ::openOrder)
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapter
    }

    override fun onResume() {
        super.onResume()
        if (::hero.isInitialized) hero.onResume()
        if (::adapter.isInitialized) refreshOrders()
    }

    override fun onPause() {
        if (::hero.isInitialized) hero.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        super.onDestroy()
    }

    private fun refreshOrders() {
        if (!hasLoadedOrders) {
            emptyText.text = "Cargando tus pedidos..."
            emptyState.visibility = View.VISIBLE
            recycler.visibility = View.GONE
            retryButton.visibility = View.GONE
        }
        val request = object : JsonObjectRequest(
            Request.Method.GET,
            ApiConfig.BASE_URL + MobileApiRoutes.ORDERS,
            null,
            { response ->
                val items = response.dataArray()
                if (response.optString("status") != "success" || items == null) {
                    hasLoadedOrders = true
                    showEmptyState(
                        response.apiMessage() ?: "No se pudo leer la lista de pedidos.",
                        R.drawable.illus_sin_pedidos
                    )
                } else {
                    hasLoadedOrders = true
                    val orders = (0 until items.length()).mapNotNull { index ->
                        items.optJSONObject(index)?.let(ApiOrder::fromJson)
                    }
                    adapter.submitOrders(orders)
                    if (orders.isEmpty()) showNoOrders()
                    else showOrders()
                }
            },
            { error ->
                when {
                    ApiErrorParser.isUnauthorized(error) -> expireSession()
                    error.isNotFound() -> {
                        hasLoadedOrders = true
                        adapter.submitOrders(emptyList())
                        showNoOrders()
                    }
                    else -> {
                        hasLoadedOrders = true
                        showEmptyState(
                            ApiErrorParser.message(error),
                            R.drawable.illus_sin_pedidos
                        )
                    }
                }
            }
        ) {
            override fun getHeaders(): MutableMap<String, String> = session.authorizationHeaders()
        }
        queue.add(request)
    }

    private fun openOrder(order: ApiOrder) {
        startActivity(
            Intent(this, OrderDetailActivity::class.java)
                .putExtra(OrderDetailActivity.EXTRA_ORDER_ID, order.id)
        )
    }

    private fun showEmptyState(
        message: String,
        fallbackDrawable: Int
    ) {
        emptyText.text = message
        hero.setAnimationAssets(
            R.drawable.anim_pedido_yape,
            R.raw.anim_pedido_yape,
            fallbackDrawable
        )
        emptyState.visibility = View.VISIBLE
        retryButton.visibility = View.VISIBLE
        recycler.visibility = View.GONE
    }

    private fun showNoOrders() {
        adapter.submitOrders(emptyList())
        showEmptyState(
            "Aún no tienes pedidos realizados",
            R.drawable.illus_sin_pedidos
        )
        retryButton.visibility = View.GONE
    }

    private fun showOrders() {
        emptyState.visibility = View.GONE
        recycler.visibility = View.VISIBLE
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
