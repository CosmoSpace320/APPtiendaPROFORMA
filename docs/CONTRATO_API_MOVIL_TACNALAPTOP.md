# Contrato esperado de la API movil TACNALAPTOP

Este documento registra las rutas que consume la aplicacion Android. La URL base esta en `ApiConfig.kt`:

`https://apstivigil.edu.pe/2026/disenoweb/nocturno/202648/tienda/public/api/mobile/v1/`

La app usa Volley. Las rutas protegidas requieren `Authorization: Bearer <token>` y aceptan `application/json`, salvo la carga/lectura de vouchers. Los flujos nuevos se implementaron de acuerdo con el contrato compartido para la app, pero este documento no confirma que cada endpoint ya este desplegado o probado en el servidor.

## Contrato existente de catalogo y sesion

| Metodo y ruta | Acceso | Forma esperada |
|---|---|---|
| `POST /login` | Publico | JSON `{ "email": "...", "password": "..." }`; respuesta `status`, `token`, `rol` y `user` con `id`, `username`, `email`. |
| `POST /register` | Publico, asumido por la app | Android envia `{ "username": "...", "email": "...", "password": "..." }` y espera `status: "success"`. Confirmar ruta, campos, validaciones y respuesta con el backend CI4; no hay una especificacion de registro disponible. |
| `POST /logout` | Bearer | Revoca el token actual. |
| `GET /productos` | Publico | Arreglo JSON directo de productos. Algunos campos opcionales pueden ser `null`. |
| `GET /categorias` | Publico | Arreglo JSON directo de categorias. |
| `POST /productos`, `PUT /productos/{id}`, `DELETE /productos/{id}` | Admin Bearer | CRUD existente desde la pantalla/formulario de producto. |

`ApiConfig.kt` se conserva como configuracion de estas rutas y de subida de imagen de productos. Las rutas comerciales adicionales se mantienen en `MobileApiRoutes`.

## Respuestas comunes para las rutas comerciales

Los endpoints de pedidos, notificaciones y usuario esperan JSON con `status: "success"` y la carga util bajo `data`. Las listas esperan `data` como arreglo y pueden incluir `meta.total`. Los errores usan, cuando esta disponible:

```json
{
  "status": "error",
  "error": {
    "code": "error_code",
    "message": "Mensaje legible",
    "details": {
      "fields": {}
    }
  }
}
```

Un HTTP 401 limpia la sesion Android y redirige al login. Una lista vacia debe responder exitosamente con `data: []` y `meta.total: 0`. Si una ruta nueva aun no esta desplegada y devuelve 404, la app presenta un estado vacio o un mensaje de funcion no disponible; no sustituye la respuesta con datos de ejemplo.

## Sesion, pedidos y vouchers

Todas estas operaciones requieren Bearer, salvo que el backend indique otra politica:

| Metodo y ruta | Uso y cuerpo |
|---|---|
| `GET /me` | Usuario actual en `data`, con `id`, `username`, `email` y `rol`. |
| `GET /pedidos` | Lista de pedidos del usuario actual en `data`. |
| `POST /pedidos` | Crea pedido. JSON: `{ "items": [{ "id_producto": 1, "cantidad": 1 }], "metodo_pago": "yape", "notas": "" }`. La respuesta debe incluir el pedido creado en `data`. |
| `GET /pedidos/{id}` | Detalle del pedido en `data`. |
| `GET /pedidos/{id}/estado` | Estado actual en `data.estado`; opcionalmente `data.estado_label`. |
| `POST /pedidos/{id}/cancelar` | Solicita cancelacion; cuerpo JSON vacio `{}`. |
| `POST /pedidos/{id}/voucher` | Sube multipart con el archivo de imagen en el campo `imagen`. |
| `GET /pedidos/{id}/voucher` | Devuelve el archivo de imagen del voucher; se solicita con Bearer y `Accept: image/*`. |
| `GET /admin/pedidos` | Bandeja de pedidos para admin, arreglo en `data`. |
| `GET /admin/pedidos/pendientes-pago` | Pedidos con pago pendiente; arreglo en `data` y total de pendientes en `meta.total`. |
| `GET /admin/pedidos/{id}` | Detalle administrativo del pedido y datos del voucher en `data`. |
| `POST /admin/pedidos/{id}/confirmar-pago` | Confirma el pago; cuerpo `{}`. |
| `POST /admin/pedidos/{id}/rechazar-pago` | Observa/rechaza el pago; JSON `{ "motivo": "..." }`. |
| `POST /admin/pedidos/{id}/estado` | Cambia estado; JSON `{ "estado": "..." }`. |

Los detalles de pedido consumen `id`, `codigo`, `estado`, `estado_label`, `total`, `metodo_pago`, `voucher_url`, `motivo_rechazo`, `creado_en`, `actualizado_en`, `cliente` (`nombre`, `email`) e `items`. Cada item usa `id_producto`, `nombre`, `imagen`, `cantidad`, `precio_unitario` y `subtotal`.

## Notificaciones

| Metodo y ruta | Uso y cuerpo |
|---|---|
| `GET /notificaciones` | Lista en `data`; cada elemento usa `id`, `tipo`, `titulo`, `mensaje`, `id_referencia`, `leida` y `creado_en`. |
| `GET /notificaciones/conteo` | Conteo en `data.no_leidas`. |
| `POST /notificaciones/{id}/leer` | Marca una notificacion como leida; cuerpo `{}`. |
| `POST /notificaciones/leer-todas` | Marca todas como leidas; cuerpo `{}`. |

## Validacion pendiente

Antes de considerar estas funciones listas para produccion, probar en un entorno de CI4 que cada ruta, metodo, rol, cuerpo, codigos HTTP y forma de respuesta coincidan con este contrato. En particular, validar autorizacion de vouchers, transiciones de estado y respuestas 401/403/404/409/422. Las pantallas vacias para 404 son tolerancia de despliegue, no sustituyen implementar el endpoint correspondiente.
