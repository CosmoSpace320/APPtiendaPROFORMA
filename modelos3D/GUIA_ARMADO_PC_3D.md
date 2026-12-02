# Armado de PC en 3D (estilo clay) — TacnaLaptop

Guía + kit para implementar el armado de PC animado. Reemplaza al plan anterior **solo en lo que toca al armado**: los pasos 3–7 del `PLAN_3D_Y_ANIMACIONES.md` (login, bienvenidas, pedidos) siguen valiendo.

## 0. Decisiones (leer primero)

| Tema | Decisión | Por qué |
|---|---|---|
| Estilo | **Clay claro**: piezas crema/grafito mate, bordes redondeados, sombra suave, sobre una mesa cálida. Sin luces tipo NVIDIA | Es lo que pediste (laptop clay + mesa de PIXEL). El **contorno verde** (#2ED18B) solo aparece al seleccionar, y se programa |
| Motor 3D | **three.js dentro de un WebView**, archivos locales, sin CDN | Tu app ya sirve assets locales por WebView (`Hardware3DModelView`). Armar una escena con varias piezas y animarlas es mucho más simple que con `model-viewer`. **No agregues Filament** salvo que el prototipo en tu teléfono vaya mal |
| Modelos | **Uno por categoría y variante, no uno por producto**. Se colocan en "anclas" del gabinete | El catálogo cambia; los modelos no |
| Fallback | Si falla WebGL/WebView → mostrar `clay_pc_armada.png` y seguir con el stepper 2D | El armado nunca debe depender del 3D |
| Un solo WebView 3D por pantalla | Nunca uno por tarjeta de lista | Memoria; es lo que más cierra apps |

Antes de añadir más 3D: confirma en un teléfono real que el cierre al cargar productos (carrusel) quedó resuelto. Copilot dijo que lo corrigió, pero no lo pudo probar en dispositivo.

## 1. Qué trae el kit

| Archivo | Copiar a | Notas |
|---|---|---|
| `assets/3d/parts/*.glb` (14 + `pc_armada.glb`) | `app/src/main/assets/3d/parts/` | 15–230 KB cada uno (hero 700 KB). Geometría propia: sin licencias |
| `assets/3d/parts/anchors.json` | igual | Posiciones de las anclas (referencia; las anclas reales van **dentro** de `gabinete.glb`) |
| `assets/3d/parts_manifest.json` | `app/src/main/assets/3d/` | Slot → anclas → variantes → archivo, y presets de cámara (valores iniciales, se afinan en el teléfono) |
| `res/drawable-nodpi/clay_*.png` | `app/src/main/res/drawable-nodpi/` | Miniatura transparente de cada pieza (stepper y fallback) |
| `tools/*.py` | `tools/` (opcional) | Regenerar/retocar. `PALETTE` en `generar_clay.py` cambia los colores; solo requiere `numpy` (+`Pillow` para los PNG) |
| `preview_kit_clay.png` | — | Cómo se ven. Es un render aproximado; en three.js se verá con tus luces |

Piezas: `gabinete`, `placa`, `cpu`, `cooler_stock`, `cooler_torre`, `ram`, `gpu` (3 ventiladores), `gpu_compacta` (2), `psu`, `ssd`, y periféricos `laptop`, `monitor`, `teclado`, `mouse`.

### Contrato de los modelos (no lo rompas al retocar)

- Metros, **Y arriba, el frente mira a +Z** (a la cámara). La placa está en una bandeja vertical, como en PIXEL.
- El **origen de cada pieza es su punto de montaje**: se coloca con `pieza.position.copy(ancla.position)`, sin rotación ni offsets.
- `gabinete.glb` contiene nodos vacíos con estos nombres: `slot_mobo`, `slot_cpu`, `slot_cooler`, `slot_ram_1..4`, `slot_gpu`, `slot_psu`, `slot_ssd`.
- Una pieza = un nodo raíz con su nombre de archivo. Materiales con nombres (`cream`, `graphite`, `mint`…) por si quieres teñirlos desde código.

## 2. Backend (CI4): lo que falta para que el catálogo "hable" con el 3D

Solo vi la lista de tablas de phpMyAdmin, no sus columnas. Copilot debe **leer las migraciones y los Models existentes** antes de proponer nada. Con 39 categorías, mapear por nombre es frágil, así que propongo columnas nuevas, todas **opcionales (NULL)** para no romper la app actual:

| Tabla | Columna | Ejemplo | Para qué |
|---|---|---|---|
| `categorias` | `slot_pc` VARCHAR(20) NULL | `cpu`, `placa`, `ram`, `gpu`, `ssd`, `psu`, `cooler`, `gabinete`, `periferico` | Qué categorías participan en el armado y en qué ranura |
| `productos` | `variante_3d` VARCHAR(20) NULL | `torre`, `2fan` | Elige el modelo si hay varios; vacío = `default` |
| `productos` | `specs` JSON NULL | ver abajo | Compatibilidad real (fase 2) |

```json
// CPU
{"socket":"AM5","tdp_w":105}
// Placa
{"socket":"AM5","ram_tipo":"DDR5","ram_slots":4,"formato":"ATX"}
// RAM
{"tipo":"DDR5","modulos":2,"gb_total":32}
// GPU
{"tdp_w":220,"largo_mm":300}
// Fuente / Cooler / Gabinete
{"watts":650}   {"alto_mm":155,"sockets":["AM5","LGA1700"]}   {"max_gpu_mm":330,"max_cooler_mm":160}
```

`GET /productos` y `GET /categorias` devuelven esos campos (nullable). En Android se leen como opcionales **sin tocar la validación de `null` de `Product.kt`**.

## 3. Cómo se arma la escena (estilo objetivo)

- **Cámara** perspectiva, fov 30, cerca (preset `general`), con arrastre limitado (±35° en horizontal, poco vertical), sin zoom por pellizco (choca con el scroll).
- **Luces**: hemisférica cálida suave + una direccional cálida con sombra (mapa 1024) + relleno frío sin sombra. Tone mapping ACES, `outputColorSpace` sRGB, `pixelRatio = min(devicePixelRatio, 2)`.
- **Mesa**: losa redondeada tono madera/arcilla cálida (#6B4F3A como punto de partida) + `ShadowMaterial` para la sombra de contacto. Fondo del canvas **transparente** (`alpha: true`) para que se vea el degradado de la app.
- **Renderizado bajo demanda**: el bucle `requestAnimationFrame` corre solo mientras hay una animación o el usuario arrastra. Quieto = 0 % GPU.
- **Movimiento** (coherente con `emil-android`): entrada de pieza **350 ms con curva `cubic-bezier(0.23,1,0.32,1)`** (la misma `EaseOut`), desde +Z/arriba, `scale 0.96→1`; salida 180 ms; cámara a presets en 450 ms con la misma curva. Todo interrumpible: si eligen otra pieza a mitad, parte desde el estado actual. Con animaciones del sistema desactivadas → colocación instantánea (Kotlin pasa `reduceMotion`).
- **Selección**: contorno verde con la técnica del casco invertido (abajo). Se activa al tocar la pieza o al enfocar su paso.

### Código de referencia

La lógica de anclas la probé cargando los GLB con `GLTFLoader` en Node (anclas encontradas, sin solapes entre piezas). **El render, los eventos táctiles y el contorno no los pude probar**: es un punto de partida que Copilot debe verificar.

```js
// Curva EaseOut de Motion.kt
function bezier(x1, y1, x2, y2) {
  const cx = 3 * x1, bx = 3 * (x2 - x1) - cx, ax = 1 - cx - bx;
  const cy = 3 * y1, by = 3 * (y2 - y1) - cy, ay = 1 - cy - by;
  const sx = t => ((ax * t + bx) * t + cx) * t, sy = t => ((ay * t + by) * t + cy) * t;
  const dx = t => (3 * ax * t + 2 * bx) * t + cx;
  return x => { let t = x; for (let i = 0; i < 6; i++) { const e = sx(t) - x; if (Math.abs(e) < 1e-5) break; const d = dx(t); if (Math.abs(d) < 1e-6) break; t -= e / d; } return sy(t); };
}
const easeOut = bezier(0.23, 1, 0.32, 1);

// Montaje: el origen de la pieza ya es su punto de montaje
function attach(caseRoot, anchors, model, slotName) {
  const a = anchors[slotName];            // se llenan con caseRoot.traverse(o => o.name.startsWith('slot_'))
  model.position.copy(a.position);
  caseRoot.add(model);
  return model;
}

// Contorno verde: casco invertido, extruido por la normal (no depende del pivote)
function addOutline(root, color = 0x2ED18B, width = 0.0035) {
  const outs = [];
  root.traverse(o => {
    if (!o.isMesh || o.name === '__outline') return;
    const mat = new THREE.MeshBasicMaterial({ color, side: THREE.BackSide });
    mat.onBeforeCompile = sh => {
      sh.vertexShader = sh.vertexShader.replace('#include <begin_vertex>',
        `#include <begin_vertex>\n transformed += normalize(normal) * ${width.toFixed(5)};`);
    };
    const m = new THREE.Mesh(o.geometry, mat); m.name = '__outline'; o.add(m); outs.push(m);
  });
  return () => outs.forEach(m => m.parent && m.parent.remove(m));   // quitar contorno
}
```

### Archivos locales de three.js (sin CDN)

Descarga **una versión exacta** de `three` desde npm (probé con 0.187.0) y copia con su estructura original, porque los módulos se importan entre sí:

```
assets/3d/stage/vendor/three/build/three.module.js
assets/3d/stage/vendor/three/build/three.core.js          <- obligatorio en las versiones recientes
assets/3d/stage/vendor/three/examples/jsm/loaders/GLTFLoader.js
assets/3d/stage/vendor/three/examples/jsm/utils/BufferGeometryUtils.js
assets/3d/stage/vendor/three/examples/jsm/utils/SkeletonUtils.js
assets/3d/stage/index.html     <- <script type="importmap"> con "three" -> ./vendor/three/build/three.module.js
assets/3d/stage/stage.js
```

## 4. Pasos con prompts para Copilot

**Cabecera** (cópiala al inicio de cada prompt):

> Lee `docs/design-system/MASTER.md`, `.github/copilot-instructions.md`, `.github/skills/emil-android/SKILL.md`, `RECIPES.md` y `docs/GUIA_ARMADO_PC_3D.md`. Aplica la compuerta del skill y dime el resultado en una línea. No toques `ApiConfig.kt`, Volley, ni la validación de `null` de `Product.kt`. Ninguna animación bloquea una petición de red ni un toque. Si una API no existe en la versión instalada, corrígela con lo que diga el compilador; no inventes APIs ni versiones. Al terminar compila con `.\gradlew.bat :app:assembleDebug`, corrige errores y dime qué archivos cambiaste.

### Paso 1 — Integrar assets (sin tocar pantallas)
> [CABECERA] Copia `assets/3d/parts/*`, `parts_manifest.json` y `res/drawable-nodpi/clay_*.png` del kit a sus rutas. Descarga three.js (versión exacta, dime cuál) y colócalo en `assets/3d/stage/vendor/three/` con la estructura de la guía, sin CDN. No cambies `Hardware3DModelView` ni los GLB que ya existen. Dime el tamaño del APK antes y después.

### Paso 2 — Escena `stage` y su prueba (el paso que desbloquea todo)
> [CABECERA] Crea `assets/3d/stage/index.html` y `stage.js` con three.js: escena clay según la sección 3 (mesa, luces, sombra, cámara, render bajo demanda). Carga `gabinete.glb`, lee sus nodos `slot_*` y expón `window.TacnaStage` con: `setPart(slot, variante|null)`, `setRam(n)`, `highlight(slot|null)`, `focus(preset)`, `clear()`, `setReduceMotion(bool)`. Usa `parts_manifest.json`. Animaciones: entrada 350 ms / salida 180 ms con la curva EaseOut de la guía, interrumpibles. Avisa a Android con `AndroidBridge.onEvent(json)` (`ready`, `partTapped`, `error`). Crea `PcStageView` (WebView con `WebViewAssetLoader`, fondo transparente, `onPause/onResume/release` ligados al ciclo de vida, cola de comandos hasta `ready`) y una `PcStageTestActivity` (solo debug) con botones para poner/quitar cada pieza.

**Éxito:** en tu teléfono las piezas entran en sus ranuras, el contorno verde se ve, y pasar la app a segundo plano y volver no la cierra. Si el WebView no abre WebGL, se muestra `clay_pc_armada.png`.

### Paso 3 — Backend
> [CABECERA] En el proyecto CodeIgniter 4, lee las migraciones y Models existentes de `categorias` y `productos` (no asumas nombres de columnas). Crea una migración con `categorias.slot_pc`, `productos.variante_3d` y `productos.specs` (JSON), todas NULL, con `down()` reversible. Incluye los campos en la respuesta de `GET /productos` y `GET /categorias` y actualiza `docs/CONTRATO_API_MOVIL_TACNALAPTOP.md`. No cambies nada de lo que la app actual ya consume. Dame un SQL de prueba para asignar `slot_pc` a las categorías existentes (lista las 39 y propón el mapeo; yo lo reviso).

### Paso 4 — `BuildPcActivity` conectada
> [CABECERA] Integra `PcStageView` en la mitad superior de `BuildPcActivity` (altura fija) y el stepper 2D en la inferior; un solo WebView. Al elegir un producto: `setPart(slot_pc, variante_3d)`, `focus(slot)` y `highlight(slot)` 1,5 s. RAM: `setRam(n)` según los módulos. Al quitar: salida de 180 ms. El total usa el contador animado de `RECIPES.md`. Si `slot_pc` es null, el producto se lista pero no tiene 3D. Sin cambios en el envío de pedido/proforma. Con animaciones del sistema desactivadas, todo es instantáneo. Mientras el usuario arrastra el modelo, el `ScrollView` no debe moverse.

### Paso 5 — Botón "Revisar"
> [CABECERA] Crea `BuildChecker` (Kotlin puro, con pruebas unitarias). Fase 1 (sin `specs`): faltantes obligatorios (placa, procesador, ≥1 RAM, fuente, almacenamiento) como **error**; sin GPU, 1 solo módulo de RAM y cooler stock como **aviso/mejora**. Fase 2 (si hay `specs`): las reglas de la tabla de la sección 5. Cada resultado trae el `slot` afectado para hacer `focus(slot)` y contorno **ámbar** (error) o **verde** (ok) al tocarlo. Las mejoras (p. ej. cooler de torre) pueden enlazar a productos reales del catálogo.

### Paso 6 — Bienvenidas y periféricos (delight, nivel "raro")
> [CABECERA] En `WelcomeFirstRunActivity` reproduce **una vez** el armado automático de `pc_armada` (piezas entrando en secuencia, ≤ 1,5 s en total, tocable desde el primer frame) con `AtmosphereView` detrás. En Login y la bienvenida por rol usa `clay_laptop` / `laptop.glb` con el visor local existente (`Hardware3DModelView`), apuntando a los archivos nuevos sin sobrescribir los viejos. `monitor`, `teclado` y `mouse` quedan disponibles para las categorías de periféricos y para un futuro "setup completo".

## 5. Reglas de "Revisar"

| Regla | Fase | Datos | Tipo |
|---|---|---|---|
| Falta placa / CPU / RAM / fuente / almacenamiento | 1 | solo `slot_pc` | Error |
| Sin tarjeta gráfica | 1 | — | Aviso (válido si el CPU trae gráficos integrados) |
| Un solo módulo de RAM | 1 | — | Mejora (dual channel) |
| Cooler stock | 1 | — | Mejora (cooler de torre) |
| Socket CPU = socket placa | 2 | `socket` | Error |
| Tipo de RAM = tipo que soporta la placa; módulos ≤ ranuras | 2 | `ram_tipo`, `ram_slots` | Error |
| Fuente ≥ (TDP CPU + TDP GPU + 100 W) × 1,25 | 2 | `watts`, `tdp_w` | Error/aviso |
| Largo de GPU ≤ `max_gpu_mm` del gabinete | 2 | `largo_mm` | Error |
| Alto del cooler ≤ `max_cooler_mm`; cooler soporta el socket | 2 | `alto_mm`, `sockets` | Error |
| Sin gráficos integrados y sin GPU dedicada | 1 | familia/modelo de CPU | Aviso naranja, no bloqueante: no habrá salida de video |
| Formato de placa, largo de GPU y espacio de cooler/radiador | 1.1 | medidas y formato explícitos de producto | Aviso naranja si se detecta conflicto; si faltan medidas, no afirmar incompatibilidad |
| Cantidad de módulos RAM y unidades NVMe M.2 | 1.1 | ranuras explícitas; estimación por chipset/formato si faltan | Aviso naranja al superar el máximo; amarillo para un solo módulo RAM |
| Conector 12VHPWR/16-pin, certificación y margen de la fuente | 1.1 | especificación de GPU y PSU | Aviso amarillo para conector/certificación no confirmados; cálculo de watts conserva margen de 25% |
| HDD como único almacenamiento y respaldo eléctrico | 1.1 | tipo de unidad y consumo estimado | Consejo amarillo para SSD de sistema y UPS/estabilizador |

La regla de la fuente es una **estimación práctica**, no una certificación. Dilo en la interfaz ("recomendado") y no prometas compatibilidad al 100 %.

Las reglas de catálogo normalizadas están en [`pc_compatibility_rules.json`](./pc_compatibility_rules.json), schema `1.1.0`. `PcCompatibilityBrain` replica estas reglas en Kotlin (el motor existente no carga este JSON dinámicamente), normaliza con NFD, remueve marcas diacríticas y usa Regex insensible a mayúsculas. Los límites M.2 derivados de chipset/formato son estimaciones, pues el catálogo actual no incluye las especificaciones exactas de cada placa. Las dimensiones físicas y conectores solo generan un conflicto medible si ambos productos incluyen los datos correspondientes.

## 6. Verificar en el teléfono

1. Build **release** (o al menos un gama media). El emulador y el debug engañan.
2. Escala de duración del animador = 5x para ver las curvas.
3. Poner las 8 piezas, quitarlas y cambiarlas rápido: sin saltos ni piezas duplicadas.
4. Animaciones del sistema desactivadas: todo instantáneo.
5. App a segundo plano y de vuelta: la escena sigue y no se cierra.
6. Arrastrar el modelo dentro del scroll: el scroll no se mueve.
7. Si se ve oscura o muy plana, se ajustan intensidades de luz y el color de la mesa en `stage.js`.

## 7. Qué verifiqué y qué no

- **Sí**: los 15 GLB pasan el validador oficial de Khronos (0 errores, 0 avisos); se cargan con `GLTFLoader` de three.js; las 10 anclas existen y las piezas no se solapan al montarlas; los renders de `preview_kit_clay.png` salen de leer los GLB reales.
- **No**: no los vi en un WebView/Android real ni medí rendimiento; el JS de la sección 3 (tween, contorno, eventos táctiles) es de referencia y sin ejecutar con WebGL; los presets de cámara son valores iniciales; la API y la base de datos no las toqué, solo vi la lista de tablas.
- Los modelos son **estilizados y simples** a propósito (500–8000 triángulos cada uno). Para un acabado más "clay" de ilustración (bordes y sombras horneadas) el siguiente paso es retocarlos en Blender; el contrato de anclas y pivotes se mantiene.
