---
description: 'Rendimiento del visor 3D'
agent: 'agent'
---
# P5 — Rendimiento del visor 3D

**Modo:** Agent. Haz solo lo que pide este prompt y solo en los archivos permitidos.

**Archivos a leer primero:**
- `app/src/main/assets/3d/stage/stage.js`
- `app/src/main/assets/3d/stage/index.html`
- `app/src/main/java/com/example/tacnalaptop_servicios_web/ui/showcase/PcStageView.kt`
- `app/src/main/java/com/example/tacnalaptop_servicios_web/BuildPcActivity.kt`
Léelos completos con las herramientas de lectura del agente antes de editar (son archivos grandes).

**Skills a usar:** `tacnalaptop-colocacion-3d`.

Este prompt es autocontenido. Si algo no coincide con el código real, dilo y propone la alternativa antes de cambiar nada.

**Archivos permitidos:** `stage/stage.js`, `stage/index.html`, `PcStageView.kt`, `BuildPcActivity.kt` (solo ciclo de vida).

### Hallazgos
- `stage.js`: `antialias: true`, `powerPreference: 'high-performance'` y sombras PCF suaves en todos los móviles; la luz principal proyecta sombras con `mapSize 1024` pero con el frustum por defecto (resolución desperdiciada).
- El render loop sigue activo mientras haya animaciones o mixers, aunque nada cambie.
- Los `.glb` no se cachean y la liberación de recursos al cambiar de pieza/gabinete debe verificarse.

### Prompt

Contexto: visor three.js dentro de WebView (`stage.js`, `index.html`, `PcStageView.kt`). Mide antes y después: anota FPS promedio y tiempo de carga del gabinete en el documento de cambios (usa `performance.now()` y `renderer.info`).

OBJETIVO: que el visor corra fluido en teléfonos de gama media/baja sin cambiar cómo se ve a simple vista.

TAREAS
1. Resolución adaptativa: `renderer.setPixelRatio(Math.min(window.devicePixelRatio, 1.75))`. Si el FPS medio de los primeros 2 segundos es < 40, baja a 1.25 y desactiva antialias en la siguiente carga.
2. Antialias solo si el dispositivo lo aguanta (`navigator.hardwareConcurrency >= 6` o decisión por la medición anterior). Quita `powerPreference: 'high-performance'` si no mejora (bate en gama baja); dímelo con datos.
3. Sombras: desactívalas por defecto en móvil. Si se conservan, usa `BasicShadowMap` o `PCFShadowMap`, `mapSize 512`, ajusta el frustum de la luz (`left/right/top/bottom`) al tamaño real del gabinete, y que solo el gabinete y las piezas grandes proyecten.
4. Render bajo demanda: no renderices en cada frame si no hay cambios. Usa una bandera `needsRender` que se activa con controles, cambios de pieza, animaciones y mixers; mientras haya `OrbitControls` con amortiguación, renderiza hasta que se estabilice.
5. Pausa total cuando la app no está visible: expón `stage.pause()` y `stage.resume()` y llámalos desde Kotlin en `onPause`/`onResume` de la actividad junto con `webView.onPause()`/`onResume()`. En `onDestroy`, quita el WebView del padre, `loadUrl("about:blank")`, `destroy()`.
6. Caché de modelos: `Map<url, Promise<GLTF>>` y reutiliza con `SkeletonUtils.clone`. Al cambiar de gabinete o quitar una pieza, `dispose()` de geometrías, materiales y texturas que ya no se usen; verifica con `renderer.info.memory` que no crezcan las geometrías/texturas con cada cambio.
7. Precarga: tras `ready`, precarga en segundo plano (`requestIdleCallback` o `setTimeout`) los `.glb` de las piezas más probables (placa, CPU, RAM) sin bloquear el hilo principal. Muestra el indicador de carga ya existente solo para la primera carga.
8. Android: `webView.setLayerType(View.LAYER_TYPE_HARDWARE, null)` solo si aún no está activo por defecto; desactiva `setSupportZoom`/`builtInZoomControls`; evita `evaluateJavascript` repetidos por frame (agrupa comandos).

NO HAGAS
- No cambies modelos, materiales ni colores.
- No elimines el modo "showcase" final; solo hazlo eficiente.

CRITERIOS DE ACEPTACIÓN
- FPS medio igual o mejor y sin picos de memoria al cambiar de gabinete 10 veces seguidas (`renderer.info.memory.geometries/textures` estables).
- Con el teléfono en segundo plano, el uso de CPU/GPU del WebView baja a casi 0.
- El visor sigue respondiendo a gestos (rotar, zoom, tocar pieza).

ENTREGABLE: `docs/CAMBIOS_RENDIMIENTO_3D.md` con tabla antes/después.
