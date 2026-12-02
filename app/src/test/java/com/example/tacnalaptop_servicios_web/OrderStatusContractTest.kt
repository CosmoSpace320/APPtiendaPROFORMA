package com.example.tacnalaptop_servicios_web

import org.junit.Assert.assertEquals
import org.junit.Test

class OrderStatusContractTest {
    @Test
    fun adminOptionsMatchCi4OrderStates() {
        assertEquals(
            listOf(
                "pago_pendiente",
                "pago_rechazado",
                "pago_confirmado",
                "preparando",
                "en_camino",
                "en_reparto",
                "entregado",
                "cancelado"
            ),
            OrderStatusContract.adminOptions
        )
    }
}
