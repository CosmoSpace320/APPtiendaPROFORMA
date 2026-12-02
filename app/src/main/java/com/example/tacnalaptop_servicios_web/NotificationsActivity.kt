package com.example.tacnalaptop_servicios_web

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.android.volley.Request
import com.android.volley.RequestQueue
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.Volley
import com.example.tacnalaptop_servicios_web.ui.applyBrandSystemBars
import com.example.tacnalaptop_servicios_web.ui.showcase.loadAnimatedWebp
import com.example.tacnalaptop_servicios_web.ui.motion.pressScale
import org.json.JSONObject

class NotificationsActivity : AppCompatActivity() {
    private lateinit var session: SessionManager
    private lateinit var queue: RequestQueue
    private lateinit var adapter: NotificationAdapter
    private lateinit var recycler: RecyclerView
    private lateinit var emptyState: View
    private lateinit var emptyText: TextView
    private lateinit var markAllButton: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = SessionManager(this)
        if (!session.isLoggedIn()) {
            finish()
            return
        }
        queue = Volley.newRequestQueue(applicationContext)
        setContentView(R.layout.activity_notifications)
        applyBrandSystemBars()
        findViewById<View>(R.id.btnNotificationsBack).apply {
            pressScale()
            setOnClickListener { finish() }
        }
        markAllButton = findViewById(R.id.btnMarkAllNotifications)
        markAllButton.pressScale()
        markAllButton.setOnClickListener { markAllRead() }
        recycler = findViewById(R.id.rvNotifications)
        emptyState = findViewById(R.id.notificationsEmptyState)
        emptyText = findViewById(R.id.tvNotificationsEmpty)
        findViewById<android.widget.ImageView>(R.id.ivNotificationsEmpty)
            .loadAnimatedWebp(R.raw.anim_carrito_vacio, this)
        findViewById<View>(R.id.btnRetryNotifications).apply {
            pressScale()
            setOnClickListener { loadNotifications() }
        }
        adapter = NotificationAdapter(::markRead)
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapter
    }

    override fun onResume() {
        super.onResume()
        if (::adapter.isInitialized) loadNotifications()
    }

    private fun loadNotifications() {
        val request = object : JsonObjectRequest(
            Request.Method.GET,
            ApiConfig.BASE_URL + MobileApiRoutes.NOTIFICATIONS,
            null,
            { response ->
                val data = response.dataArray()
                if (response.optString("status") != "success" || data == null) {
                    showEmpty(response.apiMessage() ?: "No se pudieron cargar las notificaciones.")
                } else {
                    val notifications = (0 until data.length()).mapNotNull { index ->
                        data.optJSONObject(index)?.let(ApiNotification::fromJson)
                    }
                    adapter.submitItems(notifications)
                    markAllButton.visibility =
                        if (notifications.any { !it.isRead }) View.VISIBLE else View.GONE
                    if (notifications.isEmpty()) showEmpty("No tienes notificaciones por ahora")
                    else showList()
                }
            },
            { error ->
                when {
                    ApiErrorParser.isUnauthorized(error) -> expireSession()
                    error.isNotFound() -> {
                        adapter.submitItems(emptyList())
                        markAllButton.visibility = View.GONE
                        showEmpty("No tienes notificaciones por ahora")
                    }
                    else -> showEmpty(ApiErrorParser.message(error))
                }
            }
        ) {
            override fun getHeaders(): MutableMap<String, String> = session.authorizationHeaders()
        }
        queue.add(request)
    }

    private fun markRead(notification: ApiNotification) {
        if (notification.isRead) {
            openReference(notification)
            return
        }
        postRead(MobileApiRoutes.notificationRead(notification.id)) {
            openReference(notification)
        }
    }

    private fun markAllRead() {
        postRead(MobileApiRoutes.MARK_ALL_NOTIFICATIONS_READ) {
            loadNotifications()
        }
    }

    private fun postRead(path: String, onSuccess: () -> Unit) {
        val request = object : JsonObjectRequest(
            Request.Method.POST,
            ApiConfig.BASE_URL + path,
            JSONObject(),
            { response ->
                if (response.optString("status") == "success") {
                    onSuccess()
                } else {
                    Toast.makeText(
                        this,
                        response.apiMessage() ?: "No se pudo actualizar la notificación.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            },
            { error ->
                when {
                    ApiErrorParser.isUnauthorized(error) -> expireSession()
                    error.isNotFound() -> Toast.makeText(
                        this,
                        "La acción de notificaciones aún no está disponible.",
                        Toast.LENGTH_LONG
                    ).show()
                    else -> Toast.makeText(this, ApiErrorParser.message(error), Toast.LENGTH_LONG).show()
                }
            }
        ) {
            override fun getHeaders(): MutableMap<String, String> = session.authorizationHeaders()
        }
        queue.add(request)
    }

    private fun openReference(notification: ApiNotification) {
        if (
            notification.referenceId != null &&
            notification.type.contains("pedido", ignoreCase = true)
        ) {
            startActivity(
                Intent(this, OrderDetailActivity::class.java)
                    .putExtra(OrderDetailActivity.EXTRA_ORDER_ID, notification.referenceId)
            )
        } else {
            loadNotifications()
        }
    }

    private fun showEmpty(message: String) {
        emptyText.text = message
        emptyState.visibility = View.VISIBLE
        recycler.visibility = View.GONE
    }

    private fun showList() {
        emptyState.visibility = View.GONE
        recycler.visibility = View.VISIBLE
    }

    private fun expireSession() {
        session.clearSession()
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }

    private class NotificationAdapter(
        private val onClick: (ApiNotification) -> Unit
    ) : RecyclerView.Adapter<NotificationAdapter.NotificationViewHolder>() {
        private var items: List<ApiNotification> = emptyList()

        fun submitItems(newItems: List<ApiNotification>) {
            items = newItems
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NotificationViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_notification, parent, false)
            view.pressScale()
            return NotificationViewHolder(view, onClick)
        }

        override fun onBindViewHolder(holder: NotificationViewHolder, position: Int) {
            holder.bind(items[position])
        }

        override fun getItemCount(): Int = items.size

        class NotificationViewHolder(
            itemView: View,
            private val onClick: (ApiNotification) -> Unit
        ) : RecyclerView.ViewHolder(itemView) {
            fun bind(notification: ApiNotification) {
                itemView.findViewById<TextView>(R.id.tvNotificationTitle).text = notification.title
                itemView.findViewById<TextView>(R.id.tvNotificationMessage).text =
                    notification.message
                itemView.findViewById<TextView>(R.id.tvNotificationDate).text =
                    notification.createdAt.orEmpty()
                itemView.findViewById<View>(R.id.viewNotificationUnread).visibility =
                    if (notification.isRead) View.INVISIBLE else View.VISIBLE
                itemView.setOnClickListener { onClick(notification) }
            }
        }
    }
}
