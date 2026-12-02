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
- En `gamer_vidrio`, el radiador líquido queda a 13 mm del techo y a 30 mm de la pared trasera −Z. En `gamer_vidrio_v2`, queda a 27 mm del techo y a 43 mm de −Z.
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
