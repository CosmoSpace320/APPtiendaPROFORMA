# Informe técnico del sistema web y API REST — TacnaLaptop

## Alcance y fuentes

Este resumen se basa en los archivos del repositorio. La URL base de producción y el estado de la base remota no se verificaron durante esta inspección. El dump incluido, `if0_43527224_Tacnalaptop.sql`, contiene 25 tablas y registra migraciones hasta `2026-11-13-000001_AddBrandAndModelToProducts`. La API móvil también usa la migración `2026-11-25-000001_AddMobileOrderFieldsAndNotifications.php`, que agrega seis columnas a `pedidos` y crea `notificaciones`; esos cambios no constan en el dump. El anexo SQL representa el esquema del dump más esa migración móvil, sin los datos insertados.

## 1. Contexto y roles

**Sistema:** TacnaLaptop, aplicación de comercio electrónico para catálogo de laptops, computadoras, componentes y periféricos. Según los módulos implementados, resuelve el flujo de consulta y compra en línea y centraliza la gestión de productos, pedidos y clientes; el repositorio no contiene una declaración formal de misión o problema empresarial.

**Módulos implementados:** catálogo público, búsqueda y detalle de productos; carrito y checkout; pago manual Yape y comprobantes; autenticación y registro web; perfil, direcciones y preferencias de pago del cliente; panel administrativo de productos, categorías, secciones, banners, usuarios, pedidos, reclamaciones y reportes; API REST `/api/v1`; API móvil `/api/mobile/v1` con catálogo, perfil, direcciones, pedidos, vouchers y notificaciones.

**Roles:** `usuarios.rol` usa `admin` y `usuario` (ENUM en el dump). CodeIgniter Shield usa los grupos `admin` y `user`; `ShieldAccountSyncService` sincroniza `usuario` con `user`. El inicio de sesión móvil devuelve `rol: "admin"` o `"user"`.

## 2. Base de datos MySQL

### Tablas presentes en el dump

El anexo SQL contiene `CREATE TABLE`, claves primarias, índices, claves únicas y las claves foráneas que están declaradas en el dump, sin sentencias `INSERT` ni datos personales.

| Grupo | Tablas |
|---|---|
| Cuenta y Shield | `usuarios`, `users`, `auth_groups_users`, `auth_identities`, `auth_logins`, `auth_permissions_users`, `auth_remember_tokens`, `auth_token_logins`, `usuario_shield` |
| Comercio | `productos`, `categorias`, `carrito`, `pedidos`, `pedido_detalles`, `pedido_productos`, `direcciones`, `metodos_pago`, `metodos_pago_cliente`, `sesiones` |
| Catálogo y contenido | `banners_portada`, `secciones_productos`, `seccion_producto` |
| Operación y framework | `reclamaciones`, `migrations`, `settings` |

Son 25 tablas en el dump. La migración móvil añade una tabla 26, `notificaciones`. Para cumplir el detalle de todas las columnas, tipos, PK, índices y FKs sin duplicar centenares de líneas, consultar el SQL DDL limpio: [esquema_mysql_tacnalaptop_limpio.sql](docs/anexos/esquema_mysql_tacnalaptop_limpio.sql). Es un script de estructura para base vacía, no una copia de respaldo con registros.

El script agrega al esquema las columnas móviles de `pedidos`: `tipo_entrega`, `id_direccion`, `metodo_pago`, `motivo_rechazo`, `pago_confirmado_por`, `pago_confirmado_en`; y crea `notificaciones`. No inventa FKs para estos campos: la migración de origen no las declara. Revisar la diferencia entre este DDL y la BD desplegada antes de ejecutarlo en un servidor con datos.

## 3. Endpoints de la API REST

