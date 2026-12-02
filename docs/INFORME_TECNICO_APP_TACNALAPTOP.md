# Informe tecnico: aplicacion movil TACNALAPTOP

## 1. Proposito

Aplicacion Android nativa para consultar el catalogo de productos de TACNALAPTOP desde una API REST construida con CodeIgniter 4. El catalogo es publico; las funciones de cliente y administracion se habilitan segun el rol de la sesion. Los flujos de pedidos, vouchers y notificaciones usan Volley contra las rutas del contrato movil; su disponibilidad real depende de que esas rutas esten desplegadas en el servidor. La app ya no incluye el flujo de proformas.

Este informe describe el estado del proyecto Android revisado. No certifica el estado interno ni las rutas actualmente desplegadas en el servidor CI4.

## 2. Tecnologias y estructura

- Android nativo con Kotlin y layouts XML.
- Actividades Android para catalogo, detalle, login y formulario de producto.
- Volley para solicitudes HTTP y carga de imagenes remotas.
- AndroidX WebKit para servir assets locales dentro de un visor WebView.
- three.js 0.187.0, `GLTFLoader` y utilidades empaquetadas localmente para escenas GLB sin CDN.
- `RecyclerView` para presentar listas.
- `SharedPreferences` para persistir la sesion.
- JSON para operaciones usuales de API; multipart para enviar una imagen seleccionada.
- AndroidX Dynamic Animation para el menu en perspectiva.
- Minimo Android configurado: API 24. SDK de compilacion y destino: 37.

Componentes principales:

| Componente | Responsabilidad |
|---|---|
| `ProductActivity` | Catalogo, busqueda, refresco, acceso/logout y acciones CRUD de administracion. |
| `UserPanelActivity` / `AdminPanelActivity` | Perfil del cliente y resumen de operaciones del administrador. |
| `ProductAdapter` | Presentacion y filtrado de productos; muestra Editar/Eliminar si la sesion es admin. |
| `ProductDetailActivity` | Datos del producto y productos relacionados por categoria. |
| `ProductFormActivity` | Validacion de formulario, categorias, seleccion de foto y creacion/edicion. |
| `LoginActivity` | Autenticacion contra la API y comprobacion del rol. |
| `RegisterActivity` | Validacion de campos y envio de una cuenta cliente a `POST /register`; requiere confirmar el contrato en CI4. |
| `SplashActivity` / `LiquidWaveView` | Identidad de lanzamiento y drenado visual antes de la navegacion inicial. |
| `WelcomeFirstRunActivity` / `RoleWelcomeActivity` | Bienvenida inicial y bienvenida posterior al login, adaptada por rol. |
| `MyOrdersActivity` / `AdminOrdersActivity` | Listas de pedidos del cliente y bandeja administrativa desde la API. |
| `OrderDetailActivity` | Detalle, estado, cancelacion, carga de voucher y cambio de estado administrativo. |
| `AdminVoucherReviewActivity` | Consulta de voucher y confirmacion/rechazo de pago desde la API. |
| `BuildPcActivity` | Seleccion de componentes reales, cantidades, resumen de configuracion y pedido directo por Yape. |
| `PcCompatibilityBrain` | Motor heuristico v2.0.0 cargado desde `assets/data/pc_compatibility_rules.json`: sockets, RAM, iGPU, watts, BIOS, formatos, M.2, holguras, conectores y recomendaciones no bloqueantes. |
| `NotificationsActivity` | Consulta de notificaciones, conteo y marcado como leidas. |
| `CommerceModels` / `MobileApiRoutes` | Modelos y rutas para los flujos comerciales descritos en el contrato movil. |
| `Motion` y `ui/motion` | Feedback al tocar, movimiento reducido, escenas de bienvenida y efectos de UI. |
| `NetworkMonitor` / `NetworkStatusBannerController` | Observacion de conectividad y estado visual de desconexion/reconexion. |
| `PerspectiveGestureFrameLayout` / `PerspectiveMenuController` | Filtrado del gesto horizontal del borde y apertura del menu con perspectiva. |
| `PcStageView` | Escenario three.js local para ensamblado y modelos individuales; muestra loader mientras carga y PNG si falla WebGL. |
| `AmbientGlassBackdropView` / `ThreeDotsLoaderView` | Fondo Ice Liquid Glass y estado visual de carga 3D, con loops detenidos al pausar. |
| `Product` / `Category` | Modelos usados en la interfaz. |
| `ApiConfig` | URL base y nombres de rutas de la API. |
| `SessionManager` | Persistencia y lectura de token, rol y datos del usuario. |
| `ApiErrorParser` | Lectura de mensajes y errores de validacion JSON. |
| `MultipartJsonRequest` | Construccion y envio del cuerpo multipart con archivo. |

