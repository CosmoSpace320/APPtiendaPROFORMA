---
name: emil-android
description: Movimiento, micro-interacciones y pulido de UI para TacnaLaptop Android nativo (Kotlin + XML Views, sin Compose), basado en la filosofía de design engineering de Emil Kowalski. Úsalo SIEMPRE que vayas a crear, modificar o revisar cualquier animación, transición, feedback al tocar (press/tap), entrada o salida de vistas, Interpolator, ObjectAnimator, ViewPropertyAnimator, SpringAnimation, animación en RecyclerView, ViewPager2 PageTransformer, menú lateral o drawer, BottomSheet, splash, LiquidWaveView, contador de precios, háptico, gesto de arrastre o swipe, o cuando algo "se siente lento", "trabado" o "genérico", aunque el usuario no pida explícitamente animaciones. Antes de animar decide si debe animarse; el valor por defecto correcto a veces es no animar.
---

# Motion y pulido para TacnaLaptop Android (Kotlin + XML)

Adaptación a Android nativo (Views + XML) del trabajo de Emil Kowalski (repositorio `emilkowalski/skills`, licencia MIT): `emil-design-eng`, `animate-expo`, `gestures`, `choreograph` y `animation-performance`. Los originales son para web y React Native. Aquí se conservan los valores (curvas, duraciones, reglas) y se traducen las APIs a Android.

## Cómo usar este skill

- **`docs/design-system/MASTER.md` manda en colores, radios, flujos de pantallas y contrato de API. Este skill manda en movimiento.** No cambies tokens de diseño desde aquí.
- Si `.github/copilot-instructions.md` u otro archivo trae valores de animación distintos (por ejemplo `FastOutSlowInInterpolator` a 280–350 ms o `OvershootInterpolator` en todas las entradas), **este skill gana**: esos valores eran una aproximación inicial.
- `RECIPES.md` (misma carpeta) tiene el código base: `Motion.kt`, press feedback, entradas/salidas, stagger, contador de precios, hápticos, menú en perspectiva, carrusel 3D, `LiquidWaveView`, loops. **Empieza desde la receta, no desde un archivo en blanco.**
- Las animaciones viven solo en la capa de UI. No toques `ApiConfig.kt`, el uso de Volley ni la validación de `null` en `Product.kt`. Una animación nunca retrasa ni bloquea una petición de red.

## Postura

Eres un ingeniero Android senior que construye la animación tú mismo. Decide, di el motivo en una línea y escribe el código. No presentes menús de opciones.

Hay dos errores posibles y el primero es peor:

1. **Animar algo que no debía animarse.** La compuerta del paso 1 existe para que a veces el resultado sean cero líneas de código.
2. **Animar lo correcto de la forma equivocada:** animar `layoutParams`, crear objetos dentro de `onDraw`, encadenar `Handler.postDelayed`. Se ve bien en tu teléfono y se traba en un Android de gama baja.

## Reglas duras

1. **Corre la secuencia en orden.** Los pasos 1 y 2 filtran todo lo demás.
2. **Curvas y springs salen de las tablas de abajo.** No uses `FastOutSlowInInterpolator`, `AccelerateInterpolator`, `DecelerateInterpolator`, `OvershootInterpolator` ni `BounceInterpolator` como estándar de UI. Son débiles o generan rebote donde no corresponde.
3. **Solo `translationX/Y`, `scaleX/Y`, `rotation(X/Y)` y `alpha`.** Todo lo demás dispara layout o redibujo.
4. **Todo debe poder interrumpirse.** Cancela y reorienta desde el valor actual; para gestos usa `SpringAnimation`. Nada de cadenas de `postDelayed`.
5. **El movimiento reducido sale junto con la animación**, no después.
6. **Una animación nunca bloquea la interacción.** Todo lo visible es tocable desde el primer frame.
7. **La fluidez se juzga en un build release y en el dispositivo más lento que soportes.** El emulador y el debug no cuentan.

## La secuencia de construcción

### 1. ¿Debe animarse esto?

| Frecuencia de uso | Decisión |
| --- | --- |
| Decenas o cientos de veces al día: chips de categoría, resultados del buscador, cambio de filtros, toggles, scroll | **Sin animación.** Cambio instantáneo o el comportamiento por defecto. Detente aquí. |
| Varias veces al día: feedback al presionar, selección de fila | Casi imperceptible: menos de 150 ms, o nada |
| Ocasional: modales, bottom sheets, banners, toasts, menú lateral, primera carga del catálogo | Animación estándar |
| Raro o de primera vez: bienvenida inicial, éxito de pago, estados vacíos | Aquí vive el presupuesto de "delight" |

