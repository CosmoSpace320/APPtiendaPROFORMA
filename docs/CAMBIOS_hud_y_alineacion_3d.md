# Cambios en HUD y alineación 3D

## Problema y causa raíz

- El selector visual del producto no abría los `Spinner` transparentes que conservan las listas; por eso la tarjeta del HUD parecía seleccionable pero no iniciaba la selección.
- El nombre de algunas fuentes Antryx FX podía caer en una categoría de gabinete antes de comprobar el modelo.
- El almacenamiento SATA se montaba con el slot NVMe. En combinaciones mixtas, los contadores compartidos podían asignar anclas incorrectas.
- El foco de cámara usaba posiciones fijas de ancla y no el tamaño real de la pieza montada.
- Los perfiles SATA y RAM no reflejaban el espacio interior de `gamer_vidrio`.

## Cambios realizados

- `BuildPcActivity.kt`: enlaza la tarjeta del HUD con el selector de producto o de unidad correspondiente, muestra progreso y pieza seleccionada, mantiene oculto el selector superior duplicado y descarta callbacks de selección durante el enlace del spinner. La refrigeración automática conserva el cooler stock para CPU retail y deja vacío el socket para CPU OEM.
- `PcCompatibilityBrain.kt`: prioriza productos Antryx FX 650/650W y categorías de fuente como PSU.
- `stage.js`: mantiene contadores de ancla separados para SATA y NVMe; SATA usa `ssd_sata` para resolver sus perfiles. El foco usa bounds mundiales de la pieza montada y ajusta encuadre, objetivo y spotlight; también vuelve a enfocar cuando termina una carga asíncrona.
- `anchors.json` y `parts_manifest.json`: ubican NVMe 2 por debajo del PCIe, desplazan RAM en Dual Channel, y montan los SATA verticalmente sobre la bandeja derecha. En el gabinete estrecho, SATA se escala a 0.49 para respetar el margen de 5 mm.
- `activity_build_pc.xml` y `colors.xml`: proporcionan el selector táctil del HUD y tokens oscuros de alto contraste para el desplegable.

## Límites calculados de los componentes

Coordenadas en metros, tras aplicar escala, rotación, offset y ancla. El validador confirma que los perfiles revisados conservan al menos 5 mm de margen.

| Componente / gabinete | X | Y | Z |
|---|---:|---:|---:|
| GPU 3fan, default/negro/v2 | -0.191…0.071 | 0.178…0.232 | -0.097…0.013 |
| GPU 3fan, gamer_vidrio | -0.140…0.060 | 0.158…0.212 | -0.097…0.013 |
| GPU 2fan, default/negro/v2 | -0.156…0.036 | 0.181…0.229 | -0.097…0.007 |
| GPU 2fan, gamer_vidrio | -0.136…0.056 | 0.161…0.209 | -0.097…0.007 |
| RAM default, default/negro/v2, sticks 1 y 3 | 0.006…0.014 / 0.036…0.044 | 0.265…0.376 | -0.093…-0.064 |
| RAM default, gamer_vidrio, sticks 1 y 3 | 0.026…0.034 / 0.046…0.054 | 0.245…0.356 | -0.091…-0.062 |
| NVMe 1 y 2, default/negro/v2 | -0.105…-0.035 / -0.090…-0.020 | 0.229…0.251 / 0.164…0.186 | -0.101…-0.096 / -0.102…-0.097 |
| NVMe 1 y 2, gamer_vidrio | -0.085…-0.015 / -0.070…0.000 | 0.209…0.231 / 0.164…0.186 | -0.098…-0.093 |
| SATA superior/inferior, default/negro/v2 | 0.081…0.159 | 0.263…0.317 / 0.178…0.232 | -0.115…-0.108 |
| SATA superior/inferior, gamer_vidrio | 0.090…0.144 | 0.272…0.308 / 0.187…0.223 | -0.106…-0.102 |
| AIO 240, default/negro | -0.158…0.088 | 0.287…0.450 | -0.128…-0.020 |
| AIO 240, gamer_vidrio | -0.133…0.100 | 0.271…0.416 | -0.114…-0.042 |
| AIO 360, default/negro/v2 | -0.191…0.118 | 0.291…0.435 | -0.126…-0.024 |
| AIO 360, gamer_vidrio | -0.133…0.078 | 0.271…0.415 | -0.114…-0.042 |

