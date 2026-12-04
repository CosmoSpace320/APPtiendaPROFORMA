package com.example.tacnalaptop_servicios_web

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.android.volley.Request
import com.android.volley.RequestQueue
import com.android.volley.toolbox.ImageLoader
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.Volley
import com.example.tacnalaptop_servicios_web.ui.applyBrandSystemBars
import com.example.tacnalaptop_servicios_web.ui.components.LiquidNavigator
import com.example.tacnalaptop_servicios_web.ui.motion.pressScale
import com.example.tacnalaptop_servicios_web.ui.showcase.installAmbientGlassBackdrop
import org.json.JSONObject

class UserPanelActivity : AppCompatActivity() {
    private lateinit var session: SessionManager
    private lateinit var queue: RequestQueue
    private lateinit var imageLoader: ImageLoader
    private lateinit var avatar: ImageView
    private lateinit var avatarFallback: TextView
    private lateinit var name: TextView
    private lateinit var email: TextView
    private lateinit var status: TextView
    private lateinit var phone: EditText
    private lateinit var address: EditText

    private val avatarPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) saveSelectedAvatar(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = SessionManager(this)
        if (!session.isCustomer()) {
            finish()
            return
        }

        setContentView(R.layout.activity_user_panel)
        installAmbientGlassBackdrop()
        applyBrandSystemBars()
        queue = Volley.newRequestQueue(applicationContext)
        imageLoader = ImageLoader(queue, object : ImageLoader.ImageCache {
            private val cache = android.util.LruCache<String, Bitmap>(12)

            override fun getBitmap(url: String): Bitmap? = cache.get(url)

            override fun putBitmap(url: String, bitmap: Bitmap) {
                cache.put(url, bitmap)
            }
        })
        avatar = findViewById(R.id.ivUserAvatar)
        avatarFallback = findViewById(R.id.tvUserAvatarFallback)
        name = findViewById(R.id.tvUserPanelName)
        email = findViewById(R.id.tvUserPanelEmail)
        status = findViewById(R.id.tvUserPanelStatus)
        phone = findViewById(R.id.etUserPhone)
        address = findViewById(R.id.etUserAddress)

        setPanelIcon(R.id.btnChangeUserAvatar, R.drawable.icon_3d_perfil)
        setPanelIcon(R.id.btnUserOrders, R.drawable.icon_3d_pedidos)
        setPanelIcon(R.id.btnUserBuildPc, R.drawable.icon_3d_armar_pc)
        name.text = session.getUsername().orEmpty().ifBlank { "Cliente" }
        email.text = session.getEmail().orEmpty()
        phone.setText(session.getPhone())
        address.setText(session.getDeliveryAddress())
        displayAvatar(session.getAvatarUrl())

        findViewById<View>(R.id.btnUserPanelBack).apply {
            pressScale()
            setOnClickListener { finish() }
        }
        findViewById<View>(R.id.btnChangeUserAvatar).apply {
            pressScale()
            setOnClickListener { avatarPicker.launch(arrayOf("image/*")) }
        }
        findViewById<View>(R.id.btnSaveUserProfile).apply {
            pressScale()
            setOnClickListener {
                session.saveLocalProfile(
                    phone.text.toString().trim(),
                    address.text.toString().trim()
                )
                status.text = "Datos guardados en este dispositivo."
            }
        }
        findViewById<View>(R.id.btnUserOrders).apply {
            pressScale()
            setOnClickListener { startActivity(Intent(this@UserPanelActivity, MyOrdersActivity::class.java)) }
        }
        findViewById<View>(R.id.btnUserBuildPc).apply {
            pressScale()
            setOnClickListener {
                LiquidNavigator.navigate(
                    this@UserPanelActivity,
                    Intent(this@UserPanelActivity, BuildPcActivity::class.java),
                    getString(R.string.liquid_loading_build_pc),
                    minDurationMs = 2_500L,
                    waitForManualReady = true
                )
            }
        }
        findViewById<View>(R.id.btnUserLogout).apply {
            pressScale()
            setOnClickListener { confirmLogout() }
        }
        loadProfile()
    }

    private fun loadProfile() {
        val request = object : JsonObjectRequest(
            Request.Method.GET,
            ApiConfig.BASE_URL + MobileApiRoutes.ME,
            null,
            { response ->
                val user = response.dataObject()
                if (response.optString("status") != "success" || user == null) {
                    status.text = response.apiMessage() ?: "No se pudieron actualizar los datos de cuenta."
                } else {
                    name.text = user.valueString("username") ?: session.getUsername().orEmpty()
                    email.text = user.valueString("email") ?: session.getEmail().orEmpty()
                    val avatarUrl = user.valueString("avatarUrl")
                        ?: user.valueString("avatar_url")
                    if (!avatarUrl.isNullOrBlank()) session.saveAvatarUrl(avatarUrl)
                    displayAvatar(session.getAvatarUrl())
                }
            },
            { error ->
                if (ApiErrorParser.isUnauthorized(error)) {
                    session.clearSession()
                    startActivity(Intent(this, LoginActivity::class.java))
                    finish()
                } else if (error.isNotFound()) {
                    status.text = "El perfil remoto aún no está disponible; puedes editar tus datos locales."
                } else {
                    status.text = ApiErrorParser.message(error)
                }
            }
        ) {
            override fun getHeaders(): MutableMap<String, String> = session.authorizationHeaders()
        }
        queue.add(request)
    }

    private fun saveSelectedAvatar(uri: Uri) {
        try {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
            status.text = "No se pudo conservar el permiso para esta imagen."
            return
        }
        session.saveAvatarUrl(uri.toString())
        displayAvatar(uri.toString())
        status.text = "Foto guardada en este dispositivo. La sincronización con el servidor estará disponible cuando exista el endpoint."
        // TODO backend: enviar la imagen con multipart a POST /me/avatar cuando el contrato esté disponible.
    }

    private fun displayAvatar(value: String?) {
        val username = session.getUsername().orEmpty()
        avatarFallback.text = username.firstOrNull()?.uppercase() ?: "U"
        avatar.visibility = View.GONE
        avatarFallback.visibility = View.VISIBLE
        val avatarUrl = value?.trim().orEmpty()
        if (avatarUrl.isBlank()) return

        if (avatarUrl.startsWith("content://")) {
            try {
                avatar.setImageURI(Uri.parse(avatarUrl))
                if (avatar.drawable != null) {
                    avatar.visibility = View.VISIBLE
                    avatarFallback.visibility = View.GONE
                }
            } catch (_: SecurityException) {
                status.text = "No se pudo abrir la foto guardada."
            }
            return
        }
        val uri = Uri.parse(avatarUrl)
        if ((uri.scheme != "https" && uri.scheme != "http") || uri.host.isNullOrBlank()) return
        imageLoader.get(
            avatarUrl,
            object : ImageLoader.ImageListener {
                override fun onResponse(
                    response: ImageLoader.ImageContainer?,
                    isImmediate: Boolean
                ) {
                    val bitmap = response?.bitmap
                    if (bitmap == null) {
                        status.text = "No se pudo cargar la foto de perfil; se muestran tus iniciales."
                    } else {
                        avatar.setImageBitmap(bitmap)
                        avatar.visibility = View.VISIBLE
                        avatarFallback.visibility = View.GONE
                    }
                }

                override fun onErrorResponse(error: com.android.volley.VolleyError?) {
                    status.text = "No se pudo cargar la foto de perfil; se muestran tus iniciales."
                }
            },
            240,
            240
        )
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

    private fun confirmLogout() {
        AlertDialog.Builder(this)
            .setTitle("Cerrar sesión")
            .setMessage("¿Quieres cerrar tu sesión?")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Cerrar sesión") { _, _ -> logout() }
            .show()
    }

    private fun logout() {
        val request = object : JsonObjectRequest(
            Request.Method.POST,
            ApiConfig.BASE_URL + ApiConfig.LOGOUT,
            JSONObject(),
            {
                session.clearSession()
                finish()
            },
            { error ->
                if (ApiErrorParser.isUnauthorized(error)) {
                    session.clearSession()
                    finish()
                } else {
                    status.text = ApiErrorParser.message(error)
                }
            }
        ) {
            override fun getHeaders(): MutableMap<String, String> = session.authorizationHeaders()
        }
        queue.add(request)
    }
}