## 3. Funcionalidades implementadas

### Catalogo publico

Al abrir y al volver a la pantalla principal, la app solicita `GET /productos`. La respuesta esperada es un arreglo JSON directo. Convierte cada elemento a `Product`, admitiendo campos opcionales nulos como marca, modelo, descripcion, imagen, categoria e id de categoria. Mientras carga, muestra progreso; si la respuesta esta vacia, muestra el estado vacio. La lista se puede refrescar manualmente.

El catalogo incluye busqueda local por nombre, marca, modelo y categoria. Mantiene el conjunto filtrado en memoria y presenta hasta 12 productos por pagina, con controles anterior/siguiente y retorno al inicio de la cuadricula al cambiar de pagina. La paginacion es local: reduce las tarjetas e imagenes visibles simultaneamente, pero `GET /productos` sigue descargando el arreglo completo mientras la API no ofrezca paginacion de servidor. Las imagenes con URL se cargan mediante Volley; cuando no hay URL disponible se muestra una alternativa textual de categoria.

La pantalla tambien tiene un selector ancho de categorias con conteos basados en los productos recibidos. No presenta carrusel de destacados ni usa una llamada aparte para destacar productos. Los filtros y la busqueda se aplican instantaneamente, sin animar el reordenamiento de la lista. El hero y el titulo colapsan al desplazar productos; la busqueda y el selector quedan fijos.

El boton `Categorías` abre una lista alfabética con conteos basados en los productos recibidos. El filtro usa el id de categoria cuando existe y cae a nombre normalizado cuando el id falta. Una categoria vacia muestra `No hay productos en esta categoría` y permite volver a todos sin reiniciar la actividad.

La barra superior separa el boton de menu lateral de la pildora de perfil; esta abre el login para invitados y el panel adecuado para cada rol. El menu del invitado ofrece solo catalogo, armado de PC e inicio de sesion. El cliente ve catalogo, pedidos, armado y cierre; el administrador ve catalogo, notificaciones, pedidos de clientes, alta de producto y cierre. El hero/titulo colapsa con `AppBarLayout` y la busqueda/categorias permanecen visibles. Tocar el logo limpia el buscador y categoria, cierra el menu y vuelve al inicio de la cuadrícula.

Al perder conectividad muestra un aviso y conserva los productos ya cargados. Al recuperarla, solicita de nuevo productos y categorias; el usuario tambien puede reintentar manualmente. El error y el boton de reintento se presentan en el estado central cuando no hay productos, evitando repetir el aviso como banner y como estado de lista. El boton de actualizar solicita productos y categorias. Las solicitudes del catalogo tienen timeout de 10 segundos y hasta dos reintentos de Volley.

### Detalle y relacionados

Al tocar un producto, la app abre una pantalla de detalle con nombre, marca, modelo, categoria, precio, stock, descripcion e imagen. Los productos relacionados se calculan localmente con los productos que ya estaban cargados y coinciden por id de categoria o, si no hay id, por nombre de categoria.

### Inicio y cierre de sesion

El login envia `POST /login` con `email` y `password`. Guarda la sesion si la respuesta tiene token y un rol admitido (`admin`, `user` o `usuario`). El token, rol, nombre de usuario, correo e id de usuario se guardan en `SharedPreferences`. La interfaz habilita controles CRUD solo para `admin`; el cliente accede a sus pedidos, notificaciones y constructor de PC.

Desde login se abre `RegisterActivity`, que valida username, email, password y confirmacion, y envia `POST /register` con `{ "username": "...", "email": "...", "password": "..." }`. Un `status: "success"` muestra confirmacion y devuelve al login; el endpoint y los campos deben verificarse con CI4, ya que el contrato disponible no documenta registro.

El cierre envia `POST /logout` con `Authorization: Bearer <token>`. Si el servidor confirma o devuelve 401, la app limpia la sesion; ante otros errores conserva la sesion y muestra el error. Despues del login se muestra una bienvenida por rol y se puede continuar al catalogo.

