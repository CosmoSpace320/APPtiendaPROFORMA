package com.example.tacnalaptop_servicios_web

import com.android.volley.NetworkResponse
import com.android.volley.TimeoutError
import com.android.volley.VolleyError
import java.net.UnknownHostException
import org.junit.Assert.assertEquals
import org.junit.Test

class ApiErrorParserTest {
    @Test
    fun translatesConnectionFailuresWithoutLeakingExceptionText() {
        val error = VolleyError(UnknownHostException("internal-host.example"))

        assertEquals(
            "Falla al conectar a internet. Verifica tu Wi-Fi o datos móviles.",
            ApiErrorParser.message(error)
        )
    }

    @Test
    fun translatesTimeoutErrors() {
        assertEquals(
            "La conexión está lenta y tardó demasiado. Intentando reconectar...",
            ApiErrorParser.message(TimeoutError())
        )
    }

    @Test
    fun translatesServerErrors() {
        val error = VolleyError(NetworkResponse(503, byteArrayOf(), emptyMap(), false, 0))

        assertEquals(
            "El servidor de TacnaLaptop no responde en este momento. Intenta nuevamente.",
            ApiErrorParser.message(error)
        )
    }

    @Test
    fun hidesTechnicalMessagesButPreservesHumanApiErrors() {
        assertEquals(
            "No se pudo completar la solicitud. Intenta nuevamente.",
            ApiErrorParser.formatApiErrorMessage(
                "java.net.UnknownHostException: internal.example",
                emptyList()
            )
        )
        assertEquals(
            "Revisa los datos ingresados\nnombre: Es obligatorio",
            ApiErrorParser.formatApiErrorMessage(
                "Revisa los datos ingresados",
                listOf("nombre" to "Es obligatorio")
            )
        )
    }
}
