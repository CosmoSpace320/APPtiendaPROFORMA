# Recetas — emil-android (Kotlin + XML Views)

Código base para `SKILL.md`. Parte de la receta que corresponda y ajusta nombres, `package` y ids al proyecto. Antes de usar una receta, pasa la compuerta de frecuencia del skill: si el elemento no debe animarse, no uses la receta.

**Contenido**

0. Dependencias e ids
1. `Motion.kt`: curvas, duraciones, `dp`, animaciones activadas
2. Press feedback
3. Entrada y salida de vistas
4. Entrada inicial de tarjetas (stagger) y buscador sin animación
5. Contador de precios
6. Hápticos
7. Menú lateral en perspectiva (un solo valor de progreso + spring)
8. Carrusel 3D con `ViewPager2`
9. `LiquidWaveView` del splash
10. Loops: radar de pedidos y escena de bienvenida
11. "Pop" de campana o carrito

---

## 0. Dependencias e ids

`app/build.gradle.kts`:

```kotlin
dependencies {
    // Usa la versión estable más reciente de cada una
    implementation("androidx.dynamicanimation:dynamicanimation:<versión>")
    implementation("androidx.viewpager2:viewpager2:<versión>")
    implementation("com.google.android.material:material:<versión>")
    implementation("androidx.core:core-ktx:<versión>")
}
```

`PathInterpolator` requiere `minSdk` 21 o superior. `res/values/ids.xml`:

```xml
<resources>
    <item name="price_animator" type="id" />
    <item name="pulse_animator" type="id" />
</resources>
```

---

## 1. `Motion.kt`

```kotlin
package com.tacnalaptop.app.ui.motion // ajusta al package real

import android.content.Context
import android.content.res.Resources
import android.provider.Settings
import android.view.animation.Interpolator
import android.view.animation.PathInterpolator

/** 8.dp → píxeles. Para valores fijos de movimiento. */
val Int.dp: Float get() = this * Resources.getSystem().displayMetrics.density

object Motion {
    // Las curvas built-in de Android son demasiado débiles para UI.
    val EaseOut: Interpolator = PathInterpolator(0.23f, 1f, 0.32f, 1f)       // entradas y salidas
    val EaseInOut: Interpolator = PathInterpolator(0.77f, 0f, 0.175f, 1f)    // movimiento ya en pantalla
    val EaseSheet: Interpolator = PathInterpolator(0.32f, 0.72f, 0f, 1f)     // sheet o drawer con timing

    const val PRESS_SCALE = 0.97f
    const val PRESS_IN_MS = 100L
    const val PRESS_OUT_MS = 150L
    const val SMALL_MS = 180L     // chips, toggles, crossfades de estado
    const val ENTER_MS = 250L
    const val EXIT_MS = 180L      // siempre más rápida que la entrada
    const val SHEET_MS = 320L

    /** Delays no uniformes; total < 300 ms. Solo las primeras filas de una lista. */
    val STAGGER_MS = longArrayOf(0, 50, 90, 120, 145, 165)
}

/**
 * false si el usuario desactivó las animaciones del sistema.
 * Los SpringAnimation no respetan esta escala por sí solos: consúltala antes de iniciarlos.
 */
fun Context.animationsEnabled(): Boolean =
    Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
```

---

## 2. Press feedback

Para botones, tarjetas y chips. Devuelve `false` para no consumir el evento: `onClick` y `onLongClick` siguen funcionando.

```kotlin
import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.View

@SuppressLint("ClickableViewAccessibility")
fun View.pressScale(pressed: Float = Motion.PRESS_SCALE) {
    setOnTouchListener { v, event ->
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN ->
                v.animate().scaleX(pressed).scaleY(pressed)
                    .setDuration(Motion.PRESS_IN_MS)
                    .setInterpolator(Motion.EaseOut)
                    .start()

            // CANCEL ocurre cuando un RecyclerView o ScrollView toma el gesto.
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                v.animate().scaleX(1f).scaleY(1f)
                    .setDuration(Motion.PRESS_OUT_MS)
                    .setInterpolator(Motion.EaseOut)
                    .start()
        }
        false
    }
}
```

Uso: `binding.btnAddToCart.pressScale()`. En un adapter, llámalo una vez en `onCreateViewHolder`, no en cada `onBind`.

Área táctil de 48dp cuando el visual es menor:

```kotlin
fun View.expandTouchTarget(minDp: Int = 48) {
    val parentView = parent as? View ?: return
    parentView.post {
        val min = minDp.dp.toInt()
        val rect = android.graphics.Rect()
        getHitRect(rect)
        val extraW = ((min - rect.width()) / 2).coerceAtLeast(0)
        val extraH = ((min - rect.height()) / 2).coerceAtLeast(0)
        rect.inset(-extraW, -extraH)
        parentView.touchDelegate = android.view.TouchDelegate(rect, this)
    }
}
```

