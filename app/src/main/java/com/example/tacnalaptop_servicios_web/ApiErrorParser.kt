package com.example.tacnalaptop_servicios_web

import com.android.volley.VolleyError
import com.android.volley.NetworkError
import com.android.volley.NoConnectionError
import com.android.volley.TimeoutError
import org.json.JSONException
import org.json.JSONObject
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.nio.charset.Charset

object ApiErrorParser {
    private const val OFFLINE_MESSAGE =
        "Falla al conectar a internet. Verifica tu Wi-Fi o datos móviles."
    private const val TIMEOUT_MESSAGE =
        "La conexión está lenta y tardó demasiado. Intentando reconectar..."
    private const val SERVER_MESSAGE =
        "El servidor de TacnaLaptop no responde en este momento. Intenta nuevamente."
    private const val GENERIC_MESSAGE = "No se pudo completar la solicitud. Intenta nuevamente."
    private val unsafeDiagnostic = Regex(
        """(?i)(https?://\S+|www\.\S+|(?:[\w-]+\.)+[A-Za-z]{2,}(?::\d+)?(?:/\S*)?|(?:[\w$]+\.)+[\w$]+(?:Exception|Error)\b|\b[A-Z][A-Za-z0-9_$]+(?:Exception|Error)\b)"""
    )

    fun message(error: VolleyError): String {
        if (error.isTimeout()) return TIMEOUT_MESSAGE
        val statusCode = error.networkResponse?.statusCode
        if (statusCode != null && statusCode in 500..599) return SERVER_MESSAGE
        if (error.isConnectivityFailure()) return OFFLINE_MESSAGE

        val responseData = error.networkResponse?.data
        if (responseData != null) {
            val responseText = String(responseData, Charset.forName("UTF-8"))
            try {
                val response = JSONObject(responseText)
                val errorObject = response.optJSONObject("error")
                val message = errorObject?.optString("message")
                val fields = errorObject
                    ?.optJSONObject("details")
                    ?.optJSONObject("fields")
                val fieldEntries = mutableListOf<Pair<String, String>>()
                if (fields != null) {
                    val keys = fields.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        fieldEntries.add(key to fields.optString(key))
                    }
                }
                return formatApiErrorMessage(message, fieldEntries)
            } catch (_: JSONException) {
                return GENERIC_MESSAGE
            }
        }
        return GENERIC_MESSAGE
    }

    fun isUnauthorized(error: VolleyError): Boolean =
        error.networkResponse?.statusCode == 401

    fun isConnectivityError(error: VolleyError): Boolean =
        error.isTimeout() || error.isConnectivityFailure()

    internal fun formatApiErrorMessage(
        message: String?,
        fields: List<Pair<String, String>>
    ): String {
        val safeMessage = message?.takeIf(::isSafeMessage).orEmpty()
        val fieldMessages = fields.mapNotNull { (key, value) ->
            if (isSafeMessage(key) && isSafeMessage(value)) "$key: $value" else null
        }
        return listOf(safeMessage, fieldMessages.joinToString("\n"))
            .filter { it.isNotBlank() }
            .joinToString("\n")
            .ifBlank { GENERIC_MESSAGE }
    }

    private fun VolleyError.isTimeout(): Boolean =
        this is TimeoutError || hasCause<SocketTimeoutException>()

    private fun VolleyError.isConnectivityFailure(): Boolean =
        this is NoConnectionError ||
            this is NetworkError ||
            hasCause<UnknownHostException>() ||
            hasCause<ConnectException>()

    private inline fun <reified T : Throwable> Throwable.hasCause(): Boolean {
        var cause: Throwable? = this
        while (cause != null) {
            if (cause is T) return true
            cause = cause.cause
        }
        return false
    }

    private fun isSafeMessage(message: String): Boolean =
        message.isNotBlank() &&
            !unsafeDiagnostic.containsMatchIn(message)
}
