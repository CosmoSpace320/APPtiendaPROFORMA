package com.example.tacnalaptop_servicios_web

import java.text.Normalizer
import java.util.Locale

private val COMBINING_MARKS = Regex("\\p{Mn}+")
private val WHITESPACE = Regex("\\s+")

data class Category(
    val id: Int?,
    val nombre: String
) {
    override fun toString(): String = nombre
}

fun Category.matches(product: Product): Boolean {
    val matchesId = id != null && product.idCategoria == id
    val categoryName = normalizeCategoryName(nombre)
    val productCategoryName = normalizeCategoryName(product.categoria.orEmpty())
    return matchesId || (categoryName.isNotEmpty() && categoryName == productCategoryName)
}

fun normalizeCategoryName(value: String): String =
    Normalizer.normalize(value.trim(), Normalizer.Form.NFD)
        .replace(COMBINING_MARKS, "")
        .replace(WHITESPACE, " ")
        .lowercase(Locale.ROOT)