Un padre solo admite un `TouchDelegate`. Si hay varios hijos con área ampliada, usa `ConstraintLayout` con paddings o aumenta el tamaño del propio `View` en el XML.

---

## 3. Entrada y salida de vistas

Para elementos ocasionales: banners, paneles, el voucher a pantalla completa. No lo uses en chips, resultados de búsqueda ni filas de uso frecuente.

```kotlin
fun View.enter(delayMs: Long = 0L, rise: Float = 8.dp) {
    visibility = View.VISIBLE
    if (!context.animationsEnabled()) { alpha = 1f; scaleX = 1f; scaleY = 1f; translationY = 0f; return }
    animate().cancel()
    alpha = 0f
    scaleX = 0.95f; scaleY = 0.95f   // nunca desde 0
    translationY = rise
    animate()
        .alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
        .setStartDelay(delayMs)
        .setDuration(Motion.ENTER_MS)
        .setInterpolator(Motion.EaseOut)
        .start()
}

fun View.exit(onEnd: () -> Unit = {}) {
    if (!context.animationsEnabled()) { visibility = View.GONE; onEnd(); return }
    animate().cancel()
    animate()
        .alpha(0f).scaleX(0.97f).scaleY(0.97f)
        .setStartDelay(0)
        .setDuration(Motion.EXIT_MS)   // más rápida que la entrada
        .setInterpolator(Motion.EaseOut)
        .withEndAction {
            visibility = View.GONE
            alpha = 1f; scaleX = 1f; scaleY = 1f; translationY = 0f
            onEnd()
        }
        .start()
}
```

`enter()` cancela lo que esté en vuelo: si el usuario dispara la acción dos veces seguidas, la segunda parte desde el estado actual y no se apilan.

---

## 4. Entrada inicial de tarjetas y buscador sin animación

Solo la primera carga del catálogo, solo las primeras filas, una sola vez por pantalla. Delays no uniformes.

```kotlin
import androidx.core.view.children
import androidx.core.view.doOnPreDraw
import androidx.recyclerview.widget.RecyclerView

fun RecyclerView.animateFirstItems() {
    if (!context.animationsEnabled()) return
    doOnPreDraw {
        children.take(Motion.STAGGER_MS.size).forEachIndexed { i, child ->
            child.enter(delayMs = Motion.STAGGER_MS[i])
        }
    }
}
```

En la Activity o Fragment:

```kotlin
private var firstLoadDone = false

private fun render(products: List<Product>) {
    adapter.submitList(products) {
        if (!firstLoadDone && products.isNotEmpty()) {
            firstLoadDone = true
            binding.rvProducts.animateFirstItems()
        }
    }
}
```

`enter()` termina siempre en `alpha = 1`, `scale = 1`, `translationY = 0`: las Views recicladas no quedan en estado intermedio.

**Buscador y chips: cambio instantáneo.** Mientras el usuario escribe o cambia de categoría, la lista no debe animar:

```kotlin
binding.rvProducts.itemAnimator = null
```

Si prefieres conservar animaciones para altas y bajas de la lista (por ejemplo, el admin elimina un producto), deja el `DefaultItemAnimator` y desactiva solo las animaciones de cambio de contenido:

```kotlin
(binding.rvProducts.itemAnimator as? androidx.recyclerview.widget.SimpleItemAnimator)?.apply {
    supportsChangeAnimations = false
}
```

---

## 5. Contador de precios

Solo para **totales** (carrito, proforma). Los precios dentro de tarjetas de lista no se animan. Reutiliza el formateador de precios que ya tenga el proyecto; `formatPrice` es un ejemplo del formato `S/ 0.00`.

```kotlin
import android.animation.Animator
import android.animation.ValueAnimator
import android.widget.TextView
import androidx.core.animation.doOnEnd
import com.tacnalaptop.app.R // ajusta
import java.util.Locale

fun formatPrice(value: Double): String = "S/ " + String.format(Locale.US, "%,.2f", value)

fun TextView.animatePrice(from: Double, to: Double, durationMs: Long = 250L) {
    (getTag(R.id.price_animator) as? Animator)?.cancel()
    if (!context.animationsEnabled() || from == to) { text = formatPrice(to); return }

    val animator = ValueAnimator.ofFloat(from.toFloat(), to.toFloat()).apply {
        duration = durationMs
        interpolator = Motion.EaseOut
        addUpdateListener { text = formatPrice((it.animatedValue as Float).toDouble()) }
        doOnEnd { text = formatPrice(to) }   // el valor final siempre es exacto
    }
    setTag(R.id.price_animator, animator)
    animator.start()
}
```

