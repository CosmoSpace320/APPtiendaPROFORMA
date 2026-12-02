package com.example.tacnalaptop_servicios_web

import android.app.Dialog
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.transition.AutoTransition
import android.transition.TransitionManager
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.android.volley.Request
import com.android.volley.RequestQueue
import com.android.volley.toolbox.ImageRequest
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.Volley
import com.example.tacnalaptop_servicios_web.ui.applyBrandSystemBars
import com.example.tacnalaptop_servicios_web.ui.motion.Haptic
import com.example.tacnalaptop_servicios_web.ui.motion.Motion
import com.example.tacnalaptop_servicios_web.ui.motion.animationsEnabled
import com.example.tacnalaptop_servicios_web.ui.motion.formatPrice
import com.example.tacnalaptop_servicios_web.ui.motion.haptic
import com.example.tacnalaptop_servicios_web.ui.motion.pressScale
import org.json.JSONObject

class AdminVoucherReviewActivity : AppCompatActivity() {
    private lateinit var session: SessionManager
    private lateinit var queue: RequestQueue
    private lateinit var content: View
    private lateinit var emptyState: View
    private lateinit var emptyText: TextView
    private lateinit var orderId: String
    private var order: ApiOrder? = null
    private var voucherBitmap: Bitmap? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = SessionManager(this)
        if (!session.isAdmin()) {
            finish()
            return
        }
        orderId = intent.getStringExtra(EXTRA_ORDER_ID).orEmpty()
        if (orderId.isBlank()) {
            finish()
            return
        }
        queue = Volley.newRequestQueue(applicationContext)
        setContentView(R.layout.activity_admin_voucher_review)
        applyBrandSystemBars()
        content = findViewById(R.id.voucherContent)
        emptyState = findViewById(R.id.voucherEmptyState)
        emptyText = findViewById(R.id.tvVoucherEmpty)