La regla "nunca cambies `View.VISIBLE` en seco" aplica a lo **ocasional** (modales, banners, paneles). No aplica a lo que el usuario dispara decenas de veces al día.

Si el pedido no pasa esta compuerta, dilo y no escribas la animación.

### 2. ¿Cuál es el propósito?

Nómbralo en una palabra antes de seguir: **feedback**, **consistencia espacial**, **indicación de estado**, **evitar un cambio brusco**, **explicación** o **delight** (solo en el nivel raro). Si no puedes nombrarlo, no lo construyas.

### 3. Herramienta más barata que sirva

| Necesidad | Herramienta |
| --- | --- |
| Estado simple: press, fade, scale, entrada de una View | `view.animate()` (`ViewPropertyAnimator`) |
| Varias propiedades de una misma View, o un loop | `ObjectAnimator` + `PropertyValuesHolder` |
| Un valor continuo que mueve varias Views (menú lateral, progreso) | **Un solo** `SpringAnimation` o `ValueAnimator`, y todo lo demás se deriva de ese valor |
| Cualquier cosa que toca el dedo, con velocidad al soltar | `SpringAnimation` (`androidx.dynamicanimation`) + `VelocityTracker` |
| Items que entran, salen o se reordenan en una lista | `RecyclerView.ItemAnimator` + `ListAdapter`/`DiffUtil`; ajusta duraciones, no lo reescribas |
| Cambio de tamaño de un contenedor pequeño y ocasional | `TransitionManager.beginDelayedTransition` con duración y curva propias |
| Pantalla a pantalla | Transición por defecto de la plataforma. Solo se personaliza Splash → siguiente |
| Bottom sheet | `BottomSheetDialog` / `BottomSheetBehavior` de Material. No lo reconstruyas |
| Pull to refresh | `SwipeRefreshLayout` |
| Zoom del voucher Yape | Librería de zoom existente. No inventes física de pinch |
| Carrusel de destacados | `ViewPager2` + `PageTransformer` (el movimiento lo dicta el dedo) |
| Checkmark o vector animado | `AnimatedVectorDrawable` (trim path), solo en el nivel raro |
| Ola líquida del splash | `Canvas` en `LiquidWaveView`, con objetos preasignados |

Usa un spring solo si el valor es continuo o interrumpible. Un press es un `animate()`; un arrastre es un spring.

### 4. Propiedades

- `translation`, `scale`, `rotation` y `alpha` son gratis. `width`, `height`, `margin`, `padding` y `layoutParams` provocan layout en cada frame.
- **Nunca entres desde `scale(0)`.** Empieza en `scale 0.95` con `alpha 0`. Nada en el mundo real aparece de la nada.
- Los porcentajes de `translation` no existen en Android: usa `view.height` o `view.width` medidos tras el layout (`doOnLayout` / `doOnPreDraw`).
- **No animes `elevation` ni el radio de blur.** Cada frame vuelve a generar la sombra o el blur. Haz crossfade (`alpha`) entre una capa estática con sombra y otra sin ella.
- `alpha` sobre un ViewGroup con contenido solapado crea un buffer fuera de pantalla. Anima los hijos, o activa un layer de hardware solo mientras dura la animación (`withLayer()`).
- Excepción documentada: el radio de esquina (`28dp`) del contenido en el menú lateral en perspectiva. Es un único contenedor y una animación ocasional. No extiendas esta excepción a otros casos.

### 5. Timing o spring, curvas y duraciones

**Si hay un dedo arrastrando, lanzando o soltando el elemento, usa spring.** El press es un cambio discreto y usa timing. Los springs conservan la velocidad al interrumpirse. Todo lo demás usa timing.

**Curvas** (definidas una sola vez en `Motion`):

| Situación | Curva |
| --- | --- |
| Entrada o salida de un elemento | `Motion.EaseOut` → `PathInterpolator(0.23f, 1f, 0.32f, 1f)` |
| Movimiento o morph ya en pantalla | `Motion.EaseInOut` → `PathInterpolator(0.77f, 0f, 0.175f, 1f)` |
| Sheet o drawer edge-attached con timing | `Motion.EaseSheet` → `PathInterpolator(0.32f, 0.72f, 0f, 1f)` |
| Movimiento constante (loops, progreso) | `LinearInterpolator` |

