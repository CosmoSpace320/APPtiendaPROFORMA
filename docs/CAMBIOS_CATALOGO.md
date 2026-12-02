# Cambios P1: Catálogo

## Problema

La cabecera visual del catálogo no se ocultaba al desplazar la lista de productos. El toolbar y el bloque superior compartían el `AppBarLayout`, por lo que el primer hijo sin banderas de scroll impedía calcular el rango de colapso.

## Causa raíz

- `catalogToolbar` era el primer hijo de `catalogAppBar` y no tenía `app:layout_scrollFlags`.
- La ola heredaba una altura dinámica del 42 % de la pantalla en Kotlin.
- La paginación estaba debajo de la lista y reservaba espacio con un padding inferior grande.

## Antes

```text
LinearLayout raíz
  menuPanel
  contentSurface
    FrameLayout
      ola inferior
      CoordinatorLayout
        AppBarLayout
          toolbar fijo incorrectamente
          hero colapsable
          buscador
          categorías
        contenido + RecyclerView
        paginación inferior
        scrim
```

## Después

```text
LinearLayout raíz
  menuPanel
  contentSurface
    FrameLayout
      ola inferior
      LinearLayout vertical
        catalogToolbar fijo con inset superior
        CoordinatorLayout weight 1
          AppBarLayout
            hero scroll|snap
            buscador fijo
            categorías fijas
            paginación fija
          contenido con appbar_scrolling_view_behavior
            RecyclerView nestedScrollingEnabled=true
          scrim
```

## Archivos modificados

- `app/src/main/res/layout/activity_product.xml`
- `app/src/main/java/com/example/tacnalaptop_servicios_web/ProductActivity.kt`

## Cambio realizado

- El toolbar salió del `AppBarLayout` y quedó fijo encima del `CoordinatorLayout`.
- El héroe quedó como único hijo colapsable de la cabecera con `scroll|snap`.
- El buscador, el selector de categorías y la paginación quedaron fuera del rango colapsable.
- La ola conserva sus 60 dp definidos en XML y ya no se redimensiona al 42 % desde Kotlin.
- Se redujo el padding inferior del `RecyclerView`.
- El desplazamiento aplica un fundido y una traslación hacia arriba al héroe mediante `alpha` y `translationY`.
- Un `AppBarLayout.OnOffsetChangedListener` pausa la animación WebP al superar el 90 % de colapso y la reanuda al volver arriba.
- El WebP respeta `ANIMATOR_DURATION_SCALE == 0`.

## Cómo probar

1. Instalar el APK debug generado por `assembleDebug`.
2. Abrir el catálogo.
3. Hacer scroll lento hacia abajo y verificar que el héroe desaparezca mientras toolbar, buscador, categorías y paginación permanecen visibles.
4. Volver arriba y verificar que el héroe reaparezca completo.
5. Cambiar de categoría con la lista a mitad de desplazamiento y comprobar que vuelve al inicio con filtro correcto.
6. Ejecutar flings rápidos hacia arriba y hacia abajo sin saltos ni parpadeos.
7. Repetir en 360 dp de ancho y en una pantalla grande.
8. Activar `Opciones para desarrollador > Animación del animador escala = 0` o `Quitar animaciones` y confirmar que el WebP del héroe no se reproduce.
9. Rotar el teléfono y verificar que el layout, el scroll y la paginación sigan utilizables.

## Verificación

- `./gradlew assembleDebug`: compilación final exitosa.

## Riesgos

- En pantallas con pocos productos, el appbar puede seguir expandido si no hay suficiente scroll; es el comportamiento esperado.
- La cola de una rotación rápida conserva el estado visual de Android, sin cambios manuales de scroll.
