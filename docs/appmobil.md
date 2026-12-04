Voy a revisar la configuración Android y rastrear las llamadas de red hasta las pantallas y adaptadores para distinguir lo implementado de lo que no exista.

Find files matching `**/AndroidManifest.xml`

Find files matching `**/build.gradle*`

Find files matching `app/src/main/java/**/*.{kt,java}`

Find files matching `app/src/main/res/layout/**/*.xml`

Search for `Retrofit|@GET|@POST|@PUT|@DELETE|onResume\(|RecyclerView|RoomDatabase|SQLiteO...`

Read 
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\AndroidManifest.xml"
}

Read 
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\build.gradle.kts"
}

Read 
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\build.gradle.kts"
}

Read 
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\ApiConfig.kt"
}

Read 
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\ApiErrorParser.kt"
}

Read 
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\Product.kt"
}

Read 
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\CommerceModels.kt"
}

Read 
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\SessionManager.kt"
}

Search for `JsonObjectRequest|JsonArrayRequest|StringRequest|MultipartJsonRequest|Request...`

Read 
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\ProductActivity.kt"
}

Read 
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\ProductFormActivity.kt"
}

Read 
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\ProductDetailActivity.kt"
}

Read 
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\ProductAdapter.kt"
}

Read 
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\MultipartJsonRequest.kt"
}

La configuración ya muestra una diferencia clave respecto a la petición: esta app no usa Retrofit, sino Volley. Ahora estoy verificando los endpoints reales y el comportamiento de cada flujo para documentarlo sin atribuirle interfaces que no están en el código.

Find files matching `gradle/libs.versions.toml`

Read , lines 1 to 180
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\ProductActivity.kt",
  "view_range": [
    1,
    180
  ]
}

Read , lines 570 to 780
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\ProductActivity.kt",
  "view_range": [
    570,
    780
  ]
}

Read , lines 1080 to 1200
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\ProductActivity.kt",
  "view_range": [
    1080,
    1200
  ]
}

Read 
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\LoginActivity.kt"
}

Read 
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\RegisterActivity.kt"
}

Read 
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\AdminPanelActivity.kt"
}

Read 
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\UserPanelActivity.kt"
}

Read 
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\gradle\\libs.versions.toml"
}

Read 
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\MyOrdersActivity.kt"
}

Read 
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\AdminOrdersActivity.kt"
}

Read , lines 1 to 340
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\OrderDetailActivity.kt",
  "view_range": [
    1,
    340
  ]
}

Read , lines 1 to 260
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\AdminVoucherReviewActivity.kt",
  "view_range": [
    1,
    260
  ]
}

Read , lines 1 to 250
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\NotificationsActivity.kt",
  "view_range": [
    1,
    250
  ]
}

Read 
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\OrderAdapter.kt"
}

Search for `Request\.Method\.[A-Z]+|ApiConfig\.BASE_URL|MobileApiRoutes\.|onResume\(|isBl...`

Read 
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\SplashActivity.kt"
}

Read 
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\RoleWelcomeActivity.kt"
}

Read 
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\WelcomeFirstRunActivity.kt"
}

Read 
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\Category.kt"
}

Search for `class .*Activity|class .*Fragment`

Read , lines 1 to 165
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\BuildPcActivity.kt",
  "view_range": [
    1,
    165
  ]
}

Read , lines 560 to 630
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\BuildPcActivity.kt",
  "view_range": [
    560,
    630
  ]
}

Read , lines 730 to 830
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\BuildPcActivity.kt",
  "view_range": [
    730,
    830
  ]
}

Read , lines 1450 to 1545
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\BuildPcActivity.kt",
  "view_range": [
    1450,
    1545
  ]
}

Read , lines 270 to 380
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\ProductActivity.kt",
  "view_range": [
    270,
    380
  ]
}

Search for `override fun getHeaders|Authorization|onResume\(|productFormLauncher|ProductD...`

Find files matching `app/src/main/java/com/example/tacnalaptop_servicios_web/**/*.kt`

Search for `BuildChecker|buildRequestItems\(|submitOrder\(|btnCreateOrder|orderRequestInF...`

Read 
Completed with input: {
  "path": "C:\\Users\\Kenedy\\AndroidStudioProjects\\TACNALAPTOP_Servicios_web\\app\\src\\main\\java\\com\\example\\tacnalaptop_servicios_web\\BuildChecker.kt"
}

Search for `fun openProfile|fun parseProducts|BuildChecker|buildRequestItems|validate`

Search for `usesCleartextTraffic|uses-permission|<activity`

## 1. Ficha técnica y publicación

