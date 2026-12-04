Necesito aplicar las siguientes correcciones 3D, de cámara, de interacción táctil y el nuevo Modo de Visualización Completa con etiquetas con foto en el armador de PC de TACNALAPTOP.

Lee primero `.github/copilot-instructions.md`, `.github/instructions/android-ui.instructions.md`, `.github/instructions/visor-3d.instructions.md` y `.github/skills/tacnalaptop-colocacion-3d/SKILL.md`.
Inspecciona también `app/src/main/java/com/example/tacnalaptop_servicios_web/ui/showcase/CalloutPinView.kt` y `PcStageView.kt` antes de editar.

Archivos permitidos para modificar:
- `app/src/main/assets/3d/parts/anchors.json`
- `app/src/main/assets/3d/parts_manifest.json`
- `app/src/main/assets/3d/stage/stage.js`
- `app/src/main/java/com/example/tacnalaptop_servicios_web/BuildPcActivity.kt`
- `app/src/main/java/com/example/tacnalaptop_servicios_web/ui/showcase/PcStageView.kt`
- `app/src/main/java/com/example/tacnalaptop_servicios_web/ui/showcase/CalloutPinView.kt`
- `app/src/main/res/layout/activity_build_pc.xml`
- `app/src/main/res/values/colors.xml`
- `docs/CAMBIOS_hud_y_alineacion_3d.md`

---

### 1. Alineación física de RAM, revisión de GPU/AIO y almacenamiento NVMe/SATA (`parts_manifest.json`, `anchors.json`, `stage.js`, `BuildPcActivity.kt`)

1. **RAM asentada dentro de los zócalos DIMM (`ram` y `ram_rgb`):**
   - Actualmente los módulos RAM flotan ligeramente por encima de los slots físicos de `placa.glb` (se ven los contactos dorados fuera del zócalo).
   - Baja el `offset` en `Y` (`offset[1]`, aprox. `-0.014` a `-0.018` m según perfil) en `default`, `negro`, `gamer_vidrio` y `gamer_vidrio_v2` para que los pines dorados queden insertados dentro de los slots DIMM de `placa.glb` sin atravesar el PCB.

2. **Modelos y encuadre de GPU (`gpu`, `gpu_compacta`) y Refrigeración Líquida (`cooler_liquida`, `cooler_liquida_360`):**
   - Verifica las dimensiones/orientación de `gpu.glb`, `gpu_compacta.glb`, `cooler_liquida.glb` y `cooler_liquida_360.glb` en `app/src/main/assets/3d/parts/` (comparando con `modelos3D/modelos-reciengenerados/` y `modelos3D/pc-proforma/app/src/main/assets/3d/parts/` si hace falta verificar jerarquía de mallas), asegurando que los ventiladores queden integrados al radiador/carcasa sin verse desprendidos ni salidos.
   - **Cámara de refrigeración líquida (`focus('cooler')` en `stage.js`):** Actualmente apunta demasiado abajo mirando hacia arriba, haciendo que los propios ventiladores tapen el radiador. Cuando el cooler montado sea `liquida` o `liquida_360`, eleva la posición de cámara (`fromPos` / `toPos` en `Y` por encima o al nivel del radiador, mirando en ángulo 3/4 ligeramente descendente hacia el punto medio entre el radiador superior y el bloque de CPU) y amplía el margen (`marginFactor ≈ 1.55`) para que se vean completos tanto el radiador como los ventiladores y la bomba.

3. **Almacenamiento NVMe sin cápsula refrigerante, sincronización SATA + NVMe y cámara del 2do NVMe:**
   - **Quitar cápsula refrigerante del M.2 NVMe (`ssd.glb`):** En `stage.js`, al cargar/instanciar `ssd.glb`, oculta las mallas correspondientes a la cubierta/cápsula disipadora superior (`mesh.visible = false` en los nodos/mallas del bloque disipador superior por encima del PCB M.2) para que quede expuesto el módulo M.2 NVMe (PCB, chips NAND y conector) y se distinga claramente sobre la placa.
   - **Corregir desfase al elegir primero SSD SATA y luego SSD NVMe:** Revisa `BuildPcActivity.kt` y `stage.js` (`setStorageVariants` / slots de almacenamiento) para que Unidad 1 y Unidad 2 mantengan su índice y ancla independientes sin importar el orden en que el usuario elija SATA o NVMe (ej. Unidad 1 = SATA en `slot_ssd_sata` y Unidad 2 = NVMe en `slot_ssd`, o 2 NVMe en `slot_ssd` y `slot_ssd_2`, o 2 SATA en `slot_ssd_sata` y `slot_ssd_sata_2`).
   - **Cámara despejada para el 2do NVMe (`slot_ssd_2`):** Cuando se enfoque un NVMe montado en `slot_ssd_2` (debajo de la GPU), posiciona la cámara más baja y ligeramente más alejada/angulada desde abajo-derecha (`Y` por debajo del plano inferior de la GPU mirando ligeramente hacia arriba al `slot_ssd_2`) para que la tarjeta gráfica no lo tape.

---