En el primer inicio, `SplashActivity` lleva a una bienvenida con opciones de iniciar sesion o explorar el catalogo. La eleccion se guarda localmente para omitir esa bienvenida en siguientes aperturas.

### Administracion de productos

La app muestra Crear, Editar y Eliminar unicamente cuando `SessionManager` considera que hay sesion admin. El backend debe volver a validar permisos en cada operacion: ocultar botones en Android no es una medida de seguridad del servidor.

- Crear sin foto: `POST /productos`, JSON.
- Editar sin foto: `PUT /productos/{id}`, JSON con todos los campos, incluyendo `activo`.
- Eliminar: `DELETE /productos/{id}`, con confirmacion previa.
- Categorias del formulario: `GET /categorias`; se agregan opciones reales a un selector con la opcion inicial "Sin categoria".
- Al volver del formulario, la actividad principal se reanuda y vuelve a cargar el catalogo.

El formulario valida nombre no vacio, precio numerico no negativo y stock entero no negativo. Los campos opcionales vacios se convierten en JSON `null` en el flujo JSON.

### Paneles personales

El panel del cliente consulta `GET /me`, permite seleccionar una foto local y guarda telefono/direccion en `SharedPreferences`. La foto seleccionada se presenta localmente; su subida a `POST /me/avatar` queda pendiente hasta que el backend publique y documente ese endpoint. El panel incluye accesos directos a pedidos y armado de PC.

El panel del administrador consulta el catalogo para contar productos activos y `GET /admin/pedidos/pendientes-pago` para el resumen de pagos. Tambien enlaza a alta de producto, pedidos y notificaciones. El contador de pedidos requiere que el endpoint administrativo este desplegado y accesible con Bearer.

### Pedidos, vouchers y notificaciones

El cliente consulta sus pedidos y notificaciones, revisa el detalle/estado de un pedido, puede cancelar cuando el estado lo permite y adjunta un voucher de imagen mediante multipart. El constructor selecciona productos reales del catalogo y los clasifica priorizando la categoria normalizada de la API; solo utiliza nombre, marca, modelo y descripcion cuando la categoria esta vacia. Esto evita mezclar gabinetes con refrigeracion o coolers con procesadores. Presenta un ensamblado local y envia directamente un pedido con metodo de pago `yape`, cantidades seleccionadas y `notas` vacias. Las proformas se retiraron de la aplicacion Android. El administrador consulta la bandeja de pedidos, revisa vouchers pendientes, confirma o rechaza pagos y actualiza estados. Las notificaciones se pueden marcar individualmente o en conjunto como leidas.

Las operaciones usan `Authorization: Bearer <token>` y esperan respuestas con `status: "success"` y datos dentro de `data`; las listas pueden incluir `meta.total`. Los codigos 401 limpian la sesion. Las rutas que aun devuelvan 404 se representan como estados vacios o avisos amigables, sin datos de muestra. La app no confirma que el backend este desplegado ni que las rutas respondan de extremo a extremo; el contrato esperado se documenta en `docs/CONTRATO_API_MOVIL_TACNALAPTOP.md`.

Los valores enviados desde el selector administrativo de estados son exactamente `pago_pendiente`, `pago_rechazado`, `pago_confirmado`, `preparando`, `en_camino`, `en_reparto`, `entregado` y `cancelado`. La lista esta centralizada en `OrderStatusContract` y cubierta por una prueba unitaria; confirmar que CI4 acepte estas mismas cadenas.

### Identidad visual y movimiento

La app inicia con un splash oscuro de marca, isotipo TACNALAPTOP y `LiquidWaveView`; luego dirige a la bienvenida inicial o al catalogo. El resto de pantallas principales adopta la paleta Ice Liquid Glass sobre `#F1F5FB`, con una vista ambiental de cuadricula y orbes. El menu lateral usa perspectiva y spring; las interacciones pulsables tienen feedback de escala. Se omiten animaciones decorativas cuando las animaciones del sistema estan desactivadas. El drenado termina con una franja inferior permanente de 22dp, conforme a la receta de movimiento.

