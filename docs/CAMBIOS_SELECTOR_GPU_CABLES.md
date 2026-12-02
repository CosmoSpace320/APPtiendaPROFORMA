# Selector del armador, GPU y cableado estático

## Problema

- Los selectores de producto eran `Spinner` dentro del área desplazable y la navegación podía salir de la pantalla cuando RAM/almacenamiento mostraban dos unidades.
- En el paso final, «Siguiente» no abría el resumen.
- Los offsets de GPU no coincidían con la revisión de la ranura PCIe enviada para este cambio.
- La malla del cableado estático podía cruzar u ocultar la GPU y el cooler.

## Causa raíz

- Los componentes se elegían en controles nativos `Spinner` re-enlazados por paso; la navegación también estaba dentro del `ScrollView`.
- La acción del botón siguiente siempre avanzaba pasos, sin una ruta específica desde gabinete al resumen.
- Las transformaciones GPU del manifest usaban offsets anteriores.
- `syncCables()` instalaba `cables_pc.glb` cuando detectaba placa y PSU, sin poder retirar esos trazos superpuestos a las piezas.

## Archivos y símbolos

- [`activity_build_pc.xml`](../app/src/main/res/layout/activity_build_pc.xml): botones `btnSelectBuildProduct`, `btnSelectBuildSecondProduct` y fila fija `btnBuildPcPrevious`/`btnBuildPcNext`.
- [`BuildPcActivity.kt`](../app/src/main/java/com/example/tacnalaptop_servicios_web/BuildPcActivity.kt): `openProductPicker()`, `applyPrimarySelection()`, `applySecondSelection()` y `renderStage()`.
- [`parts_manifest.json`](../app/src/main/assets/3d/parts_manifest.json): transformaciones `slots.gpu.variants` y `caseProfiles`.
- [`stage.js`](../app/src/main/assets/3d/stage/stage.js): `syncCables()`.

## Cambios realizados

1. Los selectores se reemplazaron por botones que abren un `BottomSheetDialog`; al elegir un componente se aplica la selección inmediatamente. Se conservó la opción de omitir y se conserva visible una selección incompatible para que no desaparezca del resumen. La selección de la segunda unidad se muestra solo para RAM/almacenamiento con una primera unidad seleccionada.
2. Los botones anterior/siguiente quedaron fuera del `ScrollView`, con áreas de al menos 48dp. En gabinete, el botón de avance dice «Ver resumen ✓» y abre `showOrderSummary()`.
3. El bloque GPU del manifest se reemplazó con los offsets suministrados. `cables_pc.glb` y su referencia en el manifest se conservan; `syncCables()` ahora solo retira una malla existente o una carga pendiente, y ya no inicia su montaje.

## Cómo probar

1. Ejecutar `node validate_parts_manifest.js`.
2. Ejecutar `node --check app/src/main/assets/3d/stage/stage.js`.
3. Ejecutar `.\gradlew.bat :app:compileDebugKotlin`.
4. En dispositivo, elegir componente y segunda unidad en RAM/almacenamiento; confirmar que ambos botones de navegación permanecen visibles y que no se duplica accidentalmente la selección.
5. Avanzar al paso 08 y verificar que «Ver resumen ✓» abre el resumen.
6. Montar GPU y cooler; confirmar que no aparece encima el trazado estático de `cables_pc.glb`. Cambiar entre `negro`, `gamer_vidrio` y `gamer_vidrio_v2`, inspeccionando posición de GPU, bracket PCIe y separación del panel.

## Verificación y riesgos

- La validación inicial del manifest pasó con 27 referencias. Tras el nuevo bloque GPU, `node validate_parts_manifest.js` volvió a pasar con 27 referencias, cero errores y cero warnings.
- `node --check app/src/main/assets/3d/stage/stage.js` pasó.
- `.\gradlew.bat :app:compileDebugKotlin` terminó con `BUILD SUCCESSFUL`.
- `git diff --check` pasó y no quedan referencias a los Spinner antiguos en `BuildPcActivity.kt`.
- La validación automatizada comprueba que las cajas de componentes están dentro de los gabinetes, pero la revisión de bracket, PCB y panel lateral debe confirmarse visualmente en dispositivo.
