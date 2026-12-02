# Sincronizacion del armador 3D

## Problema

Las pruebas del armador reportaban una GPU en orientacion incorrecta, SSD SATA y coolers que no siempre encontraban una variante 3D, componentes que aparecian despues de otra interaccion, falta de indicacion mientras se cargaban modelos y avances de etapa por multiples toques.

## Causa raiz

- `PcStageView` enviaba comandos al WebView, pero no reconstruia una instantanea completa del estado cuando el escenario JavaScript quedaba listo.
- El manifest no incluia todos los alias de refrigeracion y el montaje de almacenamiento SATA usaba el slot `ssd_sata` en vez del slot visible `ssd`.
- `variantFor` dependia de patrones que no identificaban algunos modelos concretos como Crucial BX500, Kingston A400 y DeepCool LS720.
- El cambio de gabinete ya volvia a colocar piezas instaladas, pero no restablecia el ultimo preset de camara solicitado.
- No habia una notificacion desde el visor al estado de carga agregado; la navegacion tampoco tenia un intervalo anti-rebote.

## Archivos y simbolos

- `app/src/main/assets/3d/parts_manifest.json`: `slots.gpu`, `slots.ssd` y `slots.cooler`.
- `app/src/main/assets/3d/stage/stage.js`: `pendingPartSlots`, `setCase`, `setStorageVariants`, `syncState` y `focus`.
- `app/src/main/java/com/example/tacnalaptop_servicios_web/ui/showcase/PcStageView.kt`: `pendingJsCalls`, `markStageReady`, `syncState` y `StageBridge`.
- `app/src/main/java/com/example/tacnalaptop_servicios_web/BuildPcActivity.kt`: `variantFor`, selectores de unidad secundaria, navegacion y estado de carga.
- `app/src/main/res/layout/activity_build_pc.xml`: `layout3dLoadingBadge` y `btnSelectBuildSecondProduct`.

## Cambios realizados

- Se aplico la rotacion X `1.57079632679` y Z `-1.57079632679` solicitada a las variantes GPU `default`, `3fan` y `2fan`, conservando los perfiles y offsets por gabinete especificados.
- Se agregaron en `slots.ssd` las variantes `sata` y `ssd_sata`, ambas usando `parts/ssd_sata.glb` y las anclas `slot_ssd` / `slot_ssd_2`. El perfil de `gamer_vidrio` ajusta X y Z para respetar el margen que comprueba el validador.
- Se agregaron alias de cooler `default`, `stock`, `torre`, `tower`, `liquida`, `liquid` y `aio`; `variantFor` canoniza productos liquidos, de torre y stock, e identifica BX500/A400 y LS520/LS720.
- `setStorageVariants` monta las variantes SATA a traves de `slots.ssd`, conservando los nombres de nodos que usan los selectores y la retirada de piezas.
- Las mutaciones de `pendingPartSlots` notifican solo los cambios entre carga inactiva y activa; la carga inicial y los cambios de gabinete tambien cuentan mientras se carga su GLB. `PcStageView` mantiene una cola ordenada hasta `AndroidBridge.onStageReady()`, la vacia y envia una instantanea completa mediante `syncState`.
- `setCase` vuelve a aplicar los perfiles de las piezas montadas y restaura el ultimo foco solicitado.
- Se agrego la insignia flotante de carga con ProgressBar, que hace fade solo con animaciones habilitadas; el estado reducido evita el indicador animado.
- Los selectores y botones de navegacion usan un anti-rebote de 320 ms. El selector de segunda unidad mantiene 50dp y alterna entre agregar y quitar.

## Como verificar

1. Ejecutar `node validate_parts_manifest.js`; resultado esperado: 0 errores y 0 warnings.
2. Ejecutar `node --check app/src/main/assets/3d/stage/stage.js`.
3. Ejecutar `.\gradlew.bat compileDebugKotlin testDebugUnitTest`.
4. En el visor `?mode=assembler&debug=1`, elegir los gabinetes `default`, `negro`, `gamer_vidrio` y `gamer_vidrio_v2`; alternar GPU, SSD SATA y coolers. Comprobar que la seleccion se conserva al cambiar gabinete y que no aparecen cables estaticos.
5. En un dispositivo, abrir el armador desde cero y confirmar que las piezas elegidas se reconstruyen al terminar la carga, que la insignia aparece durante la carga y desaparece al concluir, y que los botones no avanzan mas de una etapa con toques rapidos.
6. Probar la segunda unidad de RAM/almacenamiento con pulsaciones rapidas y con animaciones del sistema desactivadas.

## Verificacion realizada

- `node validate_parts_manifest.js`: 32 referencias verificadas, 0 errores y 0 warnings.
- `node --check app/src/main/assets/3d/stage/stage.js`: correcto.
- `.\gradlew.bat compileDebugKotlin testDebugUnitTest`: `BUILD SUCCESSFUL`.
- Prueba local del visor: se ejecutaron `syncState` y montajes de GPU, cooler y SATA en las cuatro variantes de gabinete; el puente informo `loading=true` y luego `loading=false` durante las cargas de piezas.

## Riesgos y pendientes

- La comprobacion local no reemplaza la inspeccion de orientacion en un telefono ni la confirmacion de las caras reales del backplate y los ventiladores. Validar visualmente en dispositivo con GPU instalada y camara enfocada en el slot.
- El servidor local de prueba y las capturas del navegador no reproducen la carga real del WebView Android ni el rendimiento de un dispositivo de gama baja.
- El montaje SATA comparte las anclas de almacenamiento `slot_ssd` y `slot_ssd_2`; si cambia la geometria de placa o gabinete, volver a ejecutar el validador y revisar visualmente la separacion entre dos unidades.
