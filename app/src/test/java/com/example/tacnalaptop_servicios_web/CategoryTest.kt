package com.example.tacnalaptop_servicios_web

import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryTest {
    @Test
    fun categoryMatchingUsesIdWhenProductNameIsMissing() {
        val category = Category(id = 4, nombre = "Memorias RAM")
        val product = product(id = 4, categoryName = null)

        assertTrue(category.matches(product))
    }

    @Test
    fun categoryMatchingFallsBackToNormalizedName() {
        val category = Category(id = 4, nombre = "Memorias RAM")
        val product = product(id = null, categoryName = "memorias   rám")

        assertTrue(category.matches(product))
    }

    private fun product(id: Int?, categoryName: String?) = Product(
        id = "test",
        nombre = "Producto",
        marca = null,
        modelo = null,
        precio = 0.0,
        stock = null,
        descripcion = null,
        imagen = null,
        idCategoria = id,
        categoria = categoryName
    )
}