`HeroAnimationView` presenta WebP animado en Android 9+ y GIF local de respaldo; movimiento reducido o un formato no disponible usa el PNG estatico. Las animaciones se pausan al salir de la actividad. El modelo de bienvenida inicial ocupa el 64 % superior y el modelo principal de bienvenida/login flota transparente sobre el fondo ambiental, sin callouts. En el catalogo, solo se interpreta como apertura un arrastre horizontal iniciado en el borde izquierdo; los toques y el desplazamiento vertical siguen llegando a los controles y a la lista.

### Visor de modelos 3D locales

`PcStageView` sirve `assets/3d/stage/` mediante AndroidX WebKit y carga three.js 0.187.0 sin CDN ni solicitudes externas. Las rutas de `parts_manifest.json` y `extras/` se resuelven desde `/assets/3d/`. Incluye los GLB clay del gabinete y piezas, ademas de modelos individuales para bienvenida (`flota_hardware`), panel admin (`consola_admin`) y estados de pedidos (`nucleo_carga`, `caja_pedido`, `router_senal`). Los cinco extras incorporan el clip `ciclo_4s`, reproducido con `AnimationMixer` al 85 % de velocidad; al pausar se detiene el mixer y con movimiento reducido no se inicia. La camara centra y encuadra automaticamente cada modelo individual con una distancia basada en el radio del modelo y oculta la mesa.

Durante la carga se muestra un loader de tres puntos; tras renderizar el primer cuadro, Android lo oculta y revela el WebView con una transicion de alpha de 180ms. Si falla WebGL, la carga o un asset local, `PcStageView` oculta el WebView y muestra el PNG de respaldo correspondiente, sin exponer URLs o mensajes tecnicos en pantalla. El constructor inicia con el gabinete abierto esquelético; al elegir un gabinete usa la variante resuelta (`negro`, `gamer_vidrio` o `gamer_vidrio_v2`) y reposiciona las piezas existentes sobre las anclas dinámicas del nuevo GLB. Los gabinetes gamer conservan vidrio semitransparente y reproducen `ciclo_4s` con `AnimationMixer` salvo movimiento reducido. Las cinco ranuras obligatorias internas pendientes (`placa`, `cpu`, `ram`, `ssd`, `psu`) se muestran como fantasmas naranja translúcidos; la GPU y el cooler son opcionales. La seleccion real sustituye el fantasma por la pieza opaca. El arrastre rota en horizontal y vertical, con limite superior en modo Escritorio y vista bajo la mesa en modo Libre 360°. La cantidad de RAM (1–4, limitada por ranuras reconocidas) y almacenamiento (1–2) actualiza el modelo y el precio. `PcCompatibilityBrain` carga el cerebro v2.0.0 de assets, aplica NFD y reglas por modelo/nombre/marca para CPU, e informa conflictos y recomendaciones con niveles naranja/amarillo sin confirmar compatibilidad real. Al elevar el borde inferior del catalogo, el overscroll sube la ola hasta el 42 % de pantalla y la devuelve al reposo en 180ms.

Los modelos clay y cinco modelos animados nuevos estan empaquetados en la app; tambien se incluyen cinco iconos 3D para el menu y los paneles. Las fuentes, rutas y licencias se detallan en [README_3D.txt](../app/src/main/assets/3d/README_3D.txt); revisar la licencia de cada modelo antes de incorporarlo o redistribuirlo.

### Seleccion de foto

El formulario abre el selector de contenido Android limitado a `image/*`, muestra una vista previa local y el nombre del archivo. No solicita permiso general de almacenamiento. Rechaza tipos MIME que no sean imagenes y archivos superiores a 10 MB.

Sin una nueva seleccion, el flujo JSON conserva la URL de imagen existente al editar. Con una foto nueva, Android envia campos y archivo mediante multipart, usando Bearer token:

- Crear con foto: `POST /productos`, multipart, archivo en campo `imagen`.
- Editar con foto: `POST /productos/{id}/imagen`, multipart, archivo en campo `imagen`.

**Importante:** estas dos formas de subida describen lo que la app esta configurada para enviar, no prueban que esas rutas existan en CI4. No se verifico la implementacion del backend ni una subida real en el servidor. La API debe recibir el archivo, validarlo y almacenarlo, y devolver/registrar una URL publica en `productos.imagen`. Hasta integrar ambas partes, esta funcion no se considera confirmada de extremo a extremo.

## 4. Configuracion de API conocida en Android

URL base configurada:

`https://apstivigil.edu.pe/2026/disenoweb/nocturno/202648/tienda/public/api/mobile/v1/`

