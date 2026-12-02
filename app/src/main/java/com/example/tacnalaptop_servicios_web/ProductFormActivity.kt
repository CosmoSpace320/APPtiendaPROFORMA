package com.example.tacnalaptop_servicios_web

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.LruCache
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.IntentCompat
import com.android.volley.Request
import com.android.volley.RequestQueue
import com.android.volley.toolbox.ImageLoader
import com.android.volley.toolbox.JsonArrayRequest
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.NetworkImageView
import com.android.volley.toolbox.Volley
import com.example.tacnalaptop_servicios_web.ui.motion.Haptic
import com.example.tacnalaptop_servicios_web.ui.motion.haptic
import com.example.tacnalaptop_servicios_web.ui.motion.pressScale
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

class ProductFormActivity : AppCompatActivity() {
    private lateinit var requestQueue: RequestQueue
    private lateinit var imageLoader: ImageLoader
    private lateinit var sessionManager: SessionManager
    private var product: Product? = null
    private lateinit var categoriesSpinner: Spinner
    private lateinit var nameInput: EditText
    private lateinit var brandInput: EditText
    private lateinit var modelInput: EditText
    private lateinit var priceInput: EditText
    private lateinit var stockInput: EditText
    private lateinit var descriptionInput: EditText
    private lateinit var imagePreview: NetworkImageView
    private lateinit var selectedImageName: TextView
    private lateinit var errorText: TextView
    private lateinit var saveButton: View
    private var categories: List<Category> = emptyList()
    private var selectedImageUri: Uri? = null

    private val imagePicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            selectedImageUri = uri
            imagePreview.setImageURI(uri)
            selectedImageName.text = getDisplayName(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_product_form)

        sessionManager = SessionManager(this)
        if (!sessionManager.isAdmin()) {
            finish()
            return
        }
        requestQueue = Volley.newRequestQueue(applicationContext)
        imageLoader = ImageLoader(requestQueue, object : ImageLoader.ImageCache {
            private val cache = LruCache<String, Bitmap>(10)

            override fun getBitmap(url: String): Bitmap? = cache.get(url)

            override fun putBitmap(url: String, bitmap: Bitmap) {
                cache.put(url, bitmap)
            }
        })
        product = IntentCompat.getSerializableExtra(intent, EXTRA_PRODUCT, Product::class.java)

        nameInput = findViewById(R.id.etProductName)
        brandInput = findViewById(R.id.etProductBrand)
        modelInput = findViewById(R.id.etProductModel)
        priceInput = findViewById(R.id.etProductPrice)
        stockInput = findViewById(R.id.etProductStock)
        descriptionInput = findViewById(R.id.etProductDescription)
        imagePreview = findViewById(R.id.ivProductImagePreview)
        selectedImageName = findViewById(R.id.tvSelectedImageName)
        categoriesSpinner = findViewById(R.id.spProductCategory)
        errorText = findViewById(R.id.tvProductFormError)
        saveButton = findViewById(R.id.btnSaveProduct)