### 2. Corregir toque al restaurar el HUD oculto (`BuildPcActivity.kt`, `PcStageView.kt`, `stage.js`)

- Cuando el usuario oculta el HUD y luego toca la pantalla para volver a mostrarlo, actualmente ese toque también dispara el raycast 3D sobre el gabinete (`onPartSelected("gabinete")`) y lo manda al Paso 1 (`Gabinete`).
- Corrige este comportamiento: si el HUD está oculto, el toque sobre el visor debe **únicamente restaurar el HUD** y **suprimir/ignorar cualquier selección de pieza 3D** en ese evento, conservando exactamente la categoría/paso en el que el usuario estaba trabajando.

---

### 3. Nueva Fase: "Modo Visualización Completa" con líneas blancas y fotos al pulsar "Finalizar armado"

Al pulsar **`Finalizar armado`** (`btnBuildPcFinalize`), **NO** abras todavía el diálogo/tarjeta de precio y creación de pedido. En su lugar, cambia a una **fase especial de visualización completa del equipo armado**:

1. **Iluminación completa y encuadre general (`stage.js`):**
   - Crea un método `setFullShowcaseMode(enabled)` en `stage.js`:
     - Cuando `enabled === true`: desactiva el spotlight estrecho y la atenuación de piezas (`opacity` / brillo normal al 100% en todos los componentes), enciende iluminación completa de estudio (luz ambiental + direccional principal + luz de relleno + luz interior del gabinete) para que todo el PC armado se vea bien iluminado y detallado, y encuadra el gabinete completo con órbita libre 360° y zoom.
     - Cuando `enabled === false`: restaura la iluminación normal del modo armado paso a paso.

2. **Puntos blancos, líneas guía blancas y tarjetas con foto de cada producto (`stage.js` + `CalloutPinView.kt` + `BuildPcActivity.kt`):**
   - En `stage.js`, durante `fullShowcaseMode`, calcula en cada frame de render (`requestAnimationFrame`) la proyección 2D (`width/height` normalizados `0..1` y visibilidad frontal) del centro del bounding box (`Box3`) de **cada componente instalado** (Gabinete, Placa, Procesador, RAM, Tarjeta gráfica, Almacenamiento, Refrigeración, Fuente) y envíala a Android mediante un callback ligero en el bridge (`onShowcasePinsUpdated(json)`).
   - En `CalloutPinView.kt` (superpuesto sobre `PcStageView` en `activity_build_pc.xml`):
     - Por cada componente instalado, dibuja un **punto blanco** nítido (`6dp–8dp` con halo suave) sobre la posición proyectada del componente dentro del gabinete.
     - Traza una **línea blanca** (`1.5dp`, color blanco `#F8FAFC` con ligera transparencia `#D9FFFFFF`) que salga desde el punto blanco hacia los laterales izquierdo/derecho fuera de la silueta del gabinete (distribuyendo las tarjetas en ranuras verticales escalonadas a izquierda y derecha para que **nunca se superpongan entre sí ni tapen el gabinete**).
     - En el extremo exterior de cada línea blanca, muestra una **tarjeta compacta con borde blanco/translúcido** que contenga la **foto del producto seleccionado** (`ImageView` cargado desde `product.imageUrl` con fallback a su drawable `clay_*` local) y una etiqueta corta con el nombre del componente.
     - Al rotar o hacer zoom en el PC 3D, los puntos blancos y las líneas siguen en tiempo real a cada componente.

3. **HUD exclusivo de la fase de visualización completa (`activity_build_pc.xml` + `BuildPcActivity.kt`):**
   - Oculta los controles de selección de piezas (spinners, `<`, `>`, `Omitir`, `Finalizar armado`) para que ya no se editen componentes en esta vista.
   - Muestra una barra inferior limpia con **3 controles**:
     1. **`Ocultar etiquetas` / `Mostrar etiquetas`**: alterna la visibilidad de `CalloutPinView` (puntos blancos, líneas y tarjetas con fotos) para poder ver el gabinete limpio sin etiquetas.
     2. **`Atrás`**: sale del Modo Visualización Completa (`setFullShowcaseMode(false)`), oculta `CalloutPinView` y regresa al HUD de selección exactamente en el paso donde estaba el usuario para seguir editando piezas.
     3. **`Realizar pedido`**: abre el resumen con el precio total y registra todos los componentes seleccionados en el pedido (el flujo actual de `cardBuildSummary` / `btnCreateOrder`).

---

### Validación y documentación

1. Ejecuta `node --check app/src/main/assets/3d/stage/stage.js` y `node validate_parts_manifest.js` verificando **0 errores** en los 4 gabinetes (`default`, `negro`, `gamer_vidrio`, `gamer_vidrio_v2`).
2. Compila el proyecto con `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug` y verifica que no haya errores de compilación ni en tests unitarios.
3. Actualiza `docs/CAMBIOS_hud_y_alineacion_3d.md` documentando los ajustes de RAM, GPU/AIO, NVMe sin cápsula, bloqueo de raycast al restaurar HUD y el nuevo Modo Visualización Completa.