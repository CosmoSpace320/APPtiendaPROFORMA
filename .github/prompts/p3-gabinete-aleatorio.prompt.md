---
description: 'Gabinete aleatorio, perfiles por gabinete y autoajuste de piezas'
agent: 'agent'
---
# P3 — Gabinete aleatorio, perfiles por gabinete y autoajuste

**Modo:** Agent. Haz solo lo que pide este prompt y solo en los archivos permitidos.

**Archivos a leer primero:**
- `app/src/main/assets/3d/parts_manifest.json`
- `app/src/main/assets/3d/stage/stage.js`
- `app/src/main/java/com/example/tacnalaptop_servicios_web/ui/showcase/PcStageView.kt`
- `app/src/main/java/com/example/tacnalaptop_servicios_web/BuildPcActivity.kt`
- `app/src/main/java/com/example/tacnalaptop_servicios_web/PcCompatibilityBrain.kt`
Léelos completos con las herramientas de lectura del agente antes de editar (son archivos grandes).

**Skills a usar:** `tacnalaptop-colocacion-3d`.

Este prompt es autocontenido. Si algo no coincide con el código real, dilo y propone la alternativa antes de cambiar nada.

**Archivos permitidos:** `app/src/main/assets/3d/stage/stage.js`, `app/src/main/assets/3d/stage/index.html`, `app/src/main/java/com/example/tacnalaptop_servicios_web/ui/showcase/PcStageView.kt`, `app/src/main/java/com/example/tacnalaptop_servicios_web/BuildPcActivity.kt` (solo las funciones indicadas), `PcCompatibilityBrain.kt` (solo `modelVariant`).

### Hallazgos de código
- `BuildPcActivity.kt` (~línea 367): `stageView.setCase("negro")` **fijo**, ignora el producto elegido.
- `BuildPcActivity.kt` (~línea 352): al quitar el gabinete se llama `setCase(null)` → carga `default`, que se dibuja como **esqueleto translúcido con contornos** (el "blanco con líneas").
- `variantFor()` busca la categoría `"case"`, pero en `pc_compatibility_rules.json` la clave es `"gabinete"`; nunca coincide.
- `stage.js` (~línea 415): el ajuste de offset de GPU solo existe para `gamer_vidrio`; el resto de variantes (`negro`, `gamer_vidrio_v2`) no tiene ajuste propio.

### Prompt

Contexto: visor 3D del Armador (`stage.js`, `PcStageView.kt`, `BuildPcActivity.kt`). Requiere que P2 ya esté aplicado (existen `caseProfiles` en el manifest). Lee los archivos completos.

OBJETIVO
A) Que el gabinete mostrado sea ALEATORIO entre los modelos sólidos disponibles (negro, gamer_vidrio, gamer_vidrio_v2), en vez de fijo.
B) Que cualquier gabinete deje las piezas bien colocadas (sin salirse ni cruzar puertas/ventiladores).
C) Que `default` (esqueleto translúcido) deje de usarse como "gabinete elegido".

TAREAS
1. Kotlin, selección del modelo:
   - Crea `object CaseVariantPicker` (o función pura testeable) con `pick(productId: String?, productName: String?, pool: List<String>, sessionSeed: Long): String`.
   - Pool = variantes del manifest para `case` SIN `default`.
   - Reglas: si el nombre del producto contiene "vidrio", "glass" o "tempered" → prioriza variantes `gamer_vidrio*`; si contiene "negro" o "black" → `negro`. En otro caso, elección determinista por `hash(productId) % pool.size` para que el mismo producto se vea siempre igual.
   - Si NO hay gabinete elegido todavía: usa una variante aleatoria con `sessionSeed` fijo por sesión del Armador (estable mientras la pantalla esté abierta).
   - Evita repetir la misma variante dos veces seguidas cuando el usuario cambia de gabinete (si el hash da la actual, toma la siguiente del pool).
2. `BuildPcActivity.kt`:
   - Reemplaza `stageView.setCase("negro")` por `stageView.setCase(CaseVariantPicker.pick(...))`.
   - Al quitar el gabinete NO llames `setCase(null)` ni cargues `default`: mantén la variante aleatoria de sesión.
   - Corrige `variantFor()`/`modelVariant`: la clave de reglas es `"gabinete"`, no `"case"`. Alinea el mapeo slot→categoría con las claves reales de `pc_compatibility_rules.json` (`gabinete`, `ram`, `cooler`, `gpu`, `almacenamiento`, `placa`, `cpu`, `psu`).
3. `stage.js`:
   - Quita la condición `caseRoot?.userData.caseVariant === 'gamer_vidrio'` de `placePart` y reemplázala por lectura de `manifest.caseProfiles[variante]` (offset de GPU, de RAM, de CPU, `gpuVariantOverride`).
   - `startAssembler`: carga inicialmente una variante sólida recibida desde Kotlin (nuevo parámetro opcional `initialCase`); `default` solo se usa como placeholder mientras carga y se libera luego.
   - Autoajuste en `placePart`: tras colocar una pieza, calcula su `Box3` en mundo y compáralo con los límites del gabinete (`gpuMaxX` y el bounding box del gabinete menos un margen de 5 mm). Si la pieza excede: (a) si es GPU y existe variante compacta, cámbiala; (b) si no, escala uniformemente hasta máximo 0.85 y reposiciónala; (c) si aun así no cabe, emite el evento `partError` con el detalle y deja la pieza sin colocar. Nunca dejar piezas atravesando la pared trasera, la puerta o los ventiladores frontales.
   - Al cambiar de gabinete (`setCase`) reposiciona TODAS las piezas ya instaladas con el perfil del nuevo gabinete y libera (`dispose`) geometrías, materiales y texturas del gabinete anterior.
   - Modo debug: si la URL tiene `?debug=1`, dibuja `Box3Helper` de cada pieza y del interior del gabinete, y muestra en consola la tabla "pieza → caja → ¿cabe?". Desactivado por defecto.
4. `PcStageView.kt`: agrega `fun setCase(variant: String)` que valide contra la lista del manifest (si la variante no existe, usa la primera sólida) y reenvíe a JS. Mantén la cola `pendingCommands` hasta `ready`.
5. Pruebas manuales documentadas: para cada gabinete (3 sólidos) × cada tipo de pieza (GPU 3 ventiladores, GPU compacta, RAM x1 y x2, cooler torre y líquido, PSU, SSD) comprobar visualmente y anotarlo en el documento de cambios.

NO HAGAS
- No modifiques `.glb` ni el manifest (eso fue P2). Si falta un dato, repórtalo.
- No cambies el flujo de pasos del Armador ni la UI nativa.
- No hagas el cambio de gabinete con recargas del WebView: debe ser en caliente.

CRITERIOS DE ACEPTACIÓN
- Cada sesión nueva muestra un gabinete sólido distinto (según semilla) y nunca el esqueleto `default` como gabinete final.
- Elegir un producto de gabinete muestra siempre la misma variante para ese producto.
- Con `?debug=1`, ninguna pieza queda fuera de su gabinete en ninguna de las 3 variantes.
- Cambiar de gabinete con piezas ya instaladas las reubica sin parpadeo y sin saltos.

ENTREGABLE: `docs/CAMBIOS_GABINETE_ALEATORIO.md`.
