# MASTER DESIGN & PRODUCT SPECIFICATION — TACNALAPTOP ANDROID


## 0. Tokens Visuales y Compatibilidad de Roles
- **Paleta Ice Liquid Glass:**
  - `bg_canvas_base`: `#F1F5FB` (fondo claro ambiental)
  - `glass_card_fill`: `#CCFFFFFF` (superficies translucidas)
  - `glass_card_elevated`: `#EBFFFFFF` (inputs, modales y menu)
  - `glass_border_white`: `#FFFFFF` con borde de `1.5dp`
  - `glass_border_subtle`: `#80CBD5E1`
  - `brand_blue`: `#1D63FF` | `brand_cyan`: `#0284C7`
  - `admin_emerald`: `#059669` | `danger_rose`: `#E11D48`
  - `text_primary`: `#0F172A` | `text_secondary`: `#475569`
- El splash conserva fondo oscuro de marca; el resto de pantallas principales usa fondo claro con orbes ambientales. El color de controles y barras de sistema debe mantener contraste con este fondo.
- **Radios y Espaciado:** `24dp` modales/sheets, `18dp` tarjetas de producto, `14dp` inputs/botones; márgenes laterales `16dp`, separación entre tarjetas `12dp`, altura táctil mínima `48dp`.
- **Normalización de Roles:** La API devuelve `"user"` o `"admin"` en `login`. `SessionManager` debe tratar tanto `"user"` como `"usuario"` como rol cliente.



## 1. Identidad de Marca y Logo
- **Nombre oficial:** `tacnalaptop` (siempre en minúsculas con un punto azul/cian al final) y eslogan `"Las mejores marcas a tu alcance"`.
- **Isotipo vectorial (`ic_tacnalaptop_logo.xml`):** Letra **"T" blanca redondeada** cruzada en diagonal por una **flecha geométrica azul** en trazos separados; en superficies claras se coloca sobre un respaldo azul.





## 2. Flujo Completo de Pantallas y Roles

### Pantalla 1: Splash Screen con Drenado Líquido (`SplashActivity`)
- Fondo `#0B0E14`. Anima la entrada de la **"T"** blanca y el cruce diagonal de la **flecha azul** con destello suave.
- Salida mediante vista personalizada `LiquidWaveView` (`Canvas` + `Path.cubicTo` + `ValueAnimator`): el fondo sólido se drena hacia abajo como agua y deja una **franja líquida curva permanente (`22dp`)** en el borde inferior de la pantalla siguiente.
- Control de flujo vía `SessionManager.isFirstRun()`:
  - Si es `true` $\rightarrow$ `WelcomeFirstRunActivity`.
  - Si es `false` $\rightarrow$ `ProductActivity`.

### Pantalla 2: Bienvenida de Primera Vez (`WelcomeFirstRunActivity`)
- Se muestra **solo la primera vez** que se abre la app tras instalarla.
- Fondo ambiental Ice Liquid Glass con escena 3D inclinada de hardware y movimiento lento en segundo plano.
- **2 botones inferiores:**
  1. `"Iniciar sesión"` $\rightarrow$ guarda `isFirstRun = false` y abre `LoginActivity`.
  2. `"Explorar catálogo"` $\rightarrow$ guarda `isFirstRun = false` y abre `ProductActivity` en modo público sin login.

### Pantalla 3: Bienvenida Animada Post-Login (`RoleWelcomeActivity`)
- Se muestra **cada vez que un usuario o administrador inicia sesión** correctamente en `LoginActivity`, antes de entrar al catálogo, con un botón inferior para continuar:
  - **Rol `usuario`:** Escena 3D de hardware en tonos azul/cian, mensaje `"¡Bienvenido a TacnaLaptop, [username]! Disfruta del catálogo completo y arma tu PC ideal"` y botón `"Continuar al Catálogo"`.
  - **Rol `admin`:** Escena 3D distinta en tonos esmeralda/azul, mensaje `"Bienvenido, Administrador — Centro de Control TacnaLaptop"` y botón `"Entrar al Panel"`.

### Pantalla 4: Catálogo Principal + Menú Lateral en Perspectiva (`ProductActivity`)
- **Barra superior fija:**
  - Izquierda: Botón circular `☰` que abre/cierra el **Menú Lateral en Perspectiva**.
  - Centro: Isotipo + `tacnalaptop.`.
  - Derecha: Píldora de perfil. Invitado: avatar + `Ingresar`; cliente/admin: avatar e identificador corto que abre su panel.
- **Opciones del Menú Lateral según Rol:**
  - **Invitado:** `Catálogo`, `Armar una PC` y `Iniciar sesión`.
  - **`user` / `usuario`:** `Catálogo`, `Mis Pedidos`, `Armar una PC` y `Cerrar sesión`.
  - **`admin`:** `Catálogo`, `Notificaciones`, `Bandeja de Pedidos de Clientes`, `Nuevo Producto (+)` y `Cerrar sesión`.
- **Contenido del Catálogo:**
  - Buscador instantáneo y un botón ancho `Categorías: Todos ▾`. El `BottomSheetDialog` ordena las categorías alfabéticamente y muestra conteos; el filtro compara ID o nombre normalizado y, si no hay resultados, ofrece `Ver todos`.
  - La cuadrícula de productos aparece directamente bajo la cabecera; no hay carrusel de destacados.
  - El `AppBarLayout` oculta el hero y el título al desplazar la cuadrícula; buscador y selector permanecen fijos. El catálogo muestra como máximo 12 productos por página, filtrando la lista completa en memoria. El logo superior limpia la búsqueda, reinicia la categoría y vuelve al inicio.



     - Para saber qué existe de verdad (y qué es solo objetivo de diseño), lee `docs/INFORME_TECNICO_APP_TACNALAPTOP.md` y `docs/CONTRATO_API_MOVIL_TACNALAPTOP.md`. `ApiConfig` conserva `login`, `logout`, `productos` y `categorias`; pedidos, vouchers Yape y notificaciones usan las rutas del contrato compartido. La app no debe inventar datos: ante listas vacías o rutas todavía no desplegadas, muestra estados vacíos y permite reintentar.