En el XML del `TextView` del total, para que los dígitos no salten de ancho:

```xml
<TextView
    android:id="@+id/tvTotal"
    android:fontFeatureSettings="tnum"
    ... />
```

`tnum` solo tiene efecto si la fuente incluye números tabulares. Verifícalo en dispositivo.

---

## 6. Hápticos

```kotlin
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View

enum class Haptic { TICK, LIGHT, SUCCESS, ERROR }

fun View.haptic(kind: Haptic) {
    val constant = when (kind) {
        Haptic.TICK -> HapticFeedbackConstants.CLOCK_TICK
        Haptic.LIGHT -> HapticFeedbackConstants.VIRTUAL_KEY
        Haptic.SUCCESS ->
            if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM
            else HapticFeedbackConstants.VIRTUAL_KEY
        Haptic.ERROR ->
            if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT
            else HapticFeedbackConstants.LONG_PRESS
    }
    performHapticFeedback(constant)
}
```

`performHapticFeedback` respeta el ajuste de vibración táctil del usuario. Llámalo en el mismo punto donde cambia el estado visual:

```kotlin
btnConfirmPayment.setOnClickListener {
    it.haptic(Haptic.SUCCESS)
    viewModel.confirmPayment(orderId)   // pago_confirmado
}
```

---

## 7. Menú lateral en perspectiva

Un **solo** valor de progreso (0 = cerrado, 1 = abierto) mueve todo: escala `0.82f`, `translationX`, radio `28dp` y scrim. Así nada se desfasa si el usuario interrumpe a mitad de camino.

Estructura XML esperada: `FrameLayout` raíz con el panel del menú detrás, y encima un `MaterialCardView` (`content`) que contiene la pantalla principal, más una View `scrim` transparente sobre el contenido para cerrar con un tap.

```kotlin
import androidx.dynamicanimation.animation.FloatValueHolder
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import com.google.android.material.card.MaterialCardView

class PerspectiveMenuController(
    private val content: MaterialCardView,
    private val scrim: View,
    private val openShiftPx: Float,           // distancia a la derecha, p. ej. 0.62f * ancho de pantalla
) {
    // El spring trabaja en 0..100: con 0..1 el umbral de "movimiento visible" lo detiene antes de tiempo.
    private val holder = FloatValueHolder(0f)
    private val anim = SpringAnimation(holder).apply {
        // Los setters de SpringAnimation/SpringForce devuelven `this`: en Kotlin se llaman como métodos.
        setSpring(
            SpringForce(0f)
                .setStiffness(SpringForce.STIFFNESS_MEDIUM)
                .setDampingRatio(1f)
        )
        setMinimumVisibleChange(0.1f)
        addUpdateListener { _, value, _ -> render(value / 100f) }
    }

    private var dragStartProgress = 0f

    var progress = 0f
        private set

    val isOpen get() = progress > 0.5f

    /** Tap en el botón de perfil o en la X. Sin rebote: no hubo gesto con momentum. */
    fun toggle() = settle(open = !isOpen, velocityPxPerSec = 0f)

    /** El dedo toca el contenido: se detiene cualquier animación en vuelo (interrumpible). */
    fun onDragStart() {
        anim.cancel()
        dragStartProgress = progress
    }

    /** Seguimiento 1:1 mientras el dedo está abajo. Sin spring ni curva; solo resistencia en los bordes. */
    fun onDrag(dxPx: Float) {
        render(rubberBand(dragStartProgress + dxPx / openShiftPx))
    }

    /** Al soltar: distancia O velocidad. Un flick basta. */
    fun onRelease(velocityPxPerSec: Float) {
        val flick = 800.dp
        val open = when {
            velocityPxPerSec > flick -> true
            velocityPxPerSec < -flick -> false
            else -> progress > 0.5f
        }
        settle(open, velocityPxPerSec)
    }

    private fun settle(open: Boolean, velocityPxPerSec: Float) {
        val target = if (open) 100f else 0f
        if (!content.context.animationsEnabled()) {
            anim.cancel(); holder.value = target; render(target / 100f); return
        }
        holder.value = progress * 100f      // parte desde donde está ahora
        // Rebote solo si el gesto traía velocidad.
        anim.spring.setDampingRatio(if (velocityPxPerSec != 0f) 0.8f else 1f)
        anim.setStartVelocity(velocityPxPerSec / openShiftPx * 100f)
        anim.animateToFinalPosition(target)
    }

    /** Pasado el borde (0 o 1) el elemento se mueve una fracción: resistencia, no tope duro. */
    private fun rubberBand(p: Float): Float = when {
        p < 0f -> p * 0.2f
        p > 1f -> 1f + (p - 1f) * 0.2f
        else -> p
    }

    private fun render(p: Float) {
        progress = p
        val s = 1f - 0.18f * p                         // 1.0 → 0.82
        content.scaleX = s
        content.scaleY = s
        content.translationX = openShiftPx * p
        content.radius = 28.dp * p.coerceAtLeast(0f)   // excepción documentada del skill
        scrim.alpha = p.coerceIn(0f, 1f)
        scrim.visibility = if (p > 0.01f) View.VISIBLE else View.GONE
    }
}
```

