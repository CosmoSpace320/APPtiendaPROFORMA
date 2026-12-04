# Cambios del visor y modelos 3D

## Problema y causa raíz

- El gabinete del catálogo se montaba siempre como `negro`, y la variante no contemplaba el fallback comercial ni los nombres actuales de gabinetes y refrigeraciones líquidas.
- El spinner principal desactivaba su bloqueo inmediatamente después de enlazar el adaptador; una notificación tardía podía volver a seleccionar un producto. El visor también confirmaba dos veces cada montaje y esperaba varios frames forzados antes de comunicarlo.
- Las cargas de materiales modificaban materiales GLTF compartidos. Los gestos táctiles no limpiaban todo su estado en cancelaciones o pérdida de foco.
- Faltaban modelos procesador/GPU/SATA con el detalle solicitado y un modelo de cables internos; el validador no informaba holguras de radiador ni comprobaba el cableado.

## Archivos, símbolos y cambios

- [`BuildPcActivity.kt`](../app/src/main/java/com/example/tacnalaptop_servicios_web/BuildPcActivity.kt): `renderStage`, `updateSelection`, `updateSecondSelection`, `variantFor`. Se usa una generación para proteger el spinner, se enfoca el componente elegido y se resuelven gabinetes de catálogo a vidrio/gamer (fallback `gamer_vidrio_v2`). Se amplía la detección de AIO y GPU compacta/triple.
- [`PcStageView.kt`](../app/src/main/java/com/example/tacnalaptop_servicios_web/ui/showcase/PcStageView.kt): el evento `partMounted` ya no vuelve a confirmar un montaje que confirma el propio visor.
- [`stage.js`](../app/src/main/assets/3d/stage/stage.js): `loadAsset` reutiliza la escena cacheada y cada instancia se clona una sola vez; `configureSolidPart` solo clona materiales que requieren cambios; `mountPart` confirma y solicita un render no bloqueante. Se pasa la revisión de carga a RAM, se sincroniza cableado según los componentes y el gabinete, y se limpia el estado táctil en `pointercancel`, `lostpointercapture` y `window.blur`.
- [`pc_compatibility_rules.json`](../app/src/main/assets/data/pc_compatibility_rules.json): reglas de gabinete con fallback `gamer_vidrio_v2` y patrones de refrigeración líquida ampliados.
- [`parts_manifest.json`](../app/src/main/assets/3d/parts_manifest.json) y [`anchors.json`](../app/src/main/assets/3d/parts/anchors.json): registro de `cables_pc.glb`, ancla virtual de origen para sus coordenadas locales, y posiciones SATA verticales apiladas con separación de 85 mm.
- [`build_armador_procedural.py`](../modelos3D/tacnalaptop-kit-animaciones-studio/tools/build_armador_procedural.py), usando [`tacna_glbkit.py`](../modelos3D/tacnalaptop-kit-animaciones-studio/tools/tacna_glbkit.py): genera CPU con sustrato verde, contactos dorados y texto geométrico AMD RYZEN; GPU triple y compacta con ventiladores frontales, backplate, heatpipes y conector PCIe sin pines blancos; soporte SATA; y cableado ATX, EPS, SATA y PCIe con rutas para ambos gabinetes de vidrio.
- [`visor-3d.instructions.md`](../.github/instructions/visor-3d.instructions.md): documenta regeneración procedural y validación de GLB.
- [`validate_parts_manifest.js`](../validate_parts_manifest.js): valida el cableado contra los gabinetes y muestra caja y holgura de radiadores líquidos.

## Cajas y holguras verificadas

`node validate_parts_manifest.js` verifica todas las variantes y cuatro gabinetes, con 0 errores y 0 warnings.

- GPU triple: aproximadamente `255 × 75 × 84 mm`; GPU compacta: `180 × 75 × 84 mm`.
- Para los AIO actuales de 240 mm, `gamer_vidrio` conserva 6 mm al techo y 6 mm a −Z; `gamer_vidrio_v2` conserva 6 mm al techo y 8 mm a −Z. En los modelos de 360 mm, `gamer_vidrio` conserva 7 mm al techo y 6 mm a −Z; `gamer_vidrio_v2`, 21 mm y 8 mm respectivamente. Los perfiles reducen la escala del radiador sin desplazar la bomba del socket.
- El conjunto de cableado queda dentro de `gamer_vidrio` con al menos 9 mm en su lado más cercano (X positivo y −Z); supera el margen requerido de 5 mm. Los otros gabinetes tienen holguras mayores.
- Las dos anclas SATA mantienen 85 mm de separación vertical y el mismo plano Z por perfil de gabinete.

## Cómo probarlo

```powershell
node --check app\src\main\assets\3d\stage\stage.js
node validate_parts_manifest.js
.\gradlew.bat assembleDebug
```

`node validate_parts_manifest.js` también ejecuta las cinco pruebas automatizadas de reglas:

| Producto | Variante |
|---|---|
| Cooler Master MasterLiquid 240L | `liquida` |
| DeepCool LS520 | `liquida` |
| ASUS Dual RTX 4070 | `2fan` |
| RX 7600 Gaming OC | `3fan` |
| Antryx FX 650 | `gamer_vidrio` |

