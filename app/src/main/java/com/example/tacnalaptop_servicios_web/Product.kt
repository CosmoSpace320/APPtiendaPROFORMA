package com.example.tacnalaptop_servicios_web

data class Product(
    val id: String,
    val nombre: String,
    val marca: String?,
    val modelo: String?,
    val precio: Double,
    val stock: Int?,
    val descripcion: String?,
    val imagen: String?,
    val idCategoria: Int?,
    val categoria: String?,
    val activo: Int = 1
) : java.io.Serializable
