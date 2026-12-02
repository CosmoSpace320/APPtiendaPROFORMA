# GUIA_INTEGRACION_KOTLIN_THREEJS

## Archivos
| Ruta (dentro de `app/src/main/`) | Uso |
|---|---|
| `assets/data/pc_compatibility_rules.json` | Cerebro v2.0.0 (UTF-8). Cargar una vez al iniciar el Armador. |
| `assets/3d/parts_manifest.json` | Variantes `.glb`, anclas y `camara_presets`. |
| `assets/3d/parts/gabinete_*.glb` | Gabinetes (`gabinete_gamer_vidrio.glb` = v1 con vidrio y `glass_panel`; `_v2` = variante alternativa). |
| `res/drawable-nodpi/clay_gabinete_*.png` | Miniaturas de los gabinetes. |

## 1. Motor en Kotlin (resumen)
```kotlin
fun normalizar(s: String): String =
    java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{M}"), "")
        .replace(Regex("[™®©]"), " ")
        .replace(Regex("""[\-_/,;:()\[\]"']"""), " ")
        .replace(Regex("\\s+"), " ").trim()

// texto principal = modelo + nombre + marca ; secundario = descripcion
fun principal(p: Producto) = normalizar("${p.modelo} ${p.nombre} ${p.marca}")
```
- Cada `patron` se compila una sola vez: `Regex(patron)` (sin flags: el texto ya viene en minusculas y sin acentos).
- **Modelo de CPU** (socket, W, iGPU): solo `principal()`. La `descripcion` NO se usa para CPU (en placas suele nombrar procesadores).
- Listas `primer_match`: recorrer en orden y quedarse con la primera coincidencia. `cooling_tiers.disparadores`: gana el nivel mayor.
- Referencia ejecutable de TODA la logica: `tools/pc_rules_engine.py` (clase `Engine`). Portar metodo a metodo:
  `categoria, cpu_socket, placa, ram, enfriamiento, cooler, igpu, cpu_w, gpu_w, psu_estado` (v1) y
  `formato_placa, formato_gabinete, compat_formato, m2_puertos, canal_dual, solo_hdd, ups, holgura_gpu, holgura_cooler, conectores, modelo_3d` (v2).
- Severidades: `verde`, `amarillo`, `naranja` (conflicto tecnico no bloqueante), `rojo`, `info`. Mensajes en `reglas_cruce.reglas[].mensaje` y en cada seccion nueva.
- Fuente: `total = CPU + GPU + 50 W`; rojo si fuente < total, amarillo si < total x 1.25, verde si no. UPS: `ceil(total x 1.25)`.

## 2. Elegir el .glb (`modelos_3d`)
```kotlin
fun variante(categoria: String, texto: String): Pair<String, String>? =
    rules.modelos3d[categoria]?.firstOrNull { Regex(it.patron).containsMatchIn(texto) }?.let { it.variante to it.archivo }
// categorias: gabinete, ram, cooler, gpu, almacenamiento (nvme -> ssd.glb, sata -> ssd_sata.glb), placa, cpu, psu
```
La ultima entrada de cada lista tiene `patron: ".*"` (default). `variantes_manuales.gabinete.gamer_vidrio_v2` se elige desde la UI.

## 3. Three.js (WebView)
```js
const manifest = await (await fetch('3d/parts_manifest.json')).json();      // via WebViewAssetLoader
const gltf = await loader.loadAsync('3d/' + manifest.case.variants.gamer_vidrio);
scene.add(gltf.scene);
const anchor = n => gltf.scene.getObjectByName(n).position;                  // slot_mobo, slot_cpu, slot_gpu...
async function colocar(pieza, ancla, archivo) {                              // el origen de cada pieza = su ancla
  const g = (await loader.loadAsync('3d/' + archivo)).scene;
  g.position.copy(anchor(ancla)); scene.add(g);
}
const mixer = new THREE.AnimationMixer(gltf.scene);
mixer.clipAction(THREE.AnimationClip.findByName(gltf.animations, 'ciclo_4s')).play();   // en el loop: mixer.update(dt)
const p = manifest.camara_presets.gpu; camera.fov = p.fov; camera.position.set(...p.pos); controls.target.set(...p.target);
```
- Ejes: metros, +Y arriba, frente/vidrio a +Z. RAM: un modelo clonado por modulo en `slot_ram_1..4`.
- Gabinete: `glass_panel` y `shroud_window` se pueden ocultar con `.visible = false`; los LED son materiales (`fan_led_*`, `led_violeta`, `led_azul`).
- Regex en JS: `new RegExp(patron)` funciona igual (lookbehind requiere WebView/Chrome 62+).

## 4. Regenerar y validar
```
python tools/auditar_y_unificar.py            # rescata modelos, fusiona cerebro, rehace esta carpeta
python tools/test_rules.py   app/src/main/assets/data/pc_compatibility_rules.json
python tools/test_rules_v2.py app/src/main/assets/data/pc_compatibility_rules.json
python tools/validar_regex.py app/src/main/assets/data/pc_compatibility_rules.json   # Python + Node + Java
```
