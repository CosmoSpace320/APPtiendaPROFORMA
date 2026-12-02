---
description: 'Catálogo: hacer que el hero se esconda al hacer scroll'
agent: 'agent'
---
# P1 — Catálogo: el hero debe esconderse al hacer scroll

**Modo:** Agent. Haz solo lo que pide este prompt y solo en los archivos permitidos.

**Archivos a leer primero:**
- #file:../../app/src/main/res/layout/activity_product.xml
- #file:../../app/src/main/java/com/example/tacnalaptop_servicios_web/ProductActivity.kt

**Skills a usar:** ninguna obligatoria.

Este prompt es autocontenido. Si algo no coincide con el código real, dilo y propone la alternativa antes de cambiar nada.

**Archivos permitidos:** `app/src/main/res/layout/activity_product.xml`, `app/src/main/java/com/example/tacnalaptop_servicios_web/ProductActivity.kt`.

### Diagnóstico (causa raíz, ya verificada)
- En `activity_product.xml`, dentro del `AppBarLayout` el **primer hijo es `catalogToolbar` (~línea 157) y no tiene `app:layout_scrollFlags`**. `AppBarLayout` calcula el rango de colapso sumando hijos con flag `scroll` y **se detiene en el primer hijo sin él**. Resultado: rango de colapso = 0, así que los flags del hero (~línea 252) no hacen nada. Por eso Copilot "no lo logra" tocando solo Kotlin.
- En `ProductActivity.kt` (~líneas 124–127) la ola `catalogLiquidWave` se redimensiona al **42 % de la altura de pantalla**, ignorando los 60dp del XML.
- La paginación (`catalogPagination`, ~línea 496) está debajo del `RecyclerView`.
- El WebP animado del hero sigue animándose aunque esté colapsado.

### Prompt

Contexto: pantalla de catálogo (`activity_product.xml` + `ProductActivity.kt`). Lee ambos archivos completos antes de editar.

OBJETIVO: que el bloque visual superior (título "Catálogo de componentes", subtítulo, imagen/hero animado y la ola) se colapse y desaparezca al hacer scroll hacia abajo en la lista de productos, y reaparezca al volver arriba. El buscador y el selector de categorías deben quedar siempre visibles (fijos). El toolbar (logo + botón "Ingresar" + menú) debe quedar siempre fijo.

CAUSA YA IDENTIFICADA: en el AppBarLayout el primer hijo (`catalogToolbar`) no tiene `layout_scrollFlags`, y AppBarLayout deja de calcular el rango de colapso en el primer hijo sin flag `scroll`. Hay que reordenar/estructurar el layout, no agregar listeners en Kotlin.

PASOS
1. Saca `catalogToolbar` del `AppBarLayout`. Colócalo como hijo fijo encima del `CoordinatorLayout` (por ejemplo, un `LinearLayout` vertical raíz: toolbar arriba + `CoordinatorLayout` debajo con weight 1), conservando sus IDs, márgenes y fondo. Respeta insets de la barra de estado (edge-to-edge): el toolbar aplica el inset superior.
2. Dentro del `AppBarLayout` deja el orden exacto:
   a) Contenedor del hero (título + subtítulo + imagen + ola): `app:layout_scrollFlags="scroll|snap"`. Si usas `exitUntilCollapsed`, define un `minHeight` explícito; si no, no lo uses.
   b) Fila de buscador + botón "Actualizar": SIN scrollFlags (queda fija).
   c) Tarjeta/selector de categorías: SIN scrollFlags (queda fija).
   Regla: los hijos que NO colapsan van SIEMPRE después de los que sí colapsan.
3. El contenedor de contenido (RecyclerView / NestedScrollView) debe tener `app:layout_behavior="@string/appbar_scrolling_view_behavior"`. Verifica que el `RecyclerView` tenga `nestedScrollingEnabled=true` y que no esté anidado en otro scroll vertical.
4. En `ProductActivity.kt`: ELIMINA el redimensionado de `catalogLiquidWave` al 42 % de la pantalla. La altura se define solo en el XML (60dp o la que ya tenía). No añadas lógica de scroll manual para esto.
5. Mueve los controles de paginación ("← Anterior", "Página X de Y", "Siguiente →") para que queden junto al selector de categorías (fila propia, sin colapsar) o como barra inferior fija con `elevation`. Quita el `paddingBottom` grande que reservaba espacio para la paginación inferior y ajusta el `RecyclerView` para que el último ítem no quede tapado. Mantén IDs y lógica de paginación existentes.
6. Pausa el hero animado cuando está colapsado: agrega un `AppBarLayout.OnOffsetChangedListener` que, cuando el hero esté colapsado en más de 90 %, detenga el drawable/animación (`AnimatedImageDrawable.stop()` o equivalente que ya use el proyecto) y la reanude cuando vuelva a ser visible. Respeta "reducir animaciones" (ANIMATOR_DURATION_SCALE == 0 → no animar).
7. Movimiento: durante el colapso, aplica un fundido sutil del hero (alpha 1→0 proporcional al offset) y un leve desplazamiento hacia arriba; solo alpha/translationY, nada de animar alto o márgenes. Sin rebotes.

NO HAGAS
- No cambies el diseño visual (colores, textos, fuentes) ni la lógica de carga/filtrado de productos.
- No agregues librerías.
- No uses `CollapsingToolbarLayout` salvo que sea imprescindible; explica por qué si lo usas.

CRITERIOS DE ACEPTACIÓN
- Al bajar, el hero desaparece completamente y quedan visibles solo toolbar, buscador y categorías.
- Al subir al tope, el hero reaparece completo.
- La paginación es visible sin tener que bajar hasta el final del scroll.
- No hay saltos de layout ni parpadeos al colapsar/expandir.
- En pantalla pequeña (360dp de ancho) y en grande, la lista de productos ocupa el espacio liberado.
- Con "Quitar animaciones" activado en el teléfono, el hero no se anima.

VERIFICACIÓN
- `./gradlew assembleDebug` sin errores ni warnings nuevos.
- Prueba en el teléfono: scroll lento, scroll rápido (fling), cambiar de categoría a mitad de scroll, rotar pantalla.

ENTREGABLE: `docs/CAMBIOS_CATALOGO.md` (problema, causa raíz, antes/después del árbol de vistas, cómo probar).