**Base URL:** `{BASE_URL}`. El valor predeterminado local visible en `app/Config/App.php` es `http://localhost:8080/`; no es evidencia de la URL remota. Los endpoints administrativos de `/api/v1` requieren una sesión web Shield de administrador y token CSRF. Las rutas privadas móviles requieren `Authorization: Bearer <token>`; las rutas administrativas móviles requieren además rol admin.

### API REST web `/api/v1`

Los recursos de productos y categorías están registrados en `app/Config/Routes.php`. Los cuerpos se envían como objeto JSON salvo que el cliente necesite otra representación. `PATCH` acepta campos parciales; `PUT` sigue las validaciones completas del controlador.

| Método | URL | Descripción | Entrada | Respuesta |
|---|---|---|---|---|
| GET | `{BASE_URL}/api/v1/productos` | Lista productos, orden descendente por id. | Sin cuerpo. | `200 {"data":[{...}]}` |
| GET | `{BASE_URL}/api/v1/productos/{id}` | Lee un producto. | `id` numérico en ruta. | `200 {"data":{...}}`; `404 {"error":"No se encontró el producto solicitado."}` |
| POST | `{BASE_URL}/api/v1/productos` | Crea producto. | `nombre`, `precio`, `stock` obligatorios; `marca`, `modelo`, `imagen`, `descripcion`, `id_categoria` opcionales. | `201 {"data":{...}}`; `422` validación; `404` categoría ausente; `500` persistencia. |
| PUT/PATCH | `{BASE_URL}/api/v1/productos/{id}` | Actualiza producto. | PUT acepta todos los campos editables; PATCH al menos uno. Campos permitidos iguales a creación. | `200 {"data":{...}}`; `404` producto/categoría ausente, `422` validación, `500` persistencia. |
| DELETE | `{BASE_URL}/api/v1/productos/{id}` | Elimina producto si no tiene relaciones. | `id` en ruta. | `204` sin cuerpo; `404` no existe; `409 {"error":"No se puede eliminar un producto con registros relacionados."}` |
| GET | `{BASE_URL}/api/v1/categorias` | Lista categorías. | Sin cuerpo. | `200 {"data":[{...}]}` |
| GET | `{BASE_URL}/api/v1/categorias/{id}` | Lee categoría. | `id` en ruta. | `200 {"data":{...}}`; `404` no existe. |
| POST | `{BASE_URL}/api/v1/categorias` | Crea categoría. | `nombre` obligatorio; `id_padre` opcional. | `201 {"data":{...}}`; `422` validación/jerarquía; `404` padre inexistente; `500` persistencia. |
| PUT/PATCH | `{BASE_URL}/api/v1/categorias/{id}` | Actualiza categoría. | `nombre`, `id_padre`; PATCH permite enviar campos parciales. | `200 {"data":{...}}`; `404`, `409` conflicto de jerarquía, `422` validación, `500` persistencia. |
| DELETE | `{BASE_URL}/api/v1/categorias/{id}` | Elimina categoría sin dependencias. | `id` en ruta. | `204` sin cuerpo; `404` no existe; `409` si tiene productos, banners, secciones o subcategorías. |

Productos: `nombre` string 3–200; `precio` numérico entre 0 y 99,999,999.99; `stock` natural; `marca`/`modelo` hasta 100; `imagen` hasta 255; `id_categoria` entero natural positivo y existente. Categorías: `nombre` 3–100 y `id_padre` opcional existente; se limita la jerarquía a una categoría raíz y un nivel de subcategoría.

Formato de errores de la API web (`ApiInputTrait`), ejemplos:

```json
{"error":"El JSON contiene campos no permitidos.","details":{"campos":["campo_invalido"]}}
```

```json
{"error":"No se encontró el producto solicitado."}
```

Los códigos usados incluyen 400 (JSON inválido), 401 (sin sesión), 403 (sin permisos), 404, 409 (conflicto), 422 (validación) y 500 (persistencia). Un DELETE exitoso devuelve 204 y cuerpo vacío.

### API móvil `/api/mobile/v1`