        product?.let(::populateForm)
        saveButton.pressScale()
        saveButton.isEnabled = false
        saveButton.setOnClickListener { saveProduct() }
        findViewById<View>(R.id.btnCancelProduct).apply {
            pressScale()
            setOnClickListener { finish() }
        }
        findViewById<View>(R.id.btnSelectProductImage).apply {
            pressScale()
            setOnClickListener {
                it.haptic(Haptic.LIGHT)
                imagePicker.launch("image/*")
            }
        }
        loadCategories()
    }

    private fun populateForm(existingProduct: Product) {
        title = "Editar producto"
        nameInput.setText(existingProduct.nombre)
        brandInput.setText(existingProduct.marca.orEmpty())
        modelInput.setText(existingProduct.modelo.orEmpty())
        priceInput.setText(existingProduct.precio.toString())
        stockInput.setText(existingProduct.stock?.toString().orEmpty())
        descriptionInput.setText(existingProduct.descripcion.orEmpty())
        existingProduct.imagen?.takeIf { it.isNotBlank() }?.let {
            imagePreview.setImageUrl(it, imageLoader)
            selectedImageName.text = "Se conservará la imagen actual si no seleccionas otra."
        }
    }

    private fun loadCategories() {
        val request = JsonArrayRequest(
            Request.Method.GET,
            ApiConfig.BASE_URL + ApiConfig.CATEGORIAS,
            null,
            { response ->
                categories = parseCategories(response)
                val options = listOf(Category(null, getString(R.string.no_category))) + categories
                val adapter = ArrayAdapter(
                    this,
                    R.layout.spinner_item,
                    options
                )
                adapter.setDropDownViewResource(R.layout.spinner_dropdown_item)
                categoriesSpinner.adapter = adapter
                selectCurrentCategory()
                saveButton.isEnabled = true
            },
            { error ->
                errorText.text = ApiErrorParser.message(error)
                errorText.visibility = View.VISIBLE
            }
        )
        requestQueue.add(request)
    }

    private fun parseCategories(response: JSONArray): List<Category> {
        val result = mutableListOf<Category>()
        for (index in 0 until response.length()) {
            val item = response.optJSONObject(index) ?: continue
            if (!item.has("id") || item.isNull("id")) continue
            val id = when (val value = item.opt("id")) {
                is Number -> value.toInt()
                is String -> value.toIntOrNull()
                else -> null
            } ?: continue
            val name = if (item.isNull("nombre")) "" else item.optString("nombre")
            if (name.isNotBlank()) result.add(Category(id, name))
        }
        return result
    }

    private fun selectCurrentCategory() {
        val categoryId = product?.idCategoria ?: return
        val optionIndex = categories.indexOfFirst { it.id == categoryId }
        if (optionIndex >= 0) categoriesSpinner.setSelection(optionIndex + 1)
    }

    private fun saveProduct() {
        errorText.visibility = View.GONE
        val name = nameInput.text.toString().trim()
        val price = priceInput.text.toString().trim().toDoubleOrNull()
        val stock = stockInput.text.toString().trim().toIntOrNull()

        if (name.isBlank()) {
            showError("El nombre es obligatorio.")
            return
        }
        if (price == null || price < 0) {
            showError("Ingresa un precio válido.")
            return
        }
        if (stock == null || stock < 0) {
            showError("Ingresa una cantidad de stock válida.")
            return
        }

        val selectedCategory = categoriesSpinner.selectedItem as? Category
        val body = JSONObject()
            .put("nombre", name)
            .putNullable("marca", brandInput.text.toString())
            .putNullable("modelo", modelInput.text.toString())
            .put("precio", price)
            .put("stock", stock)
            .putNullable("descripcion", descriptionInput.text.toString())
            .putNullable("imagen", product?.imagen.orEmpty())
            .put("id_categoria", selectedCategory?.id ?: JSONObject.NULL)
            .put("activo", product?.activo ?: 1)

        val isEditing = product != null
        val selectedUri = selectedImageUri
        if (selectedUri != null) {
            val mimeType = contentResolver.getType(selectedUri)
            if (mimeType == null || !mimeType.startsWith("image/")) {
                showError("No se pudo reconocer el formato de la imagen.")
                return
            }
            val imageBytes = try {
                contentResolver.openInputStream(selectedUri)?.use { it.readBytes() }
                    ?: throw IOException("No se pudo abrir la imagen seleccionada.")
            } catch (error: IOException) {
                showError("No se pudo leer la imagen: ${error.message.orEmpty()}")
                return
            } catch (error: SecurityException) {
                showError("No se pudo acceder a la imagen seleccionada.")
                return
            }
            if (imageBytes.size > MAX_IMAGE_SIZE_BYTES) {
                showError("La imagen debe pesar menos de 10 MB.")
                return
            }
            saveButton.isEnabled = false
            saveProductWithImage(
                body = body,
                isEditing = isEditing,
                fileName = getDisplayName(selectedUri),
                mimeType = mimeType,
                imageBytes = imageBytes
            )
            return
        }

        saveButton.isEnabled = false
        saveProductJson(body, isEditing)
    }

    private fun saveProductJson(body: JSONObject, isEditing: Boolean) {
        val method = if (isEditing) Request.Method.PUT else Request.Method.POST
        val url = ApiConfig.BASE_URL + ApiConfig.PRODUCTOS +
            if (isEditing) "/${product?.id}" else ""

        val request = object : JsonObjectRequest(
            method,
            url,
            body,
            { finishSave(isEditing) },
            { error ->
                saveButton.isEnabled = true
                if (ApiErrorParser.isUnauthorized(error)) {
                    expireSession()
                } else {
                    showError(ApiErrorParser.message(error))
                }
            }
        ) {
            override fun getHeaders(): MutableMap<String, String> = protectedHeaders()
            override fun getBodyContentType(): String = "application/json; charset=utf-8"
        }
        requestQueue.add(request)
    }

    private fun saveProductWithImage(
        body: JSONObject,
        isEditing: Boolean,
        fileName: String,
        mimeType: String,
        imageBytes: ByteArray
    ) {
        val fields = mutableMapOf<String, String>()
        val keys = body.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (key == "imagen") continue
            val value = body.opt(key)
            fields[key] = when {
                value == null || value == JSONObject.NULL -> ""
                else -> value.toString()
            }
        }

        val url = if (isEditing) {
            "${ApiConfig.BASE_URL}${ApiConfig.PRODUCTOS}/${product?.id}/imagen"
        } else {
            ApiConfig.BASE_URL + ApiConfig.PRODUCTOS
        }
        val request = MultipartJsonRequest(
            url = url,
            fields = fields,
            fileField = "imagen",
            fileName = fileName,
            mimeType = mimeType,
            fileBytes = imageBytes,
            headers = multipartHeaders(),
            listener = { finishSave(isEditing) },
            errorListener = { error ->
                saveButton.isEnabled = true
                if (ApiErrorParser.isUnauthorized(error)) {
                    expireSession()
                } else {
                    showError(ApiErrorParser.message(error))
                }
            }
        )
        requestQueue.add(request)
    }

    private fun finishSave(isEditing: Boolean) {
        saveButton.haptic(Haptic.SUCCESS)
        Toast.makeText(
            this,
            if (isEditing) "Producto actualizado" else "Producto creado",
            Toast.LENGTH_SHORT
        ).show()
        setResult(RESULT_OK)
        finish()
    }

    private fun multipartHeaders(): MutableMap<String, String> {
        return hashMapOf(
            "Authorization" to "Bearer ${sessionManager.getToken().orEmpty()}",
            "Accept" to "application/json"
        )
    }

    private fun getDisplayName(uri: Uri): String {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0) return cursor.getString(nameIndex)
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "imagen"
    }

    private fun JSONObject.putNullable(field: String, rawValue: String): JSONObject {
        val value = rawValue.trim()
        put(field, if (value.isBlank()) JSONObject.NULL else value)
        return this
    }

    private fun protectedHeaders(): MutableMap<String, String> {
        return hashMapOf(
            "Authorization" to "Bearer ${sessionManager.getToken().orEmpty()}",
            "Content-Type" to "application/json",
            "Accept" to "application/json"
        )
    }

    private fun expireSession() {
        sessionManager.clearSession()
        Toast.makeText(this, "La sesión expiró. Inicia sesión nuevamente.", Toast.LENGTH_LONG).show()
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }

    private fun showError(message: String) {
        errorText.text = message
        errorText.visibility = View.VISIBLE
    }

    companion object {
        const val EXTRA_PRODUCT = "product"
        private const val MAX_IMAGE_SIZE_BYTES = 10 * 1024 * 1024
    }
}