Rutas de catalogo/login configuradas en `ApiConfig`: `login`, `logout`, `productos`, `categorias`. Las rutas comerciales adicionales se enumeran en `MobileApiRoutes` y en el contrato asociado: perfil `me`, pedidos, bandeja admin, voucher y notificaciones. Las solicitudes protegidas incluyen el token Bearer. Las solicitudes JSON indican `application/json` y aceptan respuestas JSON.

La URL es un valor del codigo Android; su presencia no garantiza que el servidor responda actualmente ni que cada ruta este publicada. Conviene verificar URL, metodos, autenticacion, respuesta y CORS solo si hay clientes web, antes de cerrar cualquier asesoria de integracion.

## 5. Seguridad y tratamiento de errores

- Permisos Android declarados: `INTERNET` y `ACCESS_NETWORK_STATE`.
- El token se conserva localmente con `SharedPreferences`; no hay en el codigo revisado un almacenamiento cifrado dedicado.
- El rol se comprueba en cliente para controlar la interfaz, pero la autorizacion efectiva debe imponerse en CI4.
- Los errores HTTP intentan extraer `error.message` y `error.details.fields`; si no hay JSON legible, presentan un mensaje alternativo.
- Los fallos de conectividad/DNS, timeout y HTTP 5xx se convierten en mensajes en espanol; las respuestas no JSON, URLs y mensajes que parecen excepciones tecnicas no se muestran literalmente.
- `NetworkMonitor` observa la red validada durante la vida visible de catalogo/login. Al recuperar conexion, el catalogo vuelve a consultar productos y categorias; el login solo descarta el mensaje de conectividad y no reenvia credenciales automaticamente.
- Un HTTP 401 en operaciones protegidas limpia sesion y conduce al login.
- No se identifico almacenamiento local persistente de catalogo para uso sin conexion.
- Los pedidos, notificaciones y vouchers no usan repositorios ni datos de demostracion; dependen de la API y su disponibilidad en servidor.
- La foto de perfil del cliente se conserva localmente; la carga remota `POST /me/avatar` no esta implementada hasta que exista contrato de backend.
- `PcCompatibilityBrain` carga el cerebro v2.0.0 desde assets y deduce datos técnicos desde texto libre; puede clasificar mal nombres incompletos o inusuales. No certifica compatibilidad de socket, BIOS, dimensiones, energía ni especificaciones. `Product.kt` permanece sin modificaciones.

Las animaciones ligeras UI del paquete se distribuyen en `app/src/main/res/raw/` como Animated WebP: `anim_cargando_armador`, `anim_yape_exito`, `anim_carrito_vacio` y `anim_hero_tienda`. `AnimatedWebpHelper.kt` decodifica fuera del hilo principal en API 28+, respeta `ANIMATOR_DURATION_SCALE`, reinicia al reanudar y detiene/libera el drawable al pausar, desmontar o destruir la vista. En API 24–27 usa una imagen estática de respaldo del primer cuadro. El armador presenta su cortina mientras `PcStageView` carga el modelo 3D y la oculta al emitir `onSceneReady`, con un timeout de seguridad de 3500 ms.

La pantalla de armado incluye navegación rápida a sus 8 secciones y modo de visor a pantalla completa. La cámara 3D permanece orbital libre 360°, admite rotación/pellizco manual y rango de zoom amplio, con caché GLB y resolución limitada a 1.5x. La mesa de roble solo se activa en `startFinalShowcase()`. Los consejos se reservan para el resumen final. RAM y almacenamiento admiten hasta dos unidades independientes; el total, el pedido y el cerebro consideran ambas unidades, y el visor monta hasta dos módulos RAM y dos unidades de almacenamiento.
- Los modelos de `modelos3D/tacnalaptop-kit-clay` y los cinco extras animados del kit de menus se empaquetan localmente con three.js 0.187.0; si falla una escena se usa el PNG de respaldo.
- El selector lee el archivo completo a memoria antes de enviarlo; para imagenes grandes o dispositivos limitados convendria reducir dimensiones/comprimir o subir por streaming.

## 6. Limites y cuestiones a confirmar