        listOf(
            R.id.btnVoucherClose,
            R.id.btnConfirmPayment,
            R.id.btnRejectPayment,
            R.id.btnRetryVoucherReview
        )
            .forEach { findViewById<View>(it).pressScale() }
        findViewById<View>(R.id.btnVoucherClose).setOnClickListener { finish() }
        findViewById<View>(R.id.btnRetryVoucherReview).setOnClickListener { loadOrder() }
        findViewById<View>(R.id.ivVoucherReview).setOnClickListener { showVoucherFullscreen() }
        findViewById<View>(R.id.btnConfirmPayment).setOnClickListener {
            it.haptic(Haptic.SUCCESS)
            submitDecision(
                MobileApiRoutes.confirmPayment(orderId),
                JSONObject(),
                "Pago confirmado"
            )
        }
        findViewById<View>(R.id.btnRejectPayment).setOnClickListener { showRejectSheet() }
        loadOrder()
    }

    private fun loadOrder() {
        findViewById<View>(R.id.btnRetryVoucherReview).isEnabled = false
        val request = object : JsonObjectRequest(
            Request.Method.GET,
            ApiConfig.BASE_URL + MobileApiRoutes.adminOrder(orderId),
            null,
            { response ->
                val data = response.dataObject()
                val current = data?.let(ApiOrder::fromJson)
                if (response.optString("status") != "success" || current == null) {
                    showEmpty(response.apiMessage() ?: "No se pudo cargar el voucher.")
                } else if (current.status != "pago_pendiente") {
                    showEmpty("No hay vouchers pendientes por revisar")
                } else {
                    order = current
                    bindOrder(current)
                    loadVoucher()
                }
            },
            { error ->
                when {
                    ApiErrorParser.isUnauthorized(error) -> expireSession()
                    error.isNotFound() -> showEmpty("No hay vouchers pendientes por revisar")
                    else -> showEmpty(ApiErrorParser.message(error))
                }
            }
        ) {
            override fun getHeaders(): MutableMap<String, String> = session.authorizationHeaders()
        }
        queue.add(request)
    }

    private fun bindOrder(current: ApiOrder) {
        findViewById<TextView>(R.id.tvVoucherOrderCode).text = current.code
        findViewById<TextView>(R.id.tvVoucherCustomer).text =
            listOfNotNull(current.customerName, current.customerEmail).joinToString(" · ")
        findViewById<TextView>(R.id.tvVoucherProducts).text =
            current.items.joinToString("\n") { "${it.quantity} × ${it.name}" }
        findViewById<TextView>(R.id.tvVoucherTotal).text = "Total  ${formatPrice(current.total)}"
        content.visibility = View.VISIBLE
        emptyState.visibility = View.GONE
    }

    private fun loadVoucher() {
        val imageView = findViewById<ImageView>(R.id.ivVoucherReview)
        val request = object : ImageRequest(
            ApiConfig.BASE_URL + MobileApiRoutes.orderVoucher(orderId),
            { bitmap ->
                voucherBitmap = bitmap
                imageView.setImageBitmap(bitmap)
            },
            0,
            0,
            ImageView.ScaleType.FIT_CENTER,
            Bitmap.Config.ARGB_8888,
            { error ->
                when {
                    ApiErrorParser.isUnauthorized(error) -> expireSession()
                    error.isNotFound() -> showEmpty("No hay vouchers pendientes por revisar")
                    else -> showEmpty(ApiErrorParser.message(error))
                }
            }
        ) {
            override fun getHeaders(): MutableMap<String, String> = hashMapOf(
                "Authorization" to "Bearer ${session.getToken().orEmpty()}",
                "Accept" to "image/*"
            )
        }
        queue.add(request)
    }

    private fun submitDecision(path: String, body: JSONObject, successMessage: String) {
        val request = object : JsonObjectRequest(
            Request.Method.POST,
            ApiConfig.BASE_URL + path,
            body,
            { response ->
                if (response.optString("status") == "success") {
                    Toast.makeText(this, successMessage, Toast.LENGTH_SHORT).show()
                    finish()
                } else {
                    showEmpty(response.apiMessage() ?: "No se pudo actualizar el pedido.")
                }
            },
            { error ->
                when {
                    ApiErrorParser.isUnauthorized(error) -> expireSession()
                    error.isNotFound() -> showEmpty("No hay vouchers pendientes por revisar")
                    else -> showEmpty(ApiErrorParser.message(error))
                }
            }
        ) {
            override fun getHeaders(): MutableMap<String, String> = session.authorizationHeaders()
        }
        queue.add(request)
    }

    private fun showRejectSheet() {
        val dialog = com.google.android.material.bottomsheet.BottomSheetDialog(this)
        val sheet = layoutInflater.inflate(R.layout.sheet_reject_reason, null) as ViewGroup
        val reasons = sheet.findViewById<RadioGroup>(R.id.rgRejectReasons)
        val otherInput = sheet.findViewById<EditText>(R.id.etOtherReason)
        val errorText = sheet.findViewById<TextView>(R.id.tvRejectError)
        reasons.setOnCheckedChangeListener { _, checkedId ->
            val shouldShowOther = checkedId == R.id.reasonOther
            if (otherInput.visibility != if (shouldShowOther) View.VISIBLE else View.GONE) {
                if (animationsEnabled()) {
                    TransitionManager.beginDelayedTransition(
                        sheet,
                        AutoTransition().apply {
                            duration = Motion.SMALL_MS
                            interpolator = Motion.EaseOut
                        }
                    )
                }
                otherInput.visibility = if (shouldShowOther) View.VISIBLE else View.GONE
            }
            errorText.visibility = View.GONE
        }
        sheet.findViewById<View>(R.id.btnSubmitRejection).apply {
            pressScale()
            setOnClickListener {
                val reason = when (reasons.checkedRadioButtonId) {
                    R.id.reasonIncomplete -> "Monto incompleto / falta saldo"
                    R.id.reasonUnreadable -> "Captura ilegible o comprobante no válido"
                    R.id.reasonNotReflected -> "Operación no reflejada en Yape"
                    R.id.reasonOutOfStock -> "Sin stock disponible"
                    R.id.reasonOther -> otherInput.text.toString().trim()
                    else -> ""
                }
                if (reason.isBlank()) {
                    errorText.text = "Selecciona un motivo e ingresa el detalle si elegiste Otro."
                    errorText.visibility = View.VISIBLE
                    return@setOnClickListener
                }
                haptic(Haptic.ERROR)
                submitDecision(
                    MobileApiRoutes.rejectPayment(orderId),
                    JSONObject().put("motivo", reason),
                    "Pedido observado"
                )
                dialog.dismiss()
            }
        }
        dialog.setContentView(sheet)
        dialog.show()
    }

    private fun showVoucherFullscreen() {
        val bitmap = voucherBitmap ?: return
        val dialog = Dialog(this).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setContentView(ImageView(this@AdminVoucherReviewActivity).apply {
                setBackgroundColor(Color.BLACK)
                scaleType = ImageView.ScaleType.FIT_CENTER
                setImageBitmap(bitmap)
                setOnClickListener { dismiss() }
            })
        }
        dialog.show()
        dialog.window?.setBackgroundDrawableResource(android.R.color.black)
        dialog.window?.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT
        )
    }

    private fun showEmpty(message: String) {
        content.visibility = View.GONE
        emptyText.text = message
        emptyState.visibility = View.VISIBLE
        findViewById<View>(R.id.btnRetryVoucherReview).isEnabled = true
    }

    private fun expireSession() {
        session.clearSession()
        startActivity(android.content.Intent(this, LoginActivity::class.java))
        finish()
    }

    companion object {
        const val EXTRA_ORDER_ID = "order_id"
    }
}