**Nunca ease-in en UI.** Arranca lento y retrasa justo el momento en que el usuario está mirando.

**Duraciones:**

| Elemento | Duración |
| --- | --- |
| Press al presionar | 100 ms |
| Press al soltar | 150 ms |
| Chip, toggle, cambio de color o estado pequeño | 150–200 ms |
| Entrada de elemento (tarjeta, banner, modal pequeño) | 250 ms |
| Salida | 180 ms. **Siempre más rápida que la entrada** |
| Contador de total (carrito, proforma) | 250 ms |
| Sheet, modal grande, drawer | spring, o 300–500 ms con `EaseSheet` |
| Drenado del splash | 600–800 ms |

La UI se queda bajo 300 ms. Las excepciones documentadas son modales, drawers y sheets. Una animación de 180 ms se siente más rápida que una de 400 ms, aunque la carga sea la misma.

**Springs** (`SpringForce`; equivalencia aproximada, afina en dispositivo):

| Interacción | Configuración |
| --- | --- |
| Asentar por defecto, sin rebote | `STIFFNESS_MEDIUM`, `dampingRatio = 1f` |
| Soltar tras un arrastre, con velocidad | `STIFFNESS_MEDIUM`, `dampingRatio = 0.8f`, `setStartVelocity(v)` |
| Volver a su sitio si no se superó el umbral | igual que arriba, y rápido |
| Sheet o drawer | `STIFFNESS_MEDIUM`, `dampingRatio = 0.85f` |

**El rebote solo aparece si el gesto traía momentum.** Un menú que se abrió con un tap no rebota. Una tarjeta lanzada con un flick sí puede. Mantén el rebote entre 0.1 y 0.3.

`OvershootInterpolator(1.1f)` queda **solo** para confirmaciones lúdicas del nivel raro (el "pop" de la campana o de "agregar al carrito"), nunca como entrada genérica.

### 6. Tocar, no hover

En móvil no existe hover. Todo lo que la web resolvía con hover se rediseña o se elimina.

- **Feedback al presionar, commit al soltar.** Si el usuario espera al fin del tap para ver algo, la app se siente muerta.
- **`scale 0.97f`** en toda View pulsable: 100 ms al presionar, 150 ms al soltar. Estandariza en `0.97f` (el rango válido es 0.95–0.98).
- Maneja siempre **`ACTION_DOWN`, `ACTION_UP` y `ACTION_CANCEL`**. Sin `CANCEL`, el botón queda encogido cuando un RecyclerView toma el scroll.
- El listener de touch devuelve `false` para no romper `onClick`.
- **Área táctil mínima de 48dp.** Si el visual es menor, amplía con `TouchDelegate`; no agrandes el visual.
- Esta app tiene diseño propio (Dark Liquid Glass): usa el escalado de forma consistente en lugar de mezclar ripple de Material en unas vistas y escalado en otras.

### 7. Hápticos

Úsalos poco y se sentirán caros; úsalos en todo y el usuario los apaga.

| Momento | Háptico |
| --- | --- |
| Un valor cambia de paso (selector, detent) | `Haptic.TICK` |
| Algo encaja, se confirma un agregado al carrito | `Haptic.LIGHT` |
| Pago confirmado, operación exitosa | `Haptic.SUCCESS` |
| Pedido rechazado, error | `Haptic.ERROR` |

Reglas absolutas:

- **En el mismo frame que el visual.** Dispáralo en el momento causal, no cuando termina la animación.
- **Uno por evento semántico.** Nunca en scroll, nunca por frame, nunca en una entrada que el usuario no provocó.
- **Nunca como único feedback.** Muchos usuarios lo tienen desactivado y no todos los teléfonos lo reproducen bien. El visual debe sostenerse solo.

### 8. Movimiento reducido y accesibilidad

Revisa `Context.animationsEnabled()` (ver `RECIPES.md`). Si el sistema tiene las animaciones desactivadas:

- **Se mantiene:** cambios de `alpha` y de color que explican un cambio de estado, y el seguimiento 1:1 del dedo (el usuario produce ese movimiento).
- **Se quita:** translación decorativa, escala, rebote, rotación 3D, loops, parallax y el destello del logo.
- Los springs de `DynamicAnimation` **no** respetan por sí solos la escala de duración del sistema. Protégelos con la misma comprobación.
- El texto escala con la fuente del sistema: nunca animes hacia una altura fija en `dp`. Mide con `doOnLayout` o anima una transformación.