## Cómo probar

1. Abrir el armador, comprobar el texto/progreso del HUD y tocar la tarjeta para abrir el producto.
2. En RAM y almacenamiento, elegir una unidad y abrir la fila inferior para seleccionar la segunda; comprobar que no se sobrescriban.
3. Probar una mezcla SATA + NVMe y cambiar de gabinete; comprobar que cada unidad conserva su pared/ancla.
4. Enfocar CPU, RAM, GPU, cooler y almacenamiento; verificar que la cámara encuadre el componente activo y que el spotlight no recorte la pieza.
5. Ejecutar:
   - `node --check app/src/main/assets/3d/stage/stage.js`
   - `node validate_parts_manifest.js`
   - `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug`

## Riesgos y límites

- La inspección visual final de los offsets requiere abrir el visor en un dispositivo o navegador WebView; las pruebas automatizadas comprueban sintaxis y límites, no perspectiva/colisiones entre mallas distintas.
- No se modificaron los modelos GLB ni los contratos del flujo de compra.

## Ajustes adicionales de Ejecucion231

### RAM y almacenamiento

- Los offsets de RAM `ram.glb` y `ram_rgb.glb` bajaron a `Y = -0.015 m` en `default`, `negro` y `gamer_vidrio_v2`, acercando los contactos dorados a los zócalos DIMM.
- `gamer_vidrio` conserva el desplazamiento lateral y vertical definido para los DIMM reales de `placa.glb`.
- `slot_ssd_2` de `gamer_vidrio` quedó en `[-0.050, 0.220, -0.095]`. Los dos índices SATA/NVMe continúan separados en `setStorageVariants()` y no dependen del orden de selección.
- Para `ssd.glb`, el visor inspecciona nodos con nombres de cubierta/disipador y los oculta cuando existen mallas separadas. En el GLB actual el nodo geométrico se llama `ssd` y no contiene submallas independientes de una cápsula.

### Cámara y HUD táctil

- El foco de refrigeración líquida usa una posición elevada y un margen de 1.55 para mostrar bomba, radiador y ventiladores.
- El 2.º NVMe usa una cámara más baja y lateral para evitar que la GPU lo tape.
- Cuando el HUD inferior está oculto, `PcStageView` informa a `stage.js` el estado y el raycast ignora el primer toque usado para restaurar controles.

### Modo Visualización Completa

- `Finalizar armado` entra en `setFullShowcaseMode(true)` sin abrir el resumen de pedido.
- La iluminación completa restaura el brillo y desactiva la atenuación de piezas.
- `CalloutPinView` recibe proyecciones normalizadas desde `stage.js`, dibuja puntos blancos, líneas guía y tarjetas compactas con foto/fallback.
- Los controles exclusivos permiten ocultar etiquetas, volver a edición y abrir el resumen/pedido.

### Archivos modificados

- [anchors.json](../app/src/main/assets/3d/parts/anchors.json)
- [parts_manifest.json](../app/src/main/assets/3d/parts_manifest.json)
- [stage.js](../app/src/main/assets/3d/stage/stage.js)
- [BuildPcActivity.kt](../app/src/main/java/com/example/tacnalaptop_servicios_web/BuildPcActivity.kt)
- [PcStageView.kt](../app/src/main/java/com/example/tacnalaptop_servicios_web/ui/showcase/PcStageView.kt)
- [CalloutPinView.kt](../app/src/main/java/com/example/tacnalaptop_servicios_web/ui/showcase/CalloutPinView.kt)
- [activity_build_pc.xml](../app/src/main/res/layout/activity_build_pc.xml)
