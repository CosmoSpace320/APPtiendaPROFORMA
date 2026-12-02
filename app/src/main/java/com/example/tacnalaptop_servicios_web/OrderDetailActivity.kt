package com.example.tacnalaptop_servicios_web

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.View
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.android.volley.Request
import com.android.volley.RequestQueue
import com.android.volley.toolbox.ImageRequest
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.Volley
import com.example.tacnalaptop_servicios_web.ui.applyBrandSystemBars
import com.example.tacnalaptop_servicios_web.ui.motion.Haptic
import com.example.tacnalaptop_servicios_web.ui.motion.formatPrice
import com.example.tacnalaptop_servicios_web.ui.motion.haptic
import com.example.tacnalaptop_servicios_web.ui.motion.pressScale
import org.json.JSONObject
import java.io.IOException

class OrderDetailActivity : AppCompatActivity() {
    private lateinit var session: SessionManager
    private lateinit var queue: RequestQueue
    private lateinit var orderId: String
    private lateinit var errorText: TextView
    private var order: ApiOrder? = null
    private var isLoadingInitialOrder = true

    private val imagePicker =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) uploadVoucher(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = SessionManager(this)
        if (!session.isLoggedIn() || (!session.isCustomer() && !session.isAdmin())) {
            finish()
            return
        }
        orderId = intent.getStringExtra(EXTRA_ORDER_ID).orEmpty()
        if (orderId.isBlank()) {
            finish()
            return
        }
        queue = Volley.newRequestQueue(applicationContext)
        setContentView(R.layout.activity_order_detail)
        applyBrandSystemBars()
        errorText = findViewById(R.id.tvOrderDetailError)

        listOf(
            R.id.btnOrderDetailBack,
            R.id.btnResubmitVoucher,
            R.id.btnCancelOrder,
            R.id.btnUpdateOrderState,
            R.id.btnRetryOrderDetail
        ).forEach { findViewById<View>(it).pressScale() }
        findViewById<View>(R.id.btnOrderDetailBack).setOnClickListener { finish() }
        findViewById<View>(R.id.btnResubmitVoucher).setOnClickListener {
            imagePicker.launch("image/*")
        }
        findViewById<View>(R.id.btnCancelOrder).setOnClickListener { cancelOrder() }
        findViewById<View>(R.id.btnRetryOrderDetail).setOnClickListener { loadOrder() }
        findViewById<View>(R.id.btnUpdateOrderState).setOnClickListener { updateAdminState() }
    }

    override fun onResume() {
        super.onResume()
        if (::queue.isInitialized) {
            if (isLoadingInitialOrder) loadOrder() else refreshOrderStatus()
        }
    }

    private fun loadOrder() {
        isLoadingInitialOrder = true
        errorText.visibility = View.GONE
        val path = if (session.isAdmin()) {
            MobileApiRoutes.adminOrder(orderId)
        } else {
            MobileApiRoutes.order(orderId)
        }
        val request = object : JsonObjectRequest(
            Request.Method.GET,
            ApiConfig.BASE_URL + path,
            null,
            { response ->
                val current = response.dataObject()?.let(ApiOrder::fromJson)
                if (response.optString("status") != "success" || current == null) {
                    showError(response.apiMessage() ?: "No se pudo cargar el pedido.")
                } else {
                    order = current
                    isLoadingInitialOrder = false
                    renderOrder(current)
                    if (!session.isAdmin()) refreshOrderStatus()
                }
            },
            { error ->
                if (ApiErrorParser.isUnauthorized(error)) expireSession()
                else if (error.isNotFound()) showError("No se encontró este pedido.")
                else showError(ApiErrorParser.message(error))
            }
        ) {
            override fun getHeaders(): MutableMap<String, String> = session.authorizationHeaders()
        }
        queue.add(request)
    }

    private fun refreshOrderStatus() {
        if (session.isAdmin()) return
        val request = object : JsonObjectRequest(
            Request.Method.GET,
            ApiConfig.BASE_URL + MobileApiRoutes.orderStatus(orderId),
            null,
            { response ->
                val statusData = response.dataObject()
                val status = statusData?.valueString("estado")
                if (response.optString("status") == "success" && status != null) {
                    order = order?.copy(
                        status = status,
                        statusLabel = statusData.valueString("estado_label") ?: status.humanStatus()
                    )
                    order?.let(::renderOrder)
                } else {
                    showError(response.apiMessage() ?: "No se pudo actualizar el estado del pedido.")
                }
            },
            { error ->
                if (ApiErrorParser.isUnauthorized(error)) expireSession()
                else if (!error.isNotFound()) showError(ApiErrorParser.message(error))
            }
        ) {
            override fun getHeaders(): MutableMap<String, String> = session.authorizationHeaders()
        }
        queue.add(request)
    }

    private fun renderOrder(current: ApiOrder) {
        findViewById<TextView>(R.id.tvOrderDetailCode).text = current.code
        findViewById<TextView>(R.id.tvOrderDetailStatus).text = current.statusLabel
        findViewById<View>(R.id.ivOrderPaymentConfirmed).visibility =
            if (current.status in setOf(
                    "pago_confirmado",
                    "preparando",
                    "en_camino",
                    "en_reparto",
                    "entregado"
                )
            ) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.tvOrderDetailCreated).text =
            current.createdAt?.let { "Creado: $it" }.orEmpty()
        findViewById<TextView>(R.id.tvOrderDetailProducts).text =
            current.items.joinToString("\n") { item ->
                "${item.quantity} × ${item.name} — ${formatPrice(item.subtotal)}"
            }
        findViewById<TextView>(R.id.tvOrderDetailTotal).text = "Total  ${formatPrice(current.total)}"
        findViewById<TextView>(R.id.tvOrderRejectionReason).apply {
            text = current.rejectionReason?.let { "Observación: $it" }.orEmpty()
            visibility = if (current.rejectionReason.isNullOrBlank()) View.GONE else View.VISIBLE
        }
        findViewById<View>(R.id.btnResubmitVoucher).visibility =
            if (!session.isAdmin() && current.status == "pago_rechazado") View.VISIBLE else View.GONE
        findViewById<View>(R.id.btnCancelOrder).visibility =
            if (!session.isAdmin() && current.status == "pago_pendiente") View.VISIBLE else View.GONE
        findViewById<View>(R.id.layoutAdminOrderState).visibility =
            if (session.isAdmin()) View.VISIBLE else View.GONE
        if (session.isAdmin()) configureAdminStates(current.status)
        if (current.voucherUrl.isNullOrBlank()) {
            findViewById<ImageView>(R.id.ivOrderVoucher).visibility = View.GONE
        } else {
            loadVoucherImage()
        }
    }

    private fun configureAdminStates(currentStatus: String) {
        val states = OrderStatusContract.adminOptions
        val spinner = findViewById<Spinner>(R.id.spAdminOrderState)
        spinner.adapter = ArrayAdapter(
            this,
            R.layout.spinner_item,
            states.map { it.replace('_', ' ').replaceFirstChar { character -> character.uppercase() } }
        ).also { it.setDropDownViewResource(R.layout.spinner_dropdown_item) }
        spinner.setSelection(states.indexOf(currentStatus).coerceAtLeast(0))
        spinner.tag = states
    }

    private fun updateAdminState() {
        val spinner = findViewById<Spinner>(R.id.spAdminOrderState)
        val states = spinner.tag as? List<*> ?: return
        val state = states.getOrNull(spinner.selectedItemPosition) as? String ?: return
        val request = object : JsonObjectRequest(
            Request.Method.POST,
            ApiConfig.BASE_URL + MobileApiRoutes.adminOrderStatus(orderId),
            JSONObject().put("estado", state),
            { response ->
                if (response.optString("status") == "success") {
                    Toast.makeText(this, "Estado actualizado", Toast.LENGTH_SHORT).show()
                    loadOrder()
                } else {
                    showError(response.apiMessage() ?: "No se pudo actualizar el estado.")
                }
            },
            { error ->
                when {
                    ApiErrorParser.isUnauthorized(error) -> expireSession()
                    error.isNotFound() -> showError("La actualización del estado aún no está disponible.")
                    else -> showError(ApiErrorParser.message(error))
                }
            }
        ) {
            override fun getHeaders(): MutableMap<String, String> = session.authorizationHeaders()
        }
        queue.add(request)
    }

    private fun cancelOrder() {
        val request = object : JsonObjectRequest(
            Request.Method.POST,
            ApiConfig.BASE_URL + MobileApiRoutes.cancelOrder(orderId),
            JSONObject(),
            { response ->
                if (response.optString("status") == "success") {
                    findViewById<View>(R.id.btnCancelOrder).haptic(Haptic.LIGHT)
                    Toast.makeText(this, "Pedido cancelado", Toast.LENGTH_SHORT).show()
                    loadOrder()
                } else {
                    showError(response.apiMessage() ?: "No se pudo cancelar el pedido.")
                }
            },
            { error ->
                when {
                    ApiErrorParser.isUnauthorized(error) -> expireSession()
                    error.isNotFound() -> showError("La cancelación de pedidos aún no está disponible.")
                    else -> showError(ApiErrorParser.message(error))
                }
            }
        ) {
            override fun getHeaders(): MutableMap<String, String> = session.authorizationHeaders()
        }
        queue.add(request)
    }

    private fun uploadVoucher(uri: Uri) {
        val mimeType = contentResolver.getType(uri)
        if (mimeType == null || !mimeType.startsWith("image/")) {
            showError("No se pudo reconocer el formato de la imagen.")
            return
        }
        val bytes = try {
            contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IOException("No se pudo abrir la imagen seleccionada.")
        } catch (error: IOException) {
            showError("No se pudo leer la imagen: ${error.message.orEmpty()}")
            return
        } catch (_: SecurityException) {
            showError("No se pudo acceder a la imagen seleccionada.")
            return
        }
        if (bytes.size > MAX_IMAGE_SIZE_BYTES) {
            showError("La imagen debe pesar menos de 10 MB.")
            return
        }
        val request = MultipartJsonRequest(
            url = ApiConfig.BASE_URL + MobileApiRoutes.orderVoucher(orderId),
            fields = emptyMap(),
            fileField = "imagen",
            fileName = getDisplayName(uri),
            mimeType = mimeType,
            fileBytes = bytes,
            headers = hashMapOf(
                "Authorization" to "Bearer ${session.getToken().orEmpty()}",
                "Accept" to "application/json"
            ),
            listener = { response ->
                if (response.optString("status") == "success") {
                    Toast.makeText(this, "Comprobante enviado", Toast.LENGTH_SHORT).show()
                    loadOrder()
                } else {
                    showError(response.apiMessage() ?: "No se pudo enviar el comprobante.")
                }
            },
            errorListener = { error ->
                when {
                    ApiErrorParser.isUnauthorized(error) -> expireSession()
                    error.isNotFound() -> showError("El envío de vouchers aún no está disponible.")
                    else -> showError(ApiErrorParser.message(error))
                }
            }
        )
        queue.add(request)
    }

    private fun loadVoucherImage() {
        val image = findViewById<ImageView>(R.id.ivOrderVoucher)
        val request = object : ImageRequest(
            ApiConfig.BASE_URL + MobileApiRoutes.orderVoucher(orderId),
            { bitmap ->
                image.setImageBitmap(bitmap)
                image.visibility = View.VISIBLE
            },
            0,
            0,
            ImageView.ScaleType.FIT_CENTER,
            Bitmap.Config.ARGB_8888,
            { error ->
                if (ApiErrorParser.isUnauthorized(error)) expireSession()
                else if (!error.isNotFound()) showError(ApiErrorParser.message(error))
            }
        ) {
            override fun getHeaders(): MutableMap<String, String> = hashMapOf(
                "Authorization" to "Bearer ${session.getToken().orEmpty()}",
                "Accept" to "image/*"
            )
        }
        queue.add(request)
    }

    private fun getDisplayName(uri: Uri): String {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) return cursor.getString(index)
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "voucher"
    }

    private fun showError(message: String) {
        errorText.text = message
        errorText.visibility = View.VISIBLE
        findViewById<View>(R.id.btnRetryOrderDetail).visibility = View.VISIBLE
    }

    private fun expireSession() {
        session.clearSession()
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }

    private fun String.humanStatus(): String =
        replace('_', ' ').replaceFirstChar { it.uppercase() }

    companion object {
        const val EXTRA_ORDER_ID = "order_id"
        private const val MAX_IMAGE_SIZE_BYTES = 10 * 1024 * 1024
    }
}