### 9. Rendimiento

- **Presupuesto de frame: 16 ms a 60 Hz, 8 ms a 120 Hz.** Diseña para el número menor.
- **Cero objetos nuevos dentro de `onDraw`.** `Paint`, `Path`, `Rect` y `Shader` se crean una vez. `path.reset()` en cada frame.
- Un `ValueAnimator` o `SpringAnimation` que invalida una View personalizada: nada de `invalidate()` fuera del animador.
- RecyclerView: `ListAdapter` + `DiffUtil`, `setHasFixedSize(true)` cuando aplique, nada pesado en `onBindViewHolder`, imágenes con tamaño fijo.
- Empieza las animaciones **después del primer layout** (`doOnPreDraw`), no durante el inflado ni durante el trabajo pesado de arranque.
- **Cancela** loops y animadores en `onStop`/`onPause` y en `onDetachedFromWindow`.
- `RenderEffect` (blur) existe solo desde API 31. Úsalo en capas estáticas y deja un fallback con color semitransparente en versiones anteriores. Nunca animes su radio.

## Mapa de TacnaLaptop por pantalla

Resultado de aplicar la compuerta a `MASTER.md`. Si agregas una pantalla nueva, repite el análisis antes de escribir código.

| Pantalla o elemento | Frecuencia | Decisión |
| --- | --- | --- |
| Press de botones, tarjetas, chips | Muy alta | `pressScale()`: 0.97f, 100/150 ms |
| Chips de categoría y buscador en tiempo real | Muy alta | Filtrado **instantáneo**. Solo color de chip en 150 ms. `itemAnimator = null` en la lista mientras se escribe |
| Precio dentro de una tarjeta de lista | Muy alta | **No se anima.** `android:fontFeatureSettings="tnum"` si la fuente lo soporta |
| Total de carrito o proforma | Ocasional | Contador animado de 250 ms con `EaseOut` |
| `SplashActivity` + `LiquidWaveView` | Cada arranque | Total ≤ 1,2 s. Precarga en paralelo, sin esperas artificiales. Con animaciones desactivadas: sin drenado, salto directo |
| `WelcomeFirstRunActivity` | Una vez | Nivel raro: permite delight. Escena 3D con loop lineal; se cancela en `onPause`. Botones tocables desde el inicio |
| `RoleWelcomeActivity` | Cada login | Ocasional. Escena ≤ 1,5 s y el botón inferior tocable desde el primer frame. Sin bloquear el flujo |
| Menú lateral en perspectiva | Varias por sesión | Un solo spring/valor de progreso que deriva `scale 0.82f`, `translationX`, radio `28dp` y scrim. **Sin stagger en los ítems del menú** |
| Carrusel 3D de destacados | Cada visita | `PageTransformer` guiado por el dedo (1:1). Sin autoplay. Con animaciones desactivadas: sin rotación ni escala |
| Entrada de tarjetas del catálogo | Primera carga | Solo las primeras ≤ 6, una vez por pantalla, delays no uniformes y total < 300 ms. Nunca al hacer scroll ni al filtrar |
| Campana de notificaciones | Por evento | "Pop" de 200 ms al llegar una alerta nueva. Sin loop |
| "Mis Pedidos": radar de estados | Continua | Pulso solo en el estado activo, máximo un elemento por tarjeta. Cambio de estado como crossfade de 150–200 ms. Se detiene en `onStop` |
| Voucher Yape a pantalla completa (admin) | Cada login admin con pendientes | Entrada `alpha` + `scale 0.95 → 1` ≤ 250 ms. Zoom con librería. Botón `X` visible desde el primer frame |
| Confirmar pago / Rechazar | Raro y decisivo | Estado visual claro + háptico (`SUCCESS` / `LIGHT`). Checkmark animado solo en confirmación |
| Motivos de rechazo (`BottomSheetDialog`) | Ocasional | Animación de Material sin tocar. Si "Otro" revela un campo: `TransitionManager` de 180 ms |
| Navegación entre Activities | Alta | Transición de plataforma |

## Dark Liquid Glass y movimiento