En la app, probar cambios rápidos de GPU/cooler, selección y reselección, al menos dos unidades SATA/NVMe, gestos táctiles interrumpidos y la vista de ambos gabinetes de vidrio.

## Riesgos

- Los cables son rutas procedurales representativas, no modelos eléctricos de fabricante; se alternan entre trazados de gabinete y se ocultan por componente instalado.
- Las dimensiones de modelos son aproximaciones para el armador. La validación prueba cajas y holguras, pero se recomienda inspección visual en WebView/dispositivo para confirmar conectores y oclusión desde distintos ángulos.

## Integración AIO y HUD inmersivo

### Problema y causa raíz

- Los GLB AIO recibidos reemplazaron los modelos locales, pero el radiador de 360 mm excede el ancho útil del gabinete `gamer_vidrio` si se usa a escala completa. Los perfiles del manifiesto necesitaban reducir la escala sin desplazar el coldplate.
- El selector de pasos y las tarjetas duplicadas ocupaban espacio sobre el visor; no había una forma rápida de despejar la vista sin desmontar el estado de selección. El gesto debía distinguir un tap de una órbita y respetar el ajuste de movimiento reducido.
- El reloj de `THREE.Clock` producía el aviso de deprecación de Three.js.

### Archivos, símbolos y cambios

- [`parts_manifest.json`](../app/src/main/assets/3d/parts_manifest.json): las variantes `liquida`, `liquid` y `aio` usan el modelo de 240 mm; `liquida_360` y `aio_360` usan el de 360 mm. Los perfiles estrechos y anchos mantienen la bomba centrada, reducen la escala para el gabinete estrecho y conservan offset cero.
- [`cooler_liquida.glb`](../app/src/main/assets/3d/parts/cooler_liquida.glb) y [`cooler_liquida_360.glb`](../app/src/main/assets/3d/parts/cooler_liquida_360.glb): modelos locales actualizados desde el paquete AIO.
- [`stage.js`](../app/src/main/assets/3d/stage/stage.js), `renderFrame`, `pause` y `resume`: delta de tiempo calculado con `performance.now()` y reiniciado al reanudar.
- [`PcStageView.kt`](../app/src/main/java/com/example/tacnalaptop_servicios_web/ui/showcase/PcStageView.kt), `dispatchTouchEvent` y `trackStageTap`: detecta taps de menos de 220 ms y 10 dp, sin contar arrastre ni multitouch; el seguimiento se limpia en cancelación, pausa y liberación.
- [`BuildPcActivity.kt`](../app/src/main/java/com/example/tacnalaptop_servicios_web/BuildPcActivity.kt), `toggleControlsPanel`, `setupDiagnosticPanel` y `buildSpinnerAdapter`: tarjeta inferior única y plegable, selectores independientes para unidades RAM/SSD, selector compacto de gabinete, y registro 3D plegable arriba en builds debug. La transición usa alpha/translation con ease-out; con movimiento reducido cambia directamente la visibilidad. También se retiró la inicialización de `btnBuildChecker`, que ya no existe en el layout.
- [`activity_build_pc.xml`](../app/src/main/res/layout/activity_build_pc.xml): PcStageView ocupa la pantalla y el HUD conserva la barra superior oscura, tarjeta inferior única y botones de finalización/edición.

### Cajas y holguras AIO verificadas

Las cajas calculadas por `node validate_parts_manifest.js` quedan dentro de los cuatro gabinetes. Las medidas originales son `245 × 169 × 120 mm` para el modelo de 240 mm y `325 × 169 × 120 mm` para el de 360 mm; los perfiles aplican escala por gabinete.

| Variante y gabinete | Caja montada (min → max, m) | Techo | Pared −Z |
|---|---|---:|---:|
| 240 mm, `default`/`negro` | `(-0.158, 0.287, -0.127) → (0.088, 0.450, -0.007)` | 5 mm | 8 mm |
| 240 mm, `gamer_vidrio` | `(-0.143, 0.291, -0.114) → (0.090, 0.436, -0.032)` | 6 mm | 6 mm |
| 240 mm, `gamer_vidrio_v2` | `(-0.158, 0.287, -0.127) → (0.088, 0.450, -0.007)` | 6 mm | 8 mm |
| 360 mm, `default`/`negro` | `(-0.191, 0.291, -0.127) → (0.118, 0.435, -0.007)` | 20 mm | 8 mm |
| 360 mm, `gamer_vidrio` | `(-0.143, 0.291, -0.114) → (0.068, 0.435, -0.032)` | 7 mm | 6 mm |
| 360 mm, `gamer_vidrio_v2` | `(-0.191, 0.291, -0.127) → (0.118, 0.435, -0.007)` | 21 mm | 8 mm |

### Verificación y prueba manual pendiente

- `node --check app/src/main/assets/3d/stage/stage.js`: correcto.
- `node validate_parts_manifest.js`: 34 referencias verificadas, 0 errores y 0 warnings.
- `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug`: `BUILD SUCCESSFUL`.
- Falta comprobar en un dispositivo real la separación visual entre el radiador, el techo y la bomba, así como interrumpir/revertir el gesto de ocultación con movimiento reducido activo.