- **Paquete (`applicationId`):** `com.example.tacnalaptop_servicios_web`. El `namespace` coincide.
- **SDK:** `minSdk 24`, `targetSdk 37`, `compileSdk 37`.
- **Versión:** `versionCode 1`, `versionName "1.0"`.
- **Permisos del manifiesto:** `INTERNET` y `ACCESS_NETWORK_STATE`; no hay otros permisos declarados.
- **Red:** el manifiesto no establece `usesCleartextTraffic`. El endpoint configurado usa **HTTPS**. Para apps con target Android 9 o superior, la configuración predeterminada bloquea tráfico HTTP sin cifrar.
- **Punto importante:** la app **no usa Retrofit**; consume la API con **Volley**. Por eso no hay una interfaz con anotaciones `@GET`, `@POST`, `@PUT`, `@DELETE` ni un `Retrofit.Builder` que documentar. La configuración relevante está en `AndroidManifest.xml`, `app/build.gradle.kts` y `ApiConfig.kt`.

## 2. Librerías y arquitectura

- **Lenguaje:** Kotlin; las clases de la app revisadas son `.kt`.
- **Dependencias principales:** AndroidX Activity KTX, AppCompat, Core KTX, ConstraintLayout, SplashScreen, DynamicAnimation, WebKit y Lifecycle Runtime KTX; Material Components; **Volley 1.2.1** y Kotlin Coroutines Android. Las versiones están centralizadas en `libs.versions.toml`.
- **No aparecen declarados** Retrofit, Gson, Glide, Picasso, Room, SQLite ni Firebase. Las imágenes de red usan `ImageLoader`/`NetworkImageView` de Volley. Se usa `RecyclerView` en el código, aunque no figura como dependencia directa en el bloque Gradle.
- **Estructura:** lógica de pantallas, modelos, configuración y adaptadores en `com/example/tacnalaptop_servicios_web`; componentes visuales agrupados en `ui/components`, `ui/motion`, `ui/menu`, `ui/network` y `ui/showcase`; layouts en `res/layout`.
- **Estilo arquitectónico observado:** Activities construyen solicitudes Volley directamente; no se observa una capa Retrofit/Repository ni Fragments en estas pantallas.

## 3. Pantallas y flujo CRUD

| Pantalla | Función y conexión |
|---|---|
| `SplashActivity` | Inicio y enrutamiento hacia bienvenida inicial o catálogo; sin llamada API propia. |
| `WelcomeFirstRunActivity` | Primera bienvenida; permite ir al login o explorar el catálogo. |
| `LoginActivity` | Envía credenciales a `POST /login`; guarda token y datos básicos de sesión. |
| `RegisterActivity` | Crea cuenta mediante `POST /register`; devuelve al login si la respuesta confirma el registro. |
| `RoleWelcomeActivity` | Bienvenida según rol y acceso al panel admin o al catálogo. |
| `ProductActivity` | Catálogo: `GET /productos` y `GET /categorias`; filtra y pagina localmente. Admin puede abrir formulario y eliminar con `DELETE /productos/{id}`. También consulta perfil, conteo de notificaciones y, para admin, pedidos pendientes. |
| `ProductDetailActivity` | Muestra el producto y relacionados usando los datos recibidos del catálogo; no hace una consulta propia de detalle. |
| `ProductFormActivity` | Alta con `POST /productos`; edición con `PUT /productos/{id}`. Primero carga categorías. Al adjuntar imagen usa multipart; en edición envía a `POST /productos/{id}/imagen`. |
| `AdminPanelActivity` | Resumen de productos activos y pagos pendientes mediante solicitudes GET. |
| `UserPanelActivity` | Consulta `GET /me`. Teléfono y dirección se guardan localmente; el avatar también queda local: el código indica que no hay aún endpoint para sincronizarlo. |
| `BuildPcActivity` | Carga productos y ofrece selección de componentes con comprobaciones de compatibilidad. Crea pedido con `POST /pedidos`. Las selecciones del armado se mantienen en memoria durante la pantalla. |
| `MyOrdersActivity` | Lista del cliente con `GET /pedidos`. |
| `AdminOrdersActivity` | Bandeja admin con `GET /admin/pedidos`, filtros locales y navegación al detalle o revisión del voucher. |
| `OrderDetailActivity` | Consulta pedido de cliente o admin; cliente puede consultar estado, cancelar con POST y subir voucher multipart. Admin puede cambiar estado mediante POST. |
| `AdminVoucherReviewActivity` | Revisa el voucher y confirma o rechaza el pago con POST; exige motivo si se rechaza. |
| `NotificationsActivity` | `GET /notificaciones`; permite marcar una o todas como leídas con POST y abrir el pedido asociado. |

Los modelos de producto y comercio están en `Product.kt` y `CommerceModels.kt`. Los adaptadores de catálogo y pedidos son `ProductAdapter.kt` y `OrderAdapter.kt`.

**Almacenamiento local:** `SessionManager.kt` usa `SharedPreferences` para sesión, rol, datos básicos de perfil, preferencias de primer inicio y algunos datos locales. No se encontró una base de datos local para catálogo, pedidos o sincronización offline.

## 4. Manejo de errores y sincronización