Notas:

- Los ítems del menú **no** hacen stagger: se abre muchas veces por sesión. El panel se desliza y los ítems ya están.
- El tap en `scrim` llama a `toggle()`. Conecta también el botón atrás (`onBackPressedDispatcher`) para cerrarlo si está abierto.
- Mide `openShiftPx` tras el layout (`doOnLayout`) para no depender de valores en `dp` fijos.
- Orden de un gesto: `onDragStart()` al tocar, `onDrag(dx)` en cada `ACTION_MOVE`, `onRelease(velocidad)` al soltar (obtén la velocidad con `VelocityTracker.computeCurrentVelocity(1000)`, en px/s). Mientras el dedo está abajo no pases por el spring.

---

## 8. Carrusel 3D con `ViewPager2`

El `PageTransformer` se evalúa en cada frame del scroll: el movimiento lo dicta el dedo (valores enlazados a `position`). No añadas animaciones propias encima.

```kotlin
import androidx.viewpager2.widget.ViewPager2
import kotlin.math.abs

class Carousel3DTransformer(
    private val maxAngle: Float = 28f,
    private val minScale: Float = 0.88f,
    private val minAlpha: Float = 0.55f,
) : ViewPager2.PageTransformer {

    override fun transformPage(page: View, position: Float) {
        val reduced = !page.context.animationsEnabled()
        val p = position.coerceIn(-1f, 1f)
        val a = abs(p)

        // Evita deformación excesiva al rotar vistas grandes.
        page.cameraDistance = 8000f * page.resources.displayMetrics.density

        // Si las páginas laterales miran hacia fuera, invierte el signo de maxAngle.
        page.rotationY = if (reduced) 0f else -maxAngle * p
        val s = if (reduced) 1f else 1f - (1f - minScale) * a
        page.scaleX = s
        page.scaleY = s
        page.alpha = 1f - (1f - minAlpha) * a
    }
}
```

Configuración:

```kotlin
binding.vpFeatured.apply {
    offscreenPageLimit = 3
    clipToPadding = false
    clipChildren = false
    (getChildAt(0) as RecyclerView).apply {
        clipToPadding = false
        clipChildren = false
        overScrollMode = RecyclerView.OVER_SCROLL_NEVER
    }
    setPadding(56.dp.toInt(), 0, 56.dp.toInt(), 0)
    setPageTransformer(CompositePageTransformer().apply {
        addTransformer(MarginPageTransformer(12.dp.toInt()))
        addTransformer(Carousel3DTransformer())
    })
}
```

**Reflejo inferior:** es un duplicado **estático** de la imagen dentro del layout de la página: `scaleY = -1f`, `alpha` ≈ 0.2, recortado a ~40 % de la altura y cubierto por un degradado a `#0B0E14`. Al estar dentro de la misma página, el transformer lo mueve junto con ella. No calcules el reflejo por frame ni uses blur.

**Sin autoplay.** Un carrusel que avanza solo es movimiento constante que no pidió el usuario.

---

## 9. `LiquidWaveView` del splash

