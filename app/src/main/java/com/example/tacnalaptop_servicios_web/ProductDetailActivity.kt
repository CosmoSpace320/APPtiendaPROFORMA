package com.example.tacnalaptop_servicios_web

import android.graphics.Bitmap
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.IntentCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import android.util.LruCache
import com.android.volley.toolbox.ImageLoader
import com.android.volley.toolbox.NetworkImageView
import com.android.volley.toolbox.Volley
import com.example.tacnalaptop_servicios_web.ui.motion.pressScale
import com.example.tacnalaptop_servicios_web.ui.motion.formatPrice
import com.example.tacnalaptop_servicios_web.ui.showcase.installAmbientGlassBackdrop
import java.util.Locale

class ProductDetailActivity : AppCompatActivity() {
    private lateinit var imageLoader: ImageLoader
    private lateinit var relatedAdapter: ProductAdapter
    private lateinit var allProducts: List<Product>
    private lateinit var image: NetworkImageView
    private lateinit var imageFallback: TextView
    private lateinit var name: TextView
    private lateinit var brand: TextView
    private lateinit var category: TextView
    private lateinit var price: TextView
    private lateinit var stock: TextView
    private lateinit var description: TextView
    private lateinit var noRelated: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_product_detail)
        installAmbientGlassBackdrop()

        val requestQueue = Volley.newRequestQueue(applicationContext)
        imageLoader = ImageLoader(requestQueue, object : ImageLoader.ImageCache {
            private val cache = LruCache<String, Bitmap>(20)

            override fun getBitmap(url: String): Bitmap? = cache.get(url)

            override fun putBitmap(url: String, bitmap: Bitmap) {
                cache.put(url, bitmap)
            }
        })

        val product = IntentCompat.getSerializableExtra(intent, EXTRA_PRODUCT, Product::class.java)
        if (product == null) {
            finish()
            return
        }
        allProducts = IntentCompat.getSerializableExtra(
            intent,
            EXTRA_PRODUCTS,
            ArrayList::class.java
        )
            ?.mapNotNull { it as? Product }
            .orEmpty()

        image = findViewById(R.id.ivDetalleProducto)
        imageFallback = findViewById(R.id.tvImagenAlternativa)
        name = findViewById(R.id.tvDetalleNombre)
        brand = findViewById(R.id.tvDetalleMarca)
        category = findViewById(R.id.tvDetalleCategoria)
        price = findViewById(R.id.tvDetallePrecio)
        stock = findViewById(R.id.tvDetalleStock)
        description = findViewById(R.id.tvDetalleDescripcion)
        noRelated = findViewById(R.id.tvSinRelacionados)

        val relatedRecycler = findViewById<RecyclerView>(R.id.rvRelacionados)
        relatedAdapter = ProductAdapter(imageLoader, ::showProduct)
        relatedRecycler.layoutManager = LinearLayoutManager(this)
        relatedRecycler.adapter = relatedAdapter

        findViewById<View>(R.id.btnVolver).apply {
            pressScale()
            setOnClickListener { finish() }
        }
        showProduct(product)
    }

    private fun showProduct(product: Product) {
        name.text = product.nombre
        brand.text = listOfNotNull(
            product.marca?.takeIf { it.isNotBlank() }?.let { "${getString(R.string.detail_brand)}: $it" },
            product.modelo?.takeIf { it.isNotBlank() }?.let { "${getString(R.string.detail_model)}: $it" }
        ).joinToString(" · ")
        category.text = product.categoria?.takeIf { it.isNotBlank() }
            ?.let { "${getString(R.string.detail_category)}: $it" }.orEmpty()
        price.text = "${getString(R.string.detail_price)}: ${formatPrice(product.precio)}"
        stock.text = "${getString(R.string.detail_stock)}: ${
            product.stock?.let { "$it unidades" } ?: "No disponible"
        }"
        description.text = product.descripcion.orEmpty()
        imageFallback.text = product.categoria.orEmpty()
            .take(2)
            .uppercase(Locale.getDefault())
        image.setDefaultImageResId(0)
        image.setErrorImageResId(0)
        val imageUrl = product.imagen.orEmpty()
        if (imageUrl.isNotBlank()) {
            image.setImageUrl(imageUrl, imageLoader)
        } else {
            image.setImageUrl(null, imageLoader)
        }

        val related = allProducts.filter { candidate ->
            candidate.id != product.id && when {
                product.idCategoria != null -> candidate.idCategoria == product.idCategoria
                !product.categoria.isNullOrBlank() ->
                    candidate.categoria?.equals(product.categoria, ignoreCase = true) == true
                else -> false
            }
        }
        relatedAdapter.updateProducts(related)
        noRelated.visibility = if (related.isEmpty()) View.VISIBLE else View.GONE
    }

    companion object {
        const val EXTRA_PRODUCT = "product"
        const val EXTRA_PRODUCTS = "products"
    }
}
