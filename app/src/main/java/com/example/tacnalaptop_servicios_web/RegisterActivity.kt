package com.example.tacnalaptop_servicios_web

import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.android.volley.Request
import com.android.volley.RequestQueue
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.Volley
import com.example.tacnalaptop_servicios_web.ui.applyBrandSystemBars
import com.example.tacnalaptop_servicios_web.ui.motion.LiquidWaveView
import com.example.tacnalaptop_servicios_web.ui.motion.pressScale
import com.example.tacnalaptop_servicios_web.ui.showcase.installAmbientGlassBackdrop
import com.google.android.material.button.MaterialButton
import org.json.JSONObject

class RegisterActivity : AppCompatActivity() {
    private lateinit var requestQueue: RequestQueue
    private lateinit var usernameInput: EditText
    private lateinit var emailInput: EditText
    private lateinit var passwordInput: EditText
    private lateinit var passwordConfirmationInput: EditText
    private lateinit var errorText: TextView
    private lateinit var progress: ProgressBar
    private lateinit var registerButton: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)
        installAmbientGlassBackdrop()
        applyBrandSystemBars()
        requireRegisterView<LiquidWaveView>(R.id.registerLiquidWave).showBottomStrip()
        requestQueue = Volley.newRequestQueue(applicationContext)
        usernameInput = requireRegisterView(R.id.etRegisterUsername)
        emailInput = requireRegisterView(R.id.etRegisterEmail)
        passwordInput = requireRegisterView(R.id.etRegisterPassword)
        passwordConfirmationInput = requireRegisterView(R.id.etRegisterPasswordConfirm)
        errorText = requireRegisterView(R.id.tvRegisterError)
        progress = requireRegisterView(R.id.progressRegister)
        registerButton = requireRegisterView(R.id.btnRegister)
        registerButton.pressScale()
        registerButton.setOnClickListener { register() }
    }

    private fun register() {
        val username = usernameInput.text.toString().trim()
        val email = emailInput.text.toString().trim()
        val password = passwordInput.text.toString()
        val passwordConfirmation = passwordConfirmationInput.text.toString()
        when {
            username.isBlank() || email.isBlank() || password.isBlank() ->
                showError("Completa tu nombre de usuario, correo y contraseña.")
            password != passwordConfirmation ->
                showError("Las contraseñas no coinciden.")
            else -> submitRegistration(username, email, password)
        }
    }

    private fun submitRegistration(username: String, email: String, password: String) {
        errorText.visibility = View.GONE
        progress.visibility = View.VISIBLE
        registerButton.isEnabled = false
        val body = JSONObject()
            .put("username", username)
            .put("email", email)
            .put("password", password)
        val request = object : JsonObjectRequest(
            Request.Method.POST,
            ApiConfig.BASE_URL + "register",
            body,
            { response ->
                progress.visibility = View.GONE
                registerButton.isEnabled = true
                if (response.optString("status") == "success") {
                    Toast.makeText(this, "Cuenta creada. Inicia sesión para continuar.", Toast.LENGTH_LONG)
                        .show()
                    finish()
                } else {
                    showError("No se pudo confirmar el registro. Inténtalo nuevamente.")
                }
            },
            { error ->
                progress.visibility = View.GONE
                registerButton.isEnabled = true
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

    private inline fun <reified T : View> requireRegisterView(id: Int): T {
        val view = findViewById<View>(id)
        return view as? T ?: throw IllegalStateException(
            "La vista ${resources.getResourceEntryName(id)} no existe o no es ${T::class.java.simpleName}."
        )
    }
}