- `ApiErrorParser.kt` traduce fallos de conexión, timeout y errores HTTP 5xx; para respuestas JSON intenta mostrar mensajes de error filtrando diagnósticos técnicos.
- En varios flujos, un **401** limpia la sesión y redirige al login. Algunos **404** se presentan como lista vacía o endpoint aún no disponible.
- Las pantallas muestran estados de carga, error, vacío y reintento; catálogo usa además una política de reintentos de Volley. Login y catálogo observan el estado de conectividad.
- Validación local: login exige correo y contraseña no vacíos; registro exige campos y coincidencia de contraseñas; producto exige nombre, precio y stock válidos, y comprueba tipo y tamaño máximo de imagen (10 MB). El formulario no sustituye la validación del servidor.
- En pedidos, el cliente debe tener sesión y al menos un componente seleccionado; se comprueba que los IDs de producto sean numéricos y se evita duplicar el envío simultáneo. `BuildChecker.kt` define controles de armado, pero no encontré referencias a ese helper desde las pantallas.
- Al volver de editar/crear producto, `ProductActivity` recarga catálogo si recibe `RESULT_OK`. `MyOrdersActivity`, `AdminOrdersActivity` y `NotificationsActivity` vuelven a consultar en `onResume()`. El detalle del pedido recarga inicialmente y luego actualiza el estado del cliente.

## 5. Fragmentos clave de código

### Contrato real de producto (Volley, no interfaz Retrofit)

La aplicación resuelve alta/edición con `JsonObjectRequest`; el borrado se implementa en otra llamada como `StringRequest`.

```kotlin
val method = if (isEditing) Request.Method.PUT else Request.Method.POST
val url = ApiConfig.BASE_URL + ApiConfig.PRODUCTOS +
    if (isEditing) "/${product?.id}" else ""

val request = object : JsonObjectRequest(
    method, url, body,
    { finishSave(isEditing) },
    { error ->
        saveButton.isEnabled = true
        if (ApiErrorParser.isUnauthorized(error)) expireSession()
        else showError(ApiErrorParser.message(error))
    }
) {
    override fun getHeaders(): MutableMap<String, String> = protectedHeaders()
    override fun getBodyContentType(): String = "application/json; charset=utf-8"
}
requestQueue.add(request)
```

Rutas CRUD observadas: `GET /productos`, `POST /productos`, `PUT /productos/{id}` y `DELETE /productos/{id}`. La configuración de nombres y URL está en `ApiConfig.kt`.

### Configuración de red real

No hay conversor JSON de Retrofit: Volley procesa JSON y las Activities crean una cola de solicitudes.

```kotlin
object ApiConfig {
    const val BASE_URL =
        "https://apstivigil.edu.pe/2026/disenoweb/nocturno/202648/tienda/public/api/mobile/v1/"
    const val LOGIN = "login"
    const val LOGOUT = "logout"
    const val PRODUCTOS = "productos"
    const val CATEGORIAS = "categorias"
    const val PRODUCT_IMAGE_UPLOAD = "productos/imagen"
}
```

### Consumo desde una Activity con respuesta y error

Este patrón de login muestra el manejo de respuesta y el uso de `ApiErrorParser` ante fallos:

```kotlin
val request = object : JsonObjectRequest(
    Request.Method.POST,
    ApiConfig.BASE_URL + ApiConfig.LOGIN,
    body,
    { response ->
        progress.visibility = View.GONE
        val role = response.optString("rol")
        val isSupportedRole =
            sessionManager.isAdminRole(role) || sessionManager.isCustomerRole(role)
        if (!isSupportedRole) {
            showError("La cuenta no tiene un rol habilitado para la aplicación.")
        } else {
            // Se valida el token y se guarda la sesión antes de navegar.
        }
    },
    { error ->
        progress.visibility = View.GONE
        loginErrorWasConnectivity = ApiErrorParser.isConnectivityError(error)
        showError(ApiErrorParser.message(error))
    }
) {
    override fun getHeaders(): MutableMap<String, String> = mutableMapOf(
        "Content-Type" to "application/json",
        "Accept" to "application/json"
    )
}
requestQueue.add(request)
```

### Enlace clave del adaptador de catálogo

`ProductAdapter.kt` delega las acciones a callbacks que implementa la pantalla del catálogo:

```kotlin
override fun onCreateViewHolder(
    parent: ViewGroup, viewType: Int
): ProductViewHolder {
    val view = LayoutInflater.from(parent.context)
        .inflate(R.layout.item_product, parent, false)
    view.pressScale()
    return ProductViewHolder(
        view, imageLoader,
        { product -> onProductClick(product) },
        { product -> onEditClick(product) },
        { product -> onDeleteClick(product) }
    )
}

override fun onBindViewHolder(holder: ProductViewHolder, position: Int) {
    holder.bind(visibleProducts[position], adminMode)
}
```

**Conclusión para el informe:** conviene describir la capa de red como **Volley con solicitudes JSON y multipart**, no como Retrofit; documentar Retrofit/Gson o fragmentos con anotaciones sería atribuir al proyecto componentes que no están implementados.