package com.example.tacnalaptop_servicios_web

import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.tacnalaptop_servicios_web.ui.motion.dp
import com.example.tacnalaptop_servicios_web.ui.motion.pressScale
import com.example.tacnalaptop_servicios_web.ui.motion.startPulse
import com.example.tacnalaptop_servicios_web.ui.motion.stopPulse
import java.util.Locale

class OrderAdapter(
    private val isAdmin: Boolean,
    private val onOrderClick: (ApiOrder) -> Unit
) : RecyclerView.Adapter<OrderAdapter.OrderViewHolder>() {
    private var orders: List<ApiOrder> = emptyList()

    fun submitOrders(items: List<ApiOrder>) {
        orders = items
        notifyDataSetChanged()
    }

    fun stopAnimations(recyclerView: RecyclerView) {
        for (index in 0 until recyclerView.childCount) {
            recyclerView.getChildAt(index)
                .findViewById<View>(R.id.layoutOrderRadar)
                ?.let(::stopRadar)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): OrderViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_order, parent, false)
        view.pressScale()
        view.findViewById<View>(R.id.btnOrderAction).pressScale()
        return OrderViewHolder(view, isAdmin, onOrderClick)
    }

    override fun onBindViewHolder(holder: OrderViewHolder, position: Int) {
        holder.bind(orders[position])
    }

    override fun onViewRecycled(holder: OrderViewHolder) {
        holder.stopPulse()
        super.onViewRecycled(holder)
    }

    override fun getItemCount(): Int = orders.size

    class OrderViewHolder(
        itemView: View,
        private val isAdmin: Boolean,
        private val onOrderClick: (ApiOrder) -> Unit
    ) : RecyclerView.ViewHolder(itemView) {
        private val code = itemView.findViewById<TextView>(R.id.tvOrderCode)
        private val customer = itemView.findViewById<TextView>(R.id.tvOrderCustomer)
        private val productNames = itemView.findViewById<TextView>(R.id.tvOrderProducts)
        private val status = itemView.findViewById<TextView>(R.id.tvOrderStatus)
        private val total = itemView.findViewById<TextView>(R.id.tvOrderTotal)
        private val radar = itemView.findViewById<LinearLayout>(R.id.layoutOrderRadar)
        private val action = itemView.findViewById<com.google.android.material.button.MaterialButton>(
            R.id.btnOrderAction
        )

        fun bind(order: ApiOrder) {
            stopPulse()
            code.text = order.code
            customer.text = listOfNotNull(order.customerName, order.customerEmail)
                .joinToString(" · ")
                .let { if (isAdmin && it.isNotBlank()) "Cliente: $it" else "" }
            customer.visibility = if (isAdmin && customer.text.isNotBlank()) View.VISIBLE else View.GONE
            productNames.text = order.items.joinToString(" · ") { item ->
                if (item.quantity > 1) "${item.name} ×${item.quantity}" else item.name
            }
            status.text = order.statusLabel
            status.setTextColor(
                itemView.context.getColor(
                    when (order.status) {
                        "pago_rechazado", "cancelado" -> R.color.danger_rose
                        "pago_confirmado", "entregado" -> R.color.admin_emerald
                        else -> R.color.brand_cyan
                    }
                )
            )
            total.text = String.format(Locale.US, "Total  S/ %.2f", order.total)
            action.text = if (isAdmin && order.status == "pago_pendiente") {
                "Revisar voucher"
            } else {
                "Ver pedido"
            }
            action.setOnClickListener { onOrderClick(order) }
            itemView.setOnClickListener { onOrderClick(order) }
            renderRadar(order)
        }

        fun stopPulse() {
            stopRadar(radar)
        }

        private fun renderRadar(order: ApiOrder) {
            radar.removeAllViews()
            val activeIndex = when (order.status) {
                "pago_confirmado" -> 1
                "preparando" -> 2
                "en_camino" -> 3
                "en_reparto" -> 4
                "entregado" -> 5
                "pago_rechazado" -> -1
                "cancelado" -> -1
                else -> 0
            }
            val labels = listOf("Pago", "Confirmado", "Preparando", "En camino", "En reparto", "Entregado")
            labels.forEachIndexed { index, label ->
                val stage = LinearLayout(itemView.context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(
                        54.dp.toInt(),
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                }
                val marker = FrameLayout(itemView.context).apply {
                    layoutParams = LinearLayout.LayoutParams(26.dp.toInt(), 26.dp.toInt())
                }
                val active = index == activeIndex
                val color = when {
                    active -> itemView.context.getColor(
                        if (isAdmin) R.color.admin_emerald else R.color.brand_cyan
                    )
                    index < activeIndex -> itemView.context.getColor(R.color.success)
                    else -> itemView.context.getColor(R.color.text_secondary)
                }
                val pulse = View(itemView.context).apply {
                    background = circle(color)
                    layoutParams = FrameLayout.LayoutParams(
                        22.dp.toInt(),
                        22.dp.toInt(),
                        Gravity.CENTER
                    )
                }
                val dot = View(itemView.context).apply {
                    background = circle(color)
                    layoutParams = FrameLayout.LayoutParams(
                        12.dp.toInt(),
                        12.dp.toInt(),
                        Gravity.CENTER
                    )
                }
                marker.addView(pulse)
                marker.addView(dot)
                stage.addView(marker)
                stage.addView(TextView(itemView.context).apply {
                    text = label
                    gravity = Gravity.CENTER
                    setTextColor(itemView.context.getColor(R.color.brand_text_secondary))
                    textSize = 9f
                    maxLines = 1
                })
                radar.addView(stage)
                if (active && order.status != "entregado" && order.status != "cancelado") {
                    pulse.startPulse()
                }
            }
        }

        private fun circle(color: Int) = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
        }

        private fun prettyStatus(value: String): String = when (value) {
            "pago_pendiente" -> "Pago pendiente"
            "pago_confirmado" -> "Pago confirmado"
            "pago_rechazado" -> "Pago rechazado"
            "preparando" -> "Preparando"
            "en_camino" -> "En camino"
            "en_reparto" -> "En reparto"
            "entregado" -> "Entregado"
            else -> value.replace('_', ' ').replaceFirstChar { it.uppercase() }
        }
    }

    private companion object {
        fun stopRadar(radar: View) {
            if (radar is ViewGroup) {
                for (index in 0 until radar.childCount) {
                    val child = radar.getChildAt(index)
                    if (child is ViewGroup) {
                        for (nestedIndex in 0 until child.childCount) {
                            val nested = child.getChildAt(nestedIndex)
                            if (nested is ViewGroup) {
                                for (pulseIndex in 0 until nested.childCount) {
                                    nested.getChildAt(pulseIndex).stopPulse()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