| Método | URL | Descripción / entrada | Respuesta JSON de éxito |
|---|---|---|---|
| POST | `{BASE_URL}/api/mobile/v1/login` | Inicia sesión. JSON: `{"email":"...","password":"..."}`. | 200 `{"status":"success","token":"...","rol":"admin|user","user":{"id":1,"username":"...","email":"..."}}` |
| POST | `{BASE_URL}/api/mobile/v1/logout` | Revoca el token actual; Bearer requerido. | 200 `{"status":"success","message":"Sesión móvil cerrada correctamente."}` |
| GET | `{BASE_URL}/api/mobile/v1/productos` | Catálogo activo público. | 200 array de productos: `[{ "id":1,"nombre":"...","marca":null,"modelo":null,"precio":1.0,"stock":1,"descripcion":null,"imagen":null,"id_categoria":null,"categoria":null,"activo":1 }]` |
| GET | `{BASE_URL}/api/mobile/v1/productos/{id}` | Detalle de producto activo. | 200 `{"status":"success","data":{...}}` |
| GET | `{BASE_URL}/api/mobile/v1/categorias` | Lista pública de categorías. | 200 array de `{"id":1,"nombre":"...","id_padre":null}` |
| POST | `{BASE_URL}/api/mobile/v1/productos` | Admin crea; JSON o multipart. Multipart usa `imagen`. | 201 `{"status":"success","data":{producto}}` |
| PUT | `{BASE_URL}/api/mobile/v1/productos/{id}` | Admin actualiza campos de producto por JSON. | 200 `{"status":"success","data":{producto}}` |
| POST | `{BASE_URL}/api/mobile/v1/productos/{id}/imagen` | Admin actualiza producto e imagen; multipart, archivo `imagen`. | 200 `{"status":"success","data":{producto}}` |
| DELETE | `{BASE_URL}/api/mobile/v1/productos/{id}` | Admin elimina si no hay relaciones. | 200 `{"status":"success","message":"Producto eliminado correctamente."}` |
| POST/PUT/DELETE | `{BASE_URL}/api/mobile/v1/categorias[/{id}]` | CRUD admin. POST/PUT JSON `nombre`, `id_padre` opcional. | POST 201 y PUT 200 `{"status":"success","data":{categoria}}`; DELETE 200 con mensaje. |
| GET/POST/PUT | `{BASE_URL}/api/mobile/v1/me` | Lee perfil; actualiza con JSON `username`, `documento` obligatorios y `telefono`, `password` opcionales. | `{"status":"success","data":{perfil}}` |
| POST | `{BASE_URL}/api/mobile/v1/me/avatar` | Actualiza con JSON `avatar_preset` (`azul`, `verde`, `violeta`) o multipart `imagen`. | `{"status":"success","data":{"avatar_url":"..."}}` |
| GET/POST | `{BASE_URL}/api/mobile/v1/me/direcciones` | Lista o crea dirección; POST JSON acepta `direccion` y otros campos como `distrito`, `ciudad`, `telefono`. | `{"status":"success","data":[...]}`; crear responde 201. |
| DELETE | `{BASE_URL}/api/mobile/v1/me/direcciones/{id}` | Elimina dirección propia. | `{"status":"success","message":"Dirección eliminada correctamente."}` |
| GET/POST | `{BASE_URL}/api/mobile/v1/pedidos` | Lista pedidos propios o crea pedido con JSON descrito abajo. | Lista `{"status":"success","data":[...]}`; crear 201 `{"status":"success","data":{pedido}}`. |
| GET | `{BASE_URL}/api/mobile/v1/pedidos/{id}` | Detalle propio. | `{"status":"success","data":{pedido}}` |
| GET | `{BASE_URL}/api/mobile/v1/pedidos/{id}/estado` | Consulta estado propio. | `{"status":"success","data":{"id":1,"codigo":"TL-00000001","estado":"pago_pendiente","estado_label":"Pago pendiente","creado_en":"..."}}` |
| POST | `{BASE_URL}/api/mobile/v1/pedidos/{id}/cancelar` | Cancela pedido propio en pago pendiente/rechazado. | `{"status":"success","data":{pedido}}` |
| POST | `{BASE_URL}/api/mobile/v1/pedidos/{id}/voucher` | Sube multipart en campo `imagen` (JPG/PNG/WEBP, máx. 5 MiB). | `{"status":"success","data":{pedido}}` |
| GET | `{BASE_URL}/api/mobile/v1/pedidos/{id}/voucher` | Obtiene archivo privado, Bearer; cliente dueño o admin. | Binario del voucher con HTTP 200, no JSON. |
| GET | `{BASE_URL}/api/mobile/v1/notificaciones` | Lee hasta 30 notificaciones propias. | `{"status":"success","data":[...]}` |
| GET | `{BASE_URL}/api/mobile/v1/notificaciones/conteo` | Conteo no leído. | `{"status":"success","data":{"no_leidas":0}}` |
| POST | `{BASE_URL}/api/mobile/v1/notificaciones/{id}/leer` | Marca notificación propia leída. | `{"status":"success","message":"Notificación marcada como leída."}` |
| POST | `{BASE_URL}/api/mobile/v1/notificaciones/leer-todas` | Marca todas las propias leídas. | `{"status":"success","message":"Notificaciones marcadas como leídas."}` |
| GET | `{BASE_URL}/api/mobile/v1/admin/pedidos` | Lista todos los pedidos (admin). | `{"status":"success","data":[...],"meta":{"total":1}}` |
| GET | `{BASE_URL}/api/mobile/v1/admin/pedidos/pendientes-pago` | Lista pedidos pendientes (admin). | Mismo formato de lista; filtra `pago_pendiente`. |
| GET | `{BASE_URL}/api/mobile/v1/admin/pedidos/{id}` | Detalle administrativo. | `{"status":"success","data":{pedido}}` |
| POST | `{BASE_URL}/api/mobile/v1/admin/pedidos/{id}/confirmar-pago` | Confirma pago pendiente con voucher. | `{"status":"success","data":{pedido}}` |
| POST | `{BASE_URL}/api/mobile/v1/admin/pedidos/{id}/rechazar-pago` | JSON obligatorio `{"motivo":"..."}` (3–1000 caracteres). | `{"status":"success","data":{pedido}}` |
| POST | `{BASE_URL}/api/mobile/v1/admin/pedidos/{id}/estado` | JSON `{"estado":"en_preparacion|listo_entrega|entregado"}` según transición. | `{"status":"success","data":{pedido}}` |

