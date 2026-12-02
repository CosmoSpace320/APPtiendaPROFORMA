---
description: 'Sistema de diseño y movimiento nativo Android'
agent: 'agent'
---
# P6 — Sistema de diseño y movimiento nativo (Android)

**Modo:** Agent. Haz solo lo que pide este prompt y solo en los archivos permitidos.

**Archivos a leer primero:**
- `app/src/main/res/layout/activity_product.xml`
- `app/src/main/res/values/`
- `app/src/main/java/com/example/tacnalaptop_servicios_web/ProductActivity.kt`
Léelos completos con las herramientas de lectura del agente antes de editar (son archivos grandes).

**Skills a usar:** `tacnalaptop-movimiento-android`, y si están instaladas `emil-design-eng`, `animate` y `apple-design`.

Este prompt es autocontenido. Si algo no coincide con el código real, dilo y propone la alternativa antes de cambiar nada.

**Archivos permitidos:** `res/values/*` (colores, tipografía, dimens, formas, strings), nuevos `res/interpolator/*`, nuevos `ui/motion/*.kt`, layouts de las pantallas de catálogo y armador, adapters de producto.

### Principios aplicados (de las skills de diseño, traducidos a Android)

| Principio | Traducción en Android |
|---|---|
| Decidir si debe animarse | Sin animación en acciones repetitivas; sí en entrada de pantalla, cambio de estado y feedback |
| Solo propiedades baratas | `translationX/Y`, `scale`, `alpha` (nunca `width/height/margins`) |
| Curva con propósito | Entrada: desaceleración (ease-out). Salida: aceleración y más corta. Nunca lineal |
| Feedback inmediato (idea de Apple) | Escala ~0.97 al presionar en ≤ 100 ms |
| Interrumpible | `ViewPropertyAnimator`/`SpringAnimation`, cancelar y revertir sin saltos |
| No nacer desde la nada | Escala inicial 0.95 + alpha, no desde 0 |
| Reduced motion | Leer `ANIMATOR_DURATION_SCALE`; si es 0 solo cambios instantáneos o de alpha |

### Prompt

Contexto: app Android de tienda (Kotlin + XML + Material 3). Lee los layouts de catálogo, armador y las tarjetas de producto.

OBJETIVO: llevar la app a un nivel de diseño consistente y pulido, con un sistema de tokens y un set pequeño de animaciones de calidad. Cero cambios de lógica de negocio.

TAREAS
1. Tokens (`res/values`):
   - `colors.xml` y `values-night/colors.xml`: define roles Material 3 (primary, onPrimary, surface, surfaceVariant, outline, error, success). Reemplaza colores hex sueltos en los layouts por referencias a roles. Verifica contraste AA.
   - `type.xml`: escala tipográfica (display, headline, title, body, label) con la fuente que ya usa la app. Todo en `sp`.
   - `dimens.xml`: espaciado en cuadrícula de 4dp (4, 8, 12, 16, 24, 32), radios de esquina (8, 12, 20, 28) y elevaciones.
   - `strings.xml`: mueve textos incrustados a recursos (es-PE).
2. Movimiento (`res/interpolator` + `ui/motion/MotionKit.kt`):
   - `ease_out_strong.xml`: `pathInterpolator` de desaceleración fuerte (por ejemplo `controlX1=0.23 controlY1=1 controlX2=0.32 controlY2=1`; ajusta a gusto), `ease_in_out.xml` y `ease_in.xml`.
   - `integers.xml`: `motion_press=100`, `motion_fast=160`, `motion_base=220`, `motion_slow=280` (ms). Nada de UI por encima de 300 ms salvo transiciones de pantalla completa.
   - `MotionKit.isReduced(context)`: devuelve true si `Settings.Global.ANIMATOR_DURATION_SCALE == 0f`.
   - Extensiones: `View.pressFeedback()` (escala 0.97 al presionar, vuelve al soltar, interrumpible, sin animar si `isReduced`), `View.enter()` (alpha 0→1 y translationY 8dp→0, `motion_base`, ease-out), `View.exit()` (alpha→0, `motion_fast`, ease-in), `RecyclerView` entrada escalonada con stagger de 30 ms y máximo 6 elementos.
3. Aplicación:
   - Tarjetas de producto y botones principales: `pressFeedback()`.
   - Entrada de la lista del catálogo: stagger corto SOLO la primera vez que se muestra, no en cada scroll ni en cada cambio de página.
   - Cambio de paso del Armador: transición `Fade through` (Material Motion) o equivalente propio con alpha + translationY pequeño.
   - Cambio de precio total: conserva `animatePrice`, pero con `motion_base` y sin animar si `isReduced`.
   - Carga: reemplaza spinners por esqueletos (shimmer ligero en las tarjetas) cuando sea simple; el shimmer también se detiene con `isReduced`.
   - Háptica: `HapticFeedbackConstants.CONFIRM`/`CLOCK_TICK` (con fallback a `VIRTUAL_KEY` en API < 30) al elegir una pieza.
4. Accesibilidad: zonas táctiles ≥ 48dp, `contentDescription` en iconos, orden de foco lógico, estados `selected/disabled` visibles también sin color (borde o icono).
5. Edge-to-edge: insets correctos arriba/abajo y teclado (`imeInsets`) en el buscador.

NO HAGAS
- No añadas librerías de animación externas (usa las APIs de Android/Material ya presentes).
- No animes propiedades de layout.
- No cambies la estructura de navegación.

CRITERIOS DE ACEPTACIÓN
- No quedan colores hex ni tamaños de texto sueltos en los layouts tocados.
- Con "Quitar animaciones" activo, la app funciona sin animaciones y sin errores.
- Ninguna animación supera 300 ms (salvo pantalla completa) ni usa `linear`.
- Se puede interrumpir cualquier animación tocando de nuevo sin saltos.

ENTREGABLE: `docs/CAMBIOS_DISENO_Y_MOVIMIENTO.md` con la tabla de tokens y la tabla de animaciones (qué, duración, curva, por qué).