### Sistema 3D, carga y menu
- `PcStageView` sirve three.js y los GLB desde assets locales. Mientras carga, muestra tres puntos azules/cian; al primer cuadro renderizado hace fade de `180ms`. Al fallar WebGL, oculta la escena y muestra el PNG alternativo, sin texto tecnico.
- Los GLB del kit de menus reproducen el clip `ciclo_4s` con `AnimationMixer` a `timeScale = 0.85`; se pausa con la vista y se omite con movimiento reducido.
- `HeroAnimationView` usa WebP animado en Android 9+ y GIF local como alternativa; con movimiento reducido o error de decodificacion muestra el PNG estatico. En la bienvenida inicial ocupa el 64 % superior de la pantalla.
- Las bienvenidas y el login muestran los modelos sobre el fondo ambiental, sin velos rectangulares ni callouts. El constructor inicia con el gabinete abierto esquelético; al omitirlo conserva ese acabado y al elegirlo usa la variante negra. Las cinco ranuras obligatorias internas pendientes (`placa`, `cpu`, `ram`, `ssd`, `psu`) se muestran como fantasmas naranja suave; la GPU y el cooler son opcionales. La rotacion sigue el gesto directamente.
- El selector del armador clasifica primero por la categoría normalizada de la API; solo usa nombre, marca, modelo y descripción cuando la categoría viene vacía. Esto evita mezclar gabinetes con refrigeración o coolers con procesadores. CPU, placa y RAM se filtran además por socket/tipo inferidos, sin certificar compatibilidad eléctrica. Permite cantidades de RAM de 1–4 (limitadas por las ranuras reconocidas de la placa) y almacenamiento de 1–2. El modo Escritorio limita la inclinacion vertical; Libre 360° permite inspeccionar por debajo y atenúa la sombra de contacto.
- El armador carga el cerebro v2.0.0 desde `assets/data/pc_compatibility_rules.json`. Evalúa socket, potencia e iGPU de CPU solo con modelo, nombre y marca; incluye formato, M.2, canal Dual, BIOS, PSU, holguras, conectores y recomendaciones no bloqueantes. Los gabinetes pueden usar `gamer_vidrio` o `gamer_vidrio_v2`; al cambiar de gabinete se reponen las piezas sobre las anclas dinámicas y se reproduce `ciclo_4s` cuando el movimiento está habilitado.
- Las cuatro animaciones UI nuevas viven como Animated WebP en `res/raw/`: carga del armador, éxito Yape, estado vacío y hero de tienda. API 28+ usa `AnimatedImageDrawable` con decodificación fuera del hilo principal y parada según el ciclo de vida; API 24–27 muestra el primer cuadro con `BitmapFactory` sin iniciar loops.
- El armador usa una cámara orbital libre 360° sin alternador de escritorio. La mesa solo aparece en la presentación final; la barra superior ofrece pantalla completa y navegación rápida a las 8 secciones. Los avisos se muestran únicamente en el resumen final. RAM y almacenamiento permiten hasta 2 unidades cada uno, con controles para agregar/quitar la segunda.
- El catálogo mantiene búsqueda y categorías visibles al bajar y colapsa solo el hero/título. Presenta hasta 12 tarjetas por página, con filtros aplicados al conjunto completo recibido de la API; esta paginación es local y no reduce el JSON descargado. La ola alcanza la zona inferior al final de cada página y el `RecyclerView` reserva 116dp para no cubrir las últimas tarjetas.
- El catálogo eleva su ola inferior al overscroll al final de la lista; vuelve al reposo en 180 ms al soltar. Busqueda, filtros y cambios de cantidad permanecen instantáneos.
- Login enlaza al registro, que envia `POST /register` con username, email y password; confirmar que esos nombres de campo y la respuesta `status: success` coincidan con el backend desplegado.
- El fondo ambiental usa orbes azules/cian/indigo y una cuadricula tenue. Las superficies de menu y paneles usan los iconos 3D del kit, con el rol determinando las opciones visibles.

     

### Estados logísticos del pedido
- Enviar a CI4 exclusivamente los estados `pago_pendiente`, `pago_rechazado`, `pago_confirmado`, `preparando`, `en_camino`, `en_reparto`, `entregado` y `cancelado`.

### Pantalla 5: Revisión Prioritaria de Vouchers Yape (Modo `admin` — Fase 2 API)
- Al entrar como `admin`, si existen pedidos en estado `pago_pendiente`, se abre automáticamente a pantalla completa (con botón `X` arriba a la derecha para cerrarla y revisarla después en la Bandeja).
- Muestra código de pedido, cliente, lista de productos, total (`S/`) e **imagen del voucher Yape con zoom**.
- Botón **Confirmar Pago** (`pago_confirmado`) y botón **Rechazar / Observar** que abre un `BottomSheetDialog` con motivos rápidos (*"Falta pago / monto incompleto"*, *"Falta comprobante o captura ilegible"*, *"Operación no reflejada en Yape"*, *"Sin stock disponible"*, *"Otro (escribir motivo libre)"*).