El cuerpo de creación de pedido móvil usa identificadores y cantidades; el servidor calcula precios y total:

```json
{
  "items": [{"id_producto": 12, "cantidad": 1}],
  "tipo_entrega": "delivery",
  "id_direccion": 3,
  "notas": "Entregar en recepción"
}
```

Errores móviles usan el formato común `{"status":"error","error":{"code":"...","message":"...","details":{...}}}` (details opcional). Ejemplo de validación HTTP 422:

```json
{"status":"error","error":{"code":"validation_error","message":"Los datos enviados no son válidos.","details":{"fields":{"email":"..."} }}}
```

Los errores posibles dependen de la ruta: 400 JSON/upload inválido, 401 falta token o token inválido, 403 cuenta/rol no autorizado, 404 recurso ausente, 409 conflicto/estado/stock, 413 archivo grande, 415 MIME no soportado, 422 validación y 500 persistencia/almacenamiento. `POST /api/mobile/v1/register`: **no existe** en `Routes.php`; el registro que existe es web `POST /registro/guardar`.

## 4. Arquitectura y seguridad

- **Framework y runtime:** `composer.lock` fija CodeIgniter Framework `v4.7.5` y Shield `v1.4.0`. `composer.json` requiere PHP `^8.2`; el CLI local inspeccionado es PHP `8.2.12`. Esto no verifica la versión del servidor de producción.
- **MVC:** rutas en `app/Config/Routes.php`; controladores web en `app/Controllers/`; API en `app/Controllers/Api/` y `app/Controllers/Api/Mobile/`; modelos en `app/Models/`; migraciones en `app/Database/Migrations/`.
- **Validación:** los modelos declaran `$allowedFields` para asignación masiva. Las reglas de entrada se aplican principalmente en controladores usando `validateData()` y validadores/helpers (`ApiInputTrait`, `MobileApiTrait`); los flujos API rechazan campos no permitidos y devuelven 422. Por ejemplo, `ProductoModel` permite campos como `nombre`, `marca`, `modelo`, `precio`, `stock`, `imagen`, `descripcion`, `id_categoria`, `popularidad`, `activo`; no declara reglas de validación en el modelo.
- **Sesión web y roles:** web utiliza Shield session y grupos `admin`/`user`, junto con filtros `AuthAdminFilter` y `AuthUsuarioFilter`; operaciones POST web y grupos de cuenta/admin aplican CSRF. El recurso `/api/v1` usa `ApiAdminFilter`, que exige sesión Shield y grupo admin, y el filtro CSRF.
- **Bearer móvil:** `ApiMobileTokenFilter` valida `Authorization: Bearer ...`; `ApiMobileAdminFilter` exige además usuario legacy activo con `usuarios.rol='admin'` y grupo Shield `admin`. Token Shield almacenado como identidad `access_token` en `auth_identities`; `logout` revoca el token presentado.
- **CSRF:** configuración en `app/Config/Security.php`, método session, header `X-CSRF-TOKEN`, vencimiento 7200 s y regeneración habilitada. El filtro no está global; aparece expresamente en rutas web y `/api/v1`. La API móvil usa Bearer y no declara filtro CSRF en esas rutas.
- **CORS:** `app/Config/Cors.php` define listas `allowedOrigins`, `allowedHeaders` y `allowedMethods` vacías. El alias `cors` existe en `app/Config/Filters.php`, pero no se aplica en `globals` ni en las rutas revisadas. Por tanto, el repositorio no configura una política CORS permisiva; el navegador no obtiene acceso cross-origin por una configuración explícita de esta app.
- **HTTPS:** `forcehttps` está configurado como filtro requerido global en `app/Config/Filters.php`. `app/Config/App.php` muestra el baseURL local `http://localhost:8080/`; despliegue debe tener `app.baseURL`/`baseURL` de producción HTTPS y la infraestructura/proxy debe reportar correctamente HTTPS. El archivo `public/.htaccess` contiene reglas de rewrite y pasa el header Authorization a PHP.
- **Base de datos:** `app/Config/Database.php` selecciona MySQLi; los datos de conexión están vacíos en el archivo PHP visible, por lo que se espera configuración del entorno. No incluir credenciales en el informe. La BD remota debe verificarse por separado.
- **Migraciones:** hay nueve migraciones de aplicación listadas. La tabla `migrations` del dump solo acredita hasta la migración del 13 de noviembre; la del 25 de noviembre define estructura requerida por móvil y debe comprobarse/aplicarse en el entorno destino.

