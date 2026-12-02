---
name: tacnalaptop-movimiento-android
description: Usar al crear o revisar animaciones, transiciones y feedback táctil en la app Android de TACNALAPTOP (Kotlin/XML, Material 3). Traduce principios de design engineering (cuándo animar, duraciones, curvas, interrumpibilidad, reduced motion) a APIs de Android.
---

# Movimiento en Android (TACNALAPTOP)

Principios de design engineering (la misma línea que las skills de Emil Kowalski, pensadas para web) traducidos a Android. Si están instaladas `emil-design-eng`, `animate` o `review-animations`, úsalas para el criterio y esta skill para la implementación en Android.

## Orden de decisión (antes de escribir código)
1. ¿Debe animarse? Si es una acción que el usuario repite muchas veces, no animes o hazlo mínimo.
2. ¿Qué propósito tiene? (orientar, dar feedback, mostrar causa-efecto). Sin propósito, se quita.
3. Herramienta más barata: `ViewPropertyAnimator` antes que `ObjectAnimator`; `SpringAnimation` (androidx.dynamicanimation) solo para gestos o cuando se necesita física.
4. Propiedades: `translationX/Y`, `scaleX/Y`, `alpha`. Nunca `width/height/margins`.
5. Curva y duración (tabla de abajo).
6. Interrupción: ¿qué pasa si el usuario toca a mitad? Debe revertirse sin saltos.
7. Reduced motion: respetarlo siempre.

## Duraciones y curvas
| Uso | Duración | Curva |
|---|---|---|
| Feedback de pulsación | 90–150 ms | desaceleración |
| Entrada de elementos | 180–280 ms | desaceleración fuerte (ease-out) |
| Salida de elementos | 120–180 ms | aceleración (ease-in), más corta que la entrada |
| Movimiento dentro de pantalla | 200–300 ms | ease-in-out |
| Transición de pantalla completa | hasta ~350 ms | Material Motion (fade through / shared axis) |
Nunca `LinearInterpolator` para movimiento de UI. Nada nace desde escala 0: escala inicial 0.95 + alpha.

## Recetas (adaptar a los helpers existentes del proyecto)
```kotlin
fun isReducedMotion(context: Context): Boolean =
    android.provider.Settings.Global.getFloat(
        context.contentResolver,
        android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

// Feedback de pulsación: escala 0.97 al presionar, vuelve al soltar. Interrumpible.
@android.annotation.SuppressLint("ClickableViewAccessibility")
fun View.pressFeedback(scale: Float = 0.97f) {
    setOnTouchListener { v, e ->
        if (!isReducedMotion(v.context)) {
            when (e.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN ->
                    v.animate().scaleX(scale).scaleY(scale).setDuration(100).start()
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL ->
                    v.animate().scaleX(1f).scaleY(1f).setDuration(140).start()
            }
        }
        false // no consumir: el click sigue funcionando
    }
}
```

## Reglas para listas
- Stagger ≤ 30 ms por elemento y máximo 6 elementos animados.
- Solo la primera vez que se muestra la lista, no en cada scroll ni cambio de página.

## Checklist de revisión (estilo review-animations)
Para cada animación: ¿propósito?, ¿propiedades baratas?, ¿duración dentro de la tabla?, ¿curva correcta?, ¿interrumpible?, ¿respeta reduced motion? Marca como problema cualquier "no".