1. Verificar con el servidor CI4 que las rutas, campos, codigos HTTP y permisos del contrato esten desplegados y coincidan con lo que consume Android.
2. Confirmar que CI4 acepta multipart en las dos operaciones descritas, con campo `imagen`, y devuelve JSON de exito compatible.
3. Confirmar donde se guardan las imagenes, reglas de nombre/extension, limite de subida del hosting y URL publica.
4. Probar alta, edicion y borrado con una cuenta de prueba admin, mas respuestas 401/403/409/422. No se realizaron operaciones de escritura al servidor durante esta revision.
5. El endpoint de subida para editar difiere del `PUT /productos/{id}` normal; confirmar con el responsable del backend antes de desplegar.
6. El filtrado de productos relacionados solo usa el catalogo que la pantalla principal entrego al detalle, no una recomendacion de servidor.
7. El cliente maneja 404 como estado vacio/funcion no disponible para las nuevas rutas; confirmar que ese comportamiento sea el deseado en produccion.
8. La compilacion y pruebas se deben volver a ejecutar tras los cambios del kit animado y la paleta clara. La recuperacion ante perdida de internet, el gesto del menu, el paralaje, el movimiento reducido, el scroll colapsable y la carga/fallback de modelos aun deben validarse visualmente en un dispositivo real.

## 7. Linea de evolucion para una experiencia moderna

La evolucion debe conservar la identidad TACNALAPTOP y priorizar claridad, velocidad y accesibilidad, sin anadir complejidad visual innecesaria. La app ya incluye el splash, las bienvenidas, el catalogo con filtros, el encabezado colapsable, paneles por rol, armado 3D local y pedido directo; lo siguiente es validar estos flujos en dispositivo y contra un entorno de pruebas del backend.

### Experiencia de cliente

- Completar la validacion del encabezado colapsable en distintos tamanos de pantalla, junto con buscador, categorias y tarjetas de producto.
- Filtros utiles: categoria, rango de precio, disponibilidad y marca; orden por precio o nombre.
- Ficha de producto con galeria, precio destacado, estado de stock, especificaciones y productos relacionados.
- Estados de carga, error con accion de reintento, catalogo vacio y falta de imagen tratados de manera coherente.
- Navegacion clara entre catalogo, detalle, favoritos y cuenta; favoritos solo si existe una decision de producto sobre persistencia.

### Experiencia administrativa

- Separar claramente la vista de cliente de las acciones de administracion.
- Formularios con etiquetas persistentes, validacion junto al campo, indicador de envio y confirmacion accesible.
- Selector de imagen con recorte/compresion opcional y aviso de tamano; confirmar que el servidor devuelva la URL definitiva.
- Confirmacion para operaciones destructivas y manejo visible de fallos de red.

### Calidad tecnica

- Separar UI, estado, dominio y acceso a datos (por ejemplo, MVVM con repositorio) antes de que aumenten las pantallas.
- Evaluar corrutinas/Retrofit solo como una migracion planificada; no mezclar librerias de red sin necesidad.
- Usar almacenamiento seguro para credenciales de sesion y politica explicita de expiracion/renovacion del token.
- Evaluar paginacion de servidor y cache HTTP/datos solo cuando el contrato de la API defina parametros, conteos y estrategia de invalidacion para esas funciones.
- Reducir y validar imagenes en cliente y servidor; el servidor debe validar contenido real, no confiar solo en extension/MIME enviado por el telefono.
- Agregar pruebas unitarias de parseo/validacion y pruebas de integracion contra un entorno de pruebas; registrar errores sin guardar tokens ni datos sensibles.
- Mantener contraste, tamanos tactiles, escalado de texto, descripciones accesibles y soporte para diferentes tamanos de pantalla.

## 8. Texto breve para solicitar asesoria

> Estoy desarrollando TACNALAPTOP, una aplicacion Android nativa en Kotlin/XML que consume una API REST en CodeIgniter 4. Incluye catalogo publico, busqueda local, detalle, login de cliente/admin con token Bearer, CRUD de productos para admin, paneles por rol, constructor 3D offline y pedido directo por Yape. Los flujos de pedidos, vouchers y notificaciones usan Volley segun `docs/CONTRATO_API_MOVIL_TACNALAPTOP.md`; aun necesito verificar que esas rutas esten desplegadas y probarlas contra CI4. Quiero asesoramiento para validar el contrato, reforzar arquitectura/seguridad/confiabilidad y mejorar pruebas y diseno de interfaz, distinguiendo lo implementado en Android de lo confirmado en el servidor.