## 5. Fragmentos clave de código

### Rutas centrales de las APIs (fragmento, 21 líneas)

Fuente: `app/Config/Routes.php`. Se muestra el registro web REST y el bloque de rutas públicas/protegidas móviles; otras rutas admin móvil están documentadas en la tabla de endpoints.

```php
$apiAdminOptions = [
    'controller' => 'Api\Categorias',
    'only'       => ['index', 'show', 'create', 'update', 'delete'],
    'placeholder' => '(:num)',
    'filter'     => ['apiAdmin', 'csrf'],
];
$routes->resource('api/v1/categorias', $apiAdminOptions);
$apiAdminOptions['controller'] = 'Api\Productos';
$routes->resource('api/v1/productos', $apiAdminOptions);

$routes->post('api/mobile/v1/login', 'Api\Mobile\AuthController::login');
$routes->get('api/mobile/v1/productos', 'Api\Mobile\Productos::index');
$routes->get('api/mobile/v1/categorias', 'Api\Mobile\Categorias::index');
$routes->group('api/mobile/v1', ['filter' => 'apiMobileToken'], static function ($routes): void {
    $routes->post('logout', 'Api\Mobile\AuthController::logout');
    $routes->get('me', 'Api\Mobile\PerfilController::getMe');
    $routes->post('pedidos', 'Api\Mobile\PedidosController::create');
    $routes->get('pedidos', 'Api\Mobile\PedidosController::index');
    $routes->post('pedidos/(:num)/voucher', 'Api\Mobile\PedidosController::uploadVoucher/$1');
});
```

