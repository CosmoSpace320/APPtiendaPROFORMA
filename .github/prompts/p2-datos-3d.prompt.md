---
description: 'Datos 3D: corregir RAM, GPU y gabinete gamer_vidrio en el manifest'
agent: 'agent'
---
# P2 — Datos 3D: corregir RAM, GPU y el gabinete `gamer_vidrio`

**Modo:** Agent. Haz solo lo que pide este prompt y solo en los archivos permitidos.

**Archivos a leer primero:**
- #file:../../app/src/main/assets/3d/parts_manifest.json
- #file:../../app/src/main/assets/data/pc_compatibility_rules.json
- #file:../../validate_parts_manifest.js

**Skills a usar:** `tacnalaptop-colocacion-3d`.

Este prompt es autocontenido. Si algo no coincide con el código real, dilo y propone la alternativa antes de cambiar nada.

**Archivos permitidos:** `app/src/main/assets/3d/parts_manifest.json`, `app/src/main/assets/3d/parts/anchors.json` (si aplica), `app/src/main/assets/data/pc_compatibility_rules.json`. Los `.glb` NO se editan.

### Hallazgos (medidos desde los `.glb`)

| # | Hallazgo | Evidencia |
|---|---|---|
| 1 | **RAM enterrada en la placa.** El manifest rota la RAM `[0, -π/2, 0]` y la escala `[1,1,0.5]`: queda como una placa plana de ~8 mm pegada al PCB (z ≈ -0.102…-0.094) *dentro* de la geometría de la placa madre. Sin esa rotación quedaría de pie (perpendicular a la placa), que es lo correcto | `ram.glb`: 0.008 × 0.115 × 0.03 |
| 2 | **`gamer_vidrio` tiene anclas distintas** a `default`/`negro`/`v2` y es más angosto (0.30 m contra 0.40 m) | RAM flota ~6.5 cm sobre la placa; GPU sobresale ~2 cm por la pared trasera; CPU desfasada (-0.01, +0.02) respecto al socket |
| 3 | **GPU larga (0.26 m) invade puerta/ventiladores** frontales en `negro` y `v2` (llega a x≈0.19; puerta desde 0.146, ventiladores v2 en 0.168–0.193) | medición de bounding boxes |
| 4 | **`gpu_compacta.glb` existe pero no se usa**: las reglas JSON mapean "2fan" a `gpu_compacta.glb`, pero el manifest mapea "2fan" a `gpu.glb` | `validate_parts_manifest.js` lo confirma |
| 5 | **GPU hundida ~8 mm en el PCB** (su cara trasera queda en z=-0.108) | offset z = 0 |

### Prompt

Contexto: kit 3D de TACNALAPTOP. Lee `parts_manifest.json`, `pc_compatibility_rules.json` (sección `modelos_3d`) y ejecuta `node validate_parts_manifest.js` ANTES de cambiar nada, para tener la línea base.

OBJETIVO: corregir datos del manifest para que RAM, GPU y demás piezas queden bien colocadas en TODOS los gabinetes. Solo se editan JSON; no se editan `.glb` ni `stage.js` en este prompt.

TAREAS
1. RAM: en `slots.ram.variants` (default y ram_rgb) quita la rotación `[0, -π/2, 0]` y la escala `[1,1,0.5]` (déjalas en rotación `[0,0,0]` y escala `[1,1,1]`). La RAM debe quedar de pie: espesor en X, largo en Y, sobresaliendo de la placa en +Z. Verifica con el validador que ya no queda dentro del PCB de la placa (el frente del PCB está ~0.008 sobre el ancla de la placa). Si el validador no mide esto, deja constancia en el documento de cambios y yo lo valido visualmente.
2. GPU: unifica el mapeo. La variante "2fan" debe apuntar a `gpu_compacta.glb` (como dicen las reglas en `pc_compatibility_rules.json`); "3fan" y default a `gpu.glb`. Verifica que `pc_compatibility_rules.json` y `parts_manifest.json` digan exactamente lo mismo. Define para `gpu_compacta` su propia rotación/offset/escala (misma orientación que `gpu.glb`: eje largo a lo largo de X).
3. GPU en Z: sube el offset Z de la GPU entre +0.01 y +0.02 para que no quede hundida en el PCB. Empieza en +0.012 y deja el valor documentado; lo afinaré mirando el visor.
4. `gamer_vidrio`: sustituye el parche de `stage.js` (se hará en P3) por datos en el manifest. Agrega por cada gabinete una sección `caseProfiles.<variante>` con: `gpuMaxX` (límite en X para la punta de la GPU), `gpuOffset`, `gpuVariantOverride` (por ejemplo, `compacta` en `gamer_vidrio`), y `anchorsFromGLB: true`. Valores iniciales sugeridos (RECONFIRMAR midiendo los `.glb`): default `gpuMaxX 0.19`, negro `0.14`, gamer_vidrio_v2 `0.16`, gamer_vidrio `0.105`.
5. Para `gamer_vidrio`: documenta las anclas del `.glb` que están mal respecto a la placa (RAM y=0.32 flotando sobre una placa cuyo borde superior está en y≈0.37; GPU z≈-0.096 con pared trasera en z≈-0.12; CPU desfasada respecto al socket de la placa). Como no se editan `.glb`, define offsets compensatorios en `caseProfiles.gamer_vidrio` (`ramOffset`, `cpuOffset`, `gpuOffset`) para dejar cada pieza dentro de su gabinete: RAM a la altura del slot de la placa, CPU centrada en el socket (la placa tiene el socket a (-0.03, +0.05) relativo a su origen), GPU sin sobresalir de la pared trasera.
6. Corre `node validate_parts_manifest.js` al final: debe terminar sin errores y sin warnings nuevos.

NO HAGAS
- No cambies archivos `.glb`, ni `stage.js`, ni Kotlin.
- No renombres claves existentes del manifest; solo agrega y corrige valores.

CRITERIOS DE ACEPTACIÓN
- El validador pasa.
- Manifest y reglas JSON coinciden en todas las variantes de GPU.
- Tabla en el documento de cambios con, por cada gabinete y pieza, las coordenadas finales de la caja de la pieza y si queda dentro del gabinete.

ENTREGABLE: `docs/CAMBIOS_DATOS_3D.md`.