```kotlin
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator

class LiquidWaveView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    // Todo preasignado: nada se crea dentro de onDraw.
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0B0E14.toInt() }
    private val path = Path()
    private val stripPx = 22.dp
    private val maxAmpPx = 28.dp
    private var animator: ValueAnimator? = null

    /** 0f = el fondo cubre toda la pantalla · 1f = solo queda la franja permanente de 22dp. */
    var drain = 0f
        set(value) { field = value.coerceIn(0f, 1f); invalidate() }

    fun drainTo(onEnd: () -> Unit = {}) {
        animator?.cancel()
        if (!context.animationsEnabled()) { drain = 1f; onEnd(); return }
        animator = ValueAnimator.ofFloat(drain, 1f).apply {
            duration = 700L
            interpolator = Motion.EaseInOut    // movimiento ya en pantalla
            addUpdateListener { drain = it.animatedValue as Float }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(a: Animator) { cancelled = true }
                // cancel() también dispara onAnimationEnd: no navegar si fue cancelada.
                override fun onAnimationEnd(a: Animator) { if (!cancelled) onEnd() }
            })
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        // El borde superior del líquido empieza por encima de la pantalla para que no queden huecos.
        val level = -maxAmpPx + (h - stripPx + maxAmpPx) * drain
        val amp = maxAmpPx + (stripPx * 0.4f - maxAmpPx) * drain   // la onda se calma al final

        path.reset()
        path.moveTo(0f, level)
        path.cubicTo(w * 0.25f, level - amp, w * 0.75f, level + amp, w, level)
        path.lineTo(w, h)
        path.lineTo(0f, h)
        path.close()
        canvas.drawPath(path, paint)
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        super.onDetachedFromWindow()
    }
}
```

Para que el empalme con la pantalla siguiente sea invisible:

- Usa la misma vista (o una variante `strip-only` de altura fija) con `drain = 1f` en el layout de la Activity siguiente. No debe interceptar toques (no clickable).
- Desactiva la transición por defecto entre Splash y la siguiente para que el último frame del drenado coincida con el primer frame de la nueva pantalla.
- Reserva `22dp` de padding inferior en las listas para que el contenido no quede bajo la franja.
- Lanza la navegación cuando `drainTo` termine (`onEnd`), y en paralelo precarga lo necesario. El splash no debe añadir espera artificial: con animaciones desactivadas, `drainTo` salta al estado final y navega al instante.
- `SessionManager.isFirstRun()` decide el destino igual que antes; no cambia por la animación.

---

## 10. Loops

Un loop es movimiento constante: `LinearInterpolator` (o `EaseOut` si es un pulso que se desvanece), un elemento por vez, y **siempre se cancela** en `onStop`/`onPause`.

**Radar de pedidos (solo el estado activo):**

```kotlin
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator

fun View.startPulse() {
    if (!context.animationsEnabled()) return
    stopPulse()
    val animator = ObjectAnimator.ofPropertyValuesHolder(
        this,
        PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.6f),
        PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.6f),
        PropertyValuesHolder.ofFloat(View.ALPHA, 0.5f, 0f),
    ).apply {
        duration = 1400L
        repeatCount = ValueAnimator.INFINITE
        interpolator = Motion.EaseOut
        start()
    }
    setTag(R.id.pulse_animator, animator)
}

fun View.stopPulse() {
    (getTag(R.id.pulse_animator) as? ObjectAnimator)?.cancel()
    alpha = 1f; scaleX = 1f; scaleY = 1f
}
```

En el adapter de pedidos: `startPulse()` solo en el estado vivo (por ejemplo `pago_pendiente`), `stopPulse()` en los demás, y también en `onViewRecycled`. En la Activity, detén todo en `onStop`.

**Cambio de estado (chip de estado):** crossfade de 150–200 ms entre colores. No hay slide ni scale.

**Escena 3D inclinada de bienvenida (fondo de `WelcomeFirstRunActivity`):**

```kotlin
fun View.startTiltedScene(travelPx: Float = 24.dp) {
    if (!context.animationsEnabled()) return
    cameraDistance = 8000f * resources.displayMetrics.density
    rotationX = 55f                       // plano inclinado (estático)
    ObjectAnimator.ofFloat(this, View.TRANSLATION_Y, 0f, travelPx).apply {
        duration = 6000L
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.REVERSE
        interpolator = android.view.animation.LinearInterpolator()
        start()
    }
}
```

Guarda el animador y cancélalo en `onPause`. La escena solo anima `translationY`; la inclinación es estática. Los botones inferiores son tocables desde el primer frame.

---

## 11. "Pop" de campana o carrito

Único lugar donde `OvershootInterpolator(1.1f)` es válido: una confirmación lúdica y puntual, provocada por un evento (llegó una alerta, se agregó un producto).

```kotlin
import android.view.animation.OvershootInterpolator

fun View.pop() {
    if (!context.animationsEnabled()) return
    animate().cancel()
    scaleX = 0.8f
    scaleY = 0.8f
    animate()
        .scaleX(1f).scaleY(1f)
        .setDuration(200L)
        .setInterpolator(OvershootInterpolator(1.1f))
        .start()
}
```

Combínalo con `haptic(Haptic.LIGHT)` en el mismo evento al agregar al carrito. No lo uses en cada recarga de notificaciones: solo cuando llega una alerta nueva.
