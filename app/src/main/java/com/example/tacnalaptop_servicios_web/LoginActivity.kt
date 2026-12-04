package com.example.tacnalaptop_servicios_web

import android.os.Bundle
import android.content.Intent
import android.view.View
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.tacnalaptop_servicios_web.ui.applyBrandSystemBars
import com.example.tacnalaptop_servicios_web.ui.components.LiquidNavigator
import com.example.tacnalaptop_servicios_web.ui.motion.Haptic
import com.example.tacnalaptop_servicios_web.ui.motion.LiquidWaveView
import com.example.tacnalaptop_servicios_web.ui.motion.haptic
import com.example.tacnalaptop_servicios_web.ui.motion.pressScale
import com.example.tacnalaptop_servicios_web.ui.network.NetworkMonitor
import com.example.tacnalaptop_servicios_web.ui.network.NetworkStatusBannerController
import com.example.tacnalaptop_servicios_web.ui.showcase.HeroAnimationView
import com.example.tacnalaptop_servicios_web.ui.showcase.installAmbientGlassBackdrop
import com.android.volley.Request
import com.android.volley.RequestQueue
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.Volley
import org.json.JSONObject

class LoginActivity : AppCompatActivity() {
    private lateinit var requestQueue: RequestQueue
    private lateinit var sessionManager: SessionManager
    private lateinit var emailInput: EditText
    private lateinit var passwordInput: EditText
    private lateinit var errorText: TextView
    private lateinit var progress: View
    private lateinit var loginButton: View
    private lateinit var scene: HeroAnimationView
    private lateinit var networkBanner: NetworkStatusBannerController
    private var networkMonitor: NetworkMonitor? = null
    private var lastNetworkAvailable: Boolean? = null
    private var loginErrorWasConnectivity = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)
        installAmbientGlassBackdrop()
        applyBrandSystemBars()
        findViewById<LiquidWaveView>(R.id.loginLiquidWave).showBottomStrip()

        requestQueue = Volley.newRequestQueue(applicationContext)
        sessionManager = SessionManager(this)
        emailInput = findViewById(R.id.etEmail)
        passwordInput = findViewById(R.id.etPassword)
        errorText = findViewById(R.id.tvLoginError)
        progress = findViewById(R.id.progressLogin)
        networkBanner = NetworkStatusBannerController(findViewById(R.id.tvNetworkStatusBanner))
        scene = findViewById(R.id.loginPcStage)
        scene.setAnimationAssets(
            R.drawable.anim_login_acceso,
            R.raw.anim_login_acceso,
            R.drawable.clay_laptop
        )

        loginButton = findViewById(R.id.btnLogin)
        loginButton.pressScale()
        loginButton.setOnClickListener { login() }
        findViewById<View>(R.id.tvOpenRegister).apply {
            pressScale()
            setOnClickListener { startActivity(Intent(this@LoginActivity, RegisterActivity::class.java)) }
        }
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
        networkBanner.hideImmediately()
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        if (::scene.isInitialized) scene.onResume()
    }

    override fun onPause() {
        if (::scene.isInitialized) scene.onPause()
        super.onPause()
    }

    private fun login() {
        val email = emailInput.text.toString().trim()
        val password = passwordInput.text.toString()
        if (email.isBlank() || password.isBlank()) {
            showError("Ingresa tu correo y contraseña.")
            return
        }

        errorText.visibility = View.GONE
        loginErrorWasConnectivity = false
        progress.visibility = View.VISIBLE
        val body = JSONObject()
            .put("email", email)
            .put("password", password)

        val request = object : JsonObjectRequest(
            Request.Method.POST,
            ApiConfig.BASE_URL + ApiConfig.LOGIN,
            body,
            { response ->
                progress.visibility = View.GONE
                val role = response.optString("rol")
                val isSupportedRole =
                    sessionManager.isAdminRole(role) || sessionManager.isCustomerRole(role)
                if (!isSupportedRole) {
                    showError("La cuenta no tiene un rol habilitado para la aplicación.")
                } else {
                    val token = response.optString("token")
                    val user = response.optJSONObject("user") ?: JSONObject()
                    if (token.isBlank() || token == "null") {
                        showError("El servidor no devolvió un token de sesión.")
                    } else {
                        sessionManager.saveSession(
                            token = token,
                            rol = role,
                            username = user.optString("username").takeUnless { it == "null" }.orEmpty(),
                            email = user.optString("email").takeUnless { it == "null" }.orEmpty(),
                            userId = if (user.has("id") && !user.isNull("id")) {
                                user.optInt("id")
                            } else {
                                null
                            },
                            avatarUrl = user.valueString("avatarUrl")
                                ?: user.valueString("avatar_url")
                        )
                        sessionManager.completeFirstRun()
                        loginButton.haptic(Haptic.SUCCESS)
                        Toast.makeText(this, "Sesión iniciada", Toast.LENGTH_SHORT).show()
                        setResult(RESULT_OK)
                        LiquidNavigator.navigate(
                            this,
                            Intent(this, RoleWelcomeActivity::class.java),
                            getString(R.string.liquid_loading_login),
                            minDurationMs = 1_500L,
                            finishSource = true
                        )
                    }
                }
            },
            { error ->
                progress.visibility = View.GONE
                loginErrorWasConnectivity = ApiErrorParser.isConnectivityError(error)
                showError(ApiErrorParser.message(error))
            }
        ) {
            override fun getHeaders(): MutableMap<String, String> = mutableMapOf(
                "Content-Type" to "application/json",
                "Accept" to "application/json"
            )

            override fun getBodyContentType(): String = "application/json; charset=utf-8"
        }
        requestQueue.add(request)
    }

    private fun showError(message: String) {
        errorText.text = message
        errorText.visibility = View.VISIBLE
    }

    private fun onNetworkStatusChanged(isAvailable: Boolean) {
        val previous = lastNetworkAvailable
        lastNetworkAvailable = isAvailable
        when {
            !isAvailable -> networkBanner.showDisconnected()
            previous == false -> {
                networkBanner.showRestored()
                if (loginErrorWasConnectivity) {
                    errorText.visibility = View.GONE
                    loginErrorWasConnectivity = false
                }
            }
            previous == null -> networkBanner.hideImmediately()
        }
    }
}