### CRUD de creación de producto (fragmento, 20 líneas)

Fuente: `app/Controllers/Api/Productos.php`, método `create`. El controlador valida, inserta con `ProductoModel` y responde 201 con el recurso.

```php
$data = [
    'nombre' => $payload['nombre'],
    'marca' => $payload['marca'] ?? null,
    'modelo' => $payload['modelo'] ?? null,
    'precio' => $payload['precio'],
    'stock' => (int) $payload['stock'],
    'imagen' => $payload['imagen'] ?? 'default.png',
    'descripcion' => $payload['descripcion'] ?? null,
    'id_categoria' => $this->isNullOrEmpty($payload['id_categoria'] ?? null) ? null : (int) $payload['id_categoria'],
];
try {
    $id = $this->model->insert($data);
    if (!$id) {
        log_message('error', 'No se pudo crear un producto mediante la API.');
        return $this->apiError('No se pudo guardar el producto.', 500);
    }
} catch (DatabaseException $exception) {
    log_message('error', 'Error de base de datos al crear producto por API: {exception}', [
        'exception' => $exception->getMessage(),
    ]);
    return $this->apiError('Ocurrió un error al guardar el producto.', 500);
}
return $this->respondCreated(['data' => $this->model->find((int) $id)]);
```

### Modelo y campos permitidos (fragmento, 17 líneas)

Fuente: `app/Models/ProductoModel.php`. `$allowedFields` define el conjunto de columnas que Model acepta al insertar/actualizar; la validación HTTP reside en el controlador.

```php
class ProductoModel extends Model
{
    protected $table = 'productos';
    protected $primaryKey = 'id';

    protected $allowedFields = [
        'nombre',
        'marca',
        'modelo',
        'precio',
        'stock',
        'imagen',
        'descripcion',
        'id_categoria',
        'popularidad',
        'activo',
    ];
}
```

### Artefactos de referencia

- Auditoría específica de la API móvil: [AUDITORIA_API_MOVIL_REAL.md](AUDITORIA_API_MOVIL_REAL.md).
- Esquema DDL sin datos: [docs/anexos/esquema_mysql_tacnalaptop_limpio.sql](docs/anexos/esquema_mysql_tacnalaptop_limpio.sql).
- Rutas: `app/Config/Routes.php`; filtros: `app/Config/Filters.php`, `app/Filters/ApiAdminFilter.php`, `app/Filters/ApiMobileTokenFilter.php`, `app/Filters/ApiMobileAdminFilter.php`.
- Controladores REST: `app/Controllers/Api/Productos.php`, `app/Controllers/Api/Categorias.php`; entradas y errores: `app/Controllers/Api/ApiInputTrait.php`.
- Modelos: `app/Models/ProductoModel.php`, `app/Models/CategoriaModel.php`, `app/Models/PedidoModel.php`.
- Base/migraciones: `if0_43527224_Tacnalaptop.sql`, `app/Database/Migrations/`.
