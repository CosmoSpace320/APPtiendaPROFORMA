package com.example.tacnalaptop_servicios_web

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.android.volley.toolbox.ImageLoader
import com.android.volley.toolbox.NetworkImageView
import com.example.tacnalaptop_servicios_web.ui.motion.formatPrice
import com.example.tacnalaptop_servicios_web.ui.motion.pressScale

class ProductAdapter(
    private val imageLoader: ImageLoader,
    private val onProductClick: (Product) -> Unit = {},
    private val onEditClick: (Product) -> Unit = {},
    private val onDeleteClick: (Product) -> Unit = {}
) : RecyclerView.Adapter<ProductAdapter.ProductViewHolder>() {
    private var products: List<Product> = emptyList()
    private var filteredProducts: List<Product> = emptyList()
    private var visibleProducts: List<Product> = emptyList()
    private var searchQuery = ""
    private var selectedCategory: Category? = null
    private var adminMode = false

    fun updateProducts(
        newProducts: List<Product>,
        offset: Int = 0,
        pageSize: Int = Int.MAX_VALUE
    ): Int {
        products = newProducts
        return applySearch(offset, pageSize)
    }

    fun filter(
        query: String,
        category: Category? = selectedCategory,
        offset: Int = 0,
        pageSize: Int = Int.MAX_VALUE
    ): Int {
        searchQuery = query.trim()
        selectedCategory = category
        return applySearch(offset, pageSize)
    }

    fun setAdminMode(isAdmin: Boolean) {
        adminMode = isAdmin
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProductViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_product, parent, false)
        view.pressScale()
        view.findViewById<Button>(R.id.btnEditarProducto).pressScale()
        view.findViewById<Button>(R.id.btnEliminarProducto).pressScale()
        return ProductViewHolder(
            view,
            imageLoader,
            { product -> onProductClick(product) },
            { product -> onEditClick(product) },
            { product -> onDeleteClick(product) }
        )
    }

    override fun onBindViewHolder(holder: ProductViewHolder, position: Int) {
        holder.bind(visibleProducts[position], adminMode)
    }

    override fun getItemCount(): Int = visibleProducts.size

    private fun applySearch(offset: Int, pageSize: Int): Int {
        filteredProducts = products.filter { product ->
            (selectedCategory?.matches(product) != false) &&
                (searchQuery.isBlank() ||
                    product.nombre.contains(searchQuery, ignoreCase = true) ||
                    product.marca.orEmpty().contains(searchQuery, ignoreCase = true) ||
                    product.modelo.orEmpty().contains(searchQuery, ignoreCase = true) ||
                    product.categoria.orEmpty().contains(searchQuery, ignoreCase = true))
        }
        val safeOffset = offset.coerceAtLeast(0)
        visibleProducts = filteredProducts.drop(safeOffset).take(pageSize.coerceAtLeast(0))
        notifyDataSetChanged()
        return filteredProducts.size
    }

    class ProductViewHolder(
        itemView: View,
        private val imageLoader: ImageLoader,
        private val onProductClick: (Product) -> Unit,
        private val onEditClick: (Product) -> Unit,
        private val onDeleteClick: (Product) -> Unit
    ) : RecyclerView.ViewHolder(itemView) {
        private val image = itemView.findViewById<NetworkImageView>(R.id.ivProducto)
        private val imageFallback = itemView.findViewById<TextView>(R.id.tvProductImageFallback)
        private val categoryBadge = itemView.findViewById<TextView>(R.id.tvCategoriaMarca)
        private val name = itemView.findViewById<TextView>(R.id.tvNombre)
        private val brandCategory = itemView.findViewById<TextView>(R.id.tvMarcaCategoria)
        private val stock = itemView.findViewById<TextView>(R.id.tvStock)
        private val price = itemView.findViewById<TextView>(R.id.tvPrecio)
        private val actions = itemView.findViewById<View>(R.id.layoutProductActions)
        private val editButton = itemView.findViewById<Button>(R.id.btnEditarProducto)
        private val deleteButton = itemView.findViewById<Button>(R.id.btnEliminarProducto)

        fun bind(product: Product, isAdmin: Boolean) {
            itemView.setOnClickListener { onProductClick(product) }
            image.setBackgroundResource(R.drawable.bg_image_placeholder_light)
            imageFallback.setBackgroundResource(R.drawable.bg_image_placeholder_light)
            val category = product.categoria.orEmpty()
            categoryBadge.text = category.ifBlank { "Hardware" }
            val imageUrl = product.imagen.orEmpty()
            if (imageUrl.isBlank()) {
                image.visibility = View.GONE
                imageFallback.text = category.take(2).uppercase().ifBlank { "PC" }
                imageFallback.visibility = View.VISIBLE
            } else {
                image.visibility = View.VISIBLE
                imageFallback.visibility = View.GONE
                image.setDefaultImageResId(0)
                image.setErrorImageResId(0)
                image.setImageUrl(imageUrl, imageLoader)
            }
            name.text = product.nombre
            brandCategory.text = listOfNotNull(
                product.marca?.takeIf { it.isNotBlank() },
                product.modelo?.takeIf { it.isNotBlank() }
            ).joinToString(" · ")
            brandCategory.visibility =
                if (brandCategory.text.isNullOrBlank()) View.GONE else View.VISIBLE
            stock.text = when {
                product.stock == null -> "Stock no disponible"
                product.stock > 0 -> "Stock: ${product.stock} unidades"
                else -> "Sin stock"
            }
            stock.setTextColor(
                itemView.context.getColor(
                    if (product.stock != null && product.stock > 0) {
                        R.color.success
                    } else {
                        R.color.text_secondary
                    }
                )
            )
            price.text = formatPrice(product.precio)
            actions.visibility = if (isAdmin) View.VISIBLE else View.GONE
            editButton.setOnClickListener { onEditClick(product) }
            deleteButton.setOnClickListener { onDeleteClick(product) }
        }
    }
}