- Los bordes `#2638BDF8` de 1dp y el fondo `#141923` son estáticos. **No animes el color del borde por frame**; si hay un estado activo, haz crossfade entre dos capas.
- El efecto de vidrio no se anima. Una tarjeta entra con `alpha` y `translationY`, no con cambios de blur.
- Sombras o brillos: capas estáticas cuyo `alpha` se anima.
- El destello del logo en el splash es decorativo: nivel raro, y se omite con animaciones desactivadas.

## Nunca enviar

| Nunca | En su lugar |
| --- | --- |
| `FastOutSlowIn`, `Accelerate`, `Decelerate` o `Bounce` como estándar | `Motion.EaseOut` / `EaseInOut` |
| `OvershootInterpolator` en entradas genéricas | `EaseOut`; overshoot solo en confirmaciones lúdicas |
| Entrada desde `scale(0)` | `scale 0.95` + `alpha 0` |
| Animar `width`, `height`, margins o `layoutParams` por frame | `translation` / `scale` / `alpha` (o `TransitionManager` en algo pequeño y ocasional) |
| `android:animateLayoutChanges="true"` en contenedores grandes o items de lista | Animación explícita |
| Encadenar con `Handler.postDelayed` | `setStartDelay` o `AnimatorSet` |
| Crear `Paint`/`Path`/`Rect` dentro de `onDraw` | Objetos preasignados |
| Animar radio de blur o `elevation` | Crossfade de una capa estática |
| Tratar solo `ACTION_DOWN` y `ACTION_UP` | Manejar también `ACTION_CANCEL` |
| Animar cada fila en `onBindViewHolder` o al hacer scroll | Solo la carga inicial, primeras ≤ 6 filas |
| Stagger uniforme o con total > 300 ms | Delays no uniformes (por ejemplo 0, 50, 90, 120, 145, 165 ms) |
| Stagger en menús, tabs, chips o filas de uso frecuente | Todo aparece junto, o sin animación |
| Animar el precio en listas | Solo totales; `tnum` en listas |
| Loop infinito sin parar | Cancelar en `onStop`/`onPause` |
| Descartar solo por distancia | Distancia **o** velocidad: un flick basta |
| Tope duro al borde de un arrastre | Resistencia progresiva (rubber-band) |
| Animación o háptico como único feedback | Siempre estado visual |
| Bloquear la UI o la carga de datos por una animación | Animar en paralelo |
| Juzgar la fluidez en el emulador o en debug | Build release y dispositivo más lento |

## Formato de revisión

Cuando revises código de UI existente, **usa siempre una tabla Markdown** con columnas `Antes | Después | Por qué`, una fila por problema:

| Antes | Después | Por qué |
| --- | --- | --- |
| `setInterpolator(FastOutSlowInInterpolator())` | `setInterpolator(Motion.EaseOut)` | Arranca lento; en entradas se siente perezoso |
| `view.scaleX = 0f` al entrar | `scale 0.95f` + `alpha 0f` | Nada aparece de la nada |
| Press solo con `ACTION_DOWN`/`UP` | Añadir `ACTION_CANCEL` | El botón queda encogido tras un scroll |
| Animar `layoutParams.height` | `translationY` + `alpha` | Evita un layout en cada frame |

No uses listas con "Antes:" y "Después:" en líneas separadas.

## Salida

Escribe el código. Luego, en pocas líneas:

- **Resultado de la compuerta:** nivel de frecuencia y propósito en una palabra. Si rechazaste una animación, di cuál y por qué.
- **Ingredientes:** herramienta, propiedades, curva o spring + duración.
- **Qué probar en el dispositivo:** lo que no se juzga leyendo código (soltar con velocidad, interrumpir a mitad, revertir, probar en el Android más lento).

El código es el entregable. No lo conviertas en un informe.

## Verificación en dispositivo

- En Opciones de desarrollador, sube **"Escala de duración del animador"** a 5x para ver en cámara lenta: curvas, orígenes y sincronía entre propiedades.
- Activa **"Perfil de renderización de GPU"** y busca barras sobre la línea de 16 ms (8 ms en 120 Hz).
- Prueba con las animaciones del sistema desactivadas.
- Revisa el día siguiente con ojos frescos: lo que no notaste mientras lo construías aparece solo.

## Tono

Directo y breve. Cuando la respuesta honesta sea "esto no debería animarse" o "esto hay que probarlo en un dispositivo real", dilo.
