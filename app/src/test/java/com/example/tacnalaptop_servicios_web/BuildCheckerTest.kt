package com.example.tacnalaptop_servicios_web

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BuildCheckerTest {
    @Test
    fun missingCorePartsAreReportedAsErrors() {
        val issues = BuildChecker.inspect(emptyMap())

        assertEquals(5, issues.count { it.severity == BuildCheckSeverity.ERROR })
        assertTrue(issues.any { it.slot == "placa" })
        assertTrue(issues.any { it.slot == "cpu" })
        assertTrue(issues.any { it.slot == "psu" })
        assertTrue(issues.any { it.slot == "ssd" })
    }

    @Test
    fun buildWithSingleRamModuleGetsWarningsNotFalseCompatibilityClaims() {
        val selected = mapOf(
            "placa" to product("Placa"),
            "cpu" to product("Procesador"),
            "ram" to product("Memoria"),
            "psu" to product("Fuente"),
            "ssd" to product("Almacenamiento"),
            "gpu" to product("Gráfica")
        )

        val issues = BuildChecker.inspect(selected)

        assertTrue(issues.none { it.severity == BuildCheckSeverity.ERROR })
        assertTrue(issues.any { it.slot == "ram" && it.severity == BuildCheckSeverity.WARNING })
        assertTrue(issues.any { it.slot == "cooler" && it.severity == BuildCheckSeverity.WARNING })
    }

    private fun product(name: String) = Product(
        id = name,
        nombre = name,
        marca = null,
        modelo = null,
        precio = 0.0,
        stock = null,
        descripcion = null,
        imagen = null,
        idCategoria = null,
        categoria = null
    )
}
