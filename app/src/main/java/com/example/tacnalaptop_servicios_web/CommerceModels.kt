package com.example.tacnalaptop_servicios_web

import org.json.JSONArray
import org.json.JSONObject

data class OrderItem(
    val productId: String,
    val name: String,
    val imageUrl: String?,
    val quantity: Int,
    val unitPrice: Double,
    val subtotal: Double
) {
    companion object {
        fun fromJson(json: JSONObject): OrderItem? {
            val id = json.valueString("id_producto") ?: return null
            return OrderItem(
                productId = id,
                name = json.valueString("nombre").orEmpty(),
                imageUrl = json.valueString("imagen"),
                quantity = json.optInt("cantidad", 0),
                unitPrice = json.optDouble("precio_unitario", 0.0),
                subtotal = json.optDouble("subtotal", 0.0)
            )
        }
    }
}

data class ApiOrder(
    val id: String,
    val code: String,
    val status: String,
    val statusLabel: String,
    val total: Double,
    val paymentMethod: String?,
    val voucherUrl: String?,
    val rejectionReason: String?,
    val createdAt: String?,
    val updatedAt: String?,
    val customerName: String?,
    val customerEmail: String?,
    val items: List<OrderItem>
) {
    companion object {
        fun fromJson(json: JSONObject): ApiOrder? {
            val id = json.valueString("id") ?: return null
            val status = json.valueString("estado").orEmpty()
            val customer = json.optJSONObject("cliente")
            return ApiOrder(
                id = id,
                code = json.valueString("codigo").orEmpty(),
                status = status,
                statusLabel = json.valueString("estado_label") ?: status.humanized(),
                total = json.optDouble("total", 0.0),
                paymentMethod = json.valueString("metodo_pago"),
                voucherUrl = json.valueString("voucher_url"),
                rejectionReason = json.valueString("motivo_rechazo"),
                createdAt = json.valueString("creado_en"),
                updatedAt = json.valueString("actualizado_en"),
                customerName = customer?.valueString("nombre"),
                customerEmail = customer?.valueString("email"),
                items = json.optJSONArray("items").parseItems()
            )
        }
    }
}

data class ApiNotification(
    val id: String,
    val type: String,
    val title: String,
    val message: String,
    val referenceId: String?,
    val isRead: Boolean,
    val createdAt: String?
) {
    companion object {
        fun fromJson(json: JSONObject): ApiNotification? {
            val id = json.valueString("id") ?: return null
            return ApiNotification(
                id = id,
                type = json.valueString("tipo").orEmpty(),
                title = json.valueString("titulo").orEmpty(),
                message = json.valueString("mensaje").orEmpty(),
                referenceId = json.valueString("id_referencia"),
                isRead = json.optBoolean("leida", false),
                createdAt = json.valueString("creado_en")
            )
        }
    }
}

object OrderStatusContract {
    val adminOptions = listOf(
        "pago_pendiente",
        "pago_rechazado",
        "pago_confirmado",
        "preparando",
        "en_camino",
        "en_reparto",
        "entregado",
        "cancelado"
    )
}

object MobileApiRoutes {
    const val ME = "me"
    const val ORDERS = "pedidos"
    const val ADMIN_ORDERS = "admin/pedidos"
    const val ADMIN_PENDING_PAYMENTS = "admin/pedidos/pendientes-pago"
    const val NOTIFICATIONS = "notificaciones"
    const val NOTIFICATION_COUNT = "notificaciones/conteo"
    const val MARK_ALL_NOTIFICATIONS_READ = "notificaciones/leer-todas"

    fun order(id: String): String = "pedidos/$id"
    fun orderStatus(id: String): String = "pedidos/$id/estado"
    fun cancelOrder(id: String): String = "pedidos/$id/cancelar"
    fun orderVoucher(id: String): String = "pedidos/$id/voucher"
    fun adminOrder(id: String): String = "admin/pedidos/$id"
    fun confirmPayment(id: String): String = "admin/pedidos/$id/confirmar-pago"
    fun rejectPayment(id: String): String = "admin/pedidos/$id/rechazar-pago"
    fun adminOrderStatus(id: String): String = "admin/pedidos/$id/estado"
    fun notificationRead(id: String): String = "notificaciones/$id/leer"
}

fun SessionManager.authorizationHeaders(): MutableMap<String, String> = hashMapOf(
    "Authorization" to "Bearer ${getToken().orEmpty()}",
    "Content-Type" to "application/json",
    "Accept" to "application/json"
)

fun JSONObject.dataObject(): JSONObject? = optJSONObject("data")

fun JSONObject.dataArray(): JSONArray? = optJSONArray("data")

fun JSONObject.apiMessage(): String? =
    optJSONObject("error")?.valueString("message")

fun JSONObject.valueString(key: String): String? {
    if (!has(key) || isNull(key)) return null
    return opt(key)?.toString()?.takeIf { it.isNotBlank() && it != "null" }
}

fun com.android.volley.VolleyError.isNotFound(): Boolean =
    networkResponse?.statusCode == 404

private fun JSONArray?.parseItems(): List<OrderItem> {
    if (this == null) return emptyList()
    return buildList {
        for (index in 0 until length()) {
            optJSONObject(index)?.let(OrderItem::fromJson)?.let(::add)
        }
    }
}

private fun String.humanized(): String =
    replace('_', ' ').replaceFirstChar { it.uppercase() }
