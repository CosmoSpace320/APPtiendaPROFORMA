# Integración del escenario cinematográfico y HUD del armador

## Problema y causa raíz

- Los modelos de `modelos3D/pc-proforma/` no estaban sincronizados con los recursos Android y el manifest anterior no incluía todos los perfiles y variantes generados.
- El visor no tenía modo de enfoque por componente ni estado de armado completo; además, las llamadas seriales de carga podían retrasar una selección reciente detrás de una carga anterior.
- El armador limitaba el lienzo 3D a una altura fija y no ofrecía selectores independientes visibles para la primera y segunda unidad de RAM/SSD.

## Archivos y símbolos modificados

- [`parts_manifest.json`](../app/src/main/assets/3d/parts_manifest.json): actualizado con los recursos y transformaciones generados, incluyendo `cooler_stock`, AIO 360, GPU y perfiles de los cuatro gabinetes.
- `app/src/main/assets/3d/parts/*.glb`: reemplazados los diez modelos que diferían del paquete generado (`cooler_liquida`, `cooler_liquida_360`, `cooler_stock`, `cooler_torre`, `monitor`, `mouse`, `placa`, `ram`, `ram_rgb` y `teclado`). `anchors.json` ya coincidía con el paquete y no necesitó cambios.
- [`stage.js`](../app/src/main/assets/3d/stage/stage.js):
  - conserva la caché GLTF y usa `slotRevisions` para descartar cargas obsoletas;
  - permite cargar/reemplazar piezas sin serializar las solicitudes de ranura;
  - integra `focusComponent()`, `setBuildCompleteMode()`, foco cinematográfico, iluminación de estudio y una superficie oscura de acabado metálico;
  - pausa el render, los clips y el avance temporal de las animaciones junto con el ciclo de vida del WebView; respeta movimiento reducido.
- [`PcStageView.kt`](../app/src/main/java/com/example/tacnalaptop_servicios_web/ui/showcase/PcStageView.kt): expone el foco y el modo de armado completo, sincroniza el modo al cargar el estado y pausa el WebView al liberarlo.
- [`BuildPcActivity.kt`](../app/src/main/java/com/example/tacnalaptop_servicios_web/BuildPcActivity.kt) y [`activity_build_pc.xml`](../app/src/main/res/layout/activity_build_pc.xml): escenario 3D a pantalla completa con selector rápido de gabinete, total, pasos horizontales, callout y selectores separados para las dos unidades de RAM/SSD. Al finalizar, quedan las acciones para editar o generar la proforma.
- No se modificaron contratos de API ni el flujo de confirmación de pedidos. `PcCompatibilityBrain` ya distinguía CPUs con disipador incluido; la prueba existente de Ryzen 5 5600G conserva esa cobertura.

## Cómo probar

1. `node --check app/src/main/assets/3d/stage/stage.js`
2. `node validate_parts_manifest.js`
3. `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug`
4. En un dispositivo, cambiar rápidamente GPU/CPU, cambiar gabinete durante una carga, seleccionar por separado ambas unidades de RAM/SSD, finalizar/editar, arrastrar la vista 360° y repetir con animaciones del sistema desactivadas.
5. Pausar y reanudar la Activity durante una transición; comprobar que el WebView no continúa renderizando en segundo plano.

## Riesgos

- El acabado metálico del piso aporta reflejos especulares sutiles; no usa una reflexión de escena en render target para evitar un segundo render continuo en dispositivos modestos.
- La geometría y los límites se comprueban automáticamente, pero la lectura visual del HUD y la rotación táctil deben confirmarse en un dispositivo Android real.
- Los selectores de compatibilidad siguen dependiendo del catálogo activo que entrega el flujo existente.
