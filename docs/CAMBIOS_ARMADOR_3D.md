# Correcciones del armador 3D

## Problema y causa raíz

- El selector principal podía mostrar “Omitir esta categoría” aunque el producto seguía en `selectedProducts` y sumaba al total. `renderStage()` reconstruía el adaptador solo con productos compatibles, por lo que la selección anterior podía quedar fuera de las opciones.
- El segundo selector de RAM/almacenamiento se re-enlazaba al cambiar la vista y al pasar de `GONE` a `VISIBLE`. El primer elemento es un marcador sin producto; un evento de selección durante el binding podía tratarse como una selección real.
- `retryStage()` volvía a iniciar el visor pero no restauraba las selecciones de gabinete, componentes simples, RAM ni almacenamiento.
- `setCase()` podía cambiar el root mientras seguían pendientes cargas de componentes iniciadas para el gabinete anterior. Esas cargas usaban una secuencia por ranura, pero no se invalidaban al cambiar de gabinete.
- `gpu` se declaraba obligatorio para fantasmas en `stage.js`, aunque el armador lo considera opcional. Al omitir o retirar la GPU, podía quedar un fantasma naranja.
- Faltaban presets de cámara propios para `cooler` y `case`; `focus()` usaba el fallback `general`.

## Archivos y símbolos modificados

- [`BuildPcActivity.kt`](../app/src/main/java/com/example/tacnalaptop_servicios_web/BuildPcActivity.kt)
  - `renderStage()`: conserva en las opciones la pieza seleccionada aunque ya no sea compatible; la etiqueta explica la incompatibilidad.
  - `retryStage()`: reenvía al visor las selecciones vigentes antes de actualizar los fantasmas.
  - `bindSecondSpinner()`, `hideSecondSpinner()`, `updateSecondSelection()` y `renderSelectedProduct()`: sincronizan con `multiSelections[slot]?.getOrNull(1)`, ignoran la opción sin producto y protegen los cambios de visibilidad/rebinding.
  - `variantFor("case", product)`: el fallback de gabinetes estándar ahora es `negro`.
- [`stage.js`](../app/src/main/assets/3d/stage/stage.js)
  - `requiredGhostSlots`: excluye `gpu`, que es opcional.
  - `setCase()`: incrementa las secuencias de carga antes de crear el nuevo root, vuelve a montar las piezas instaladas en las nuevas anclas y reanuda las cargas que estaban pendientes.
  - `setRamVariants()` y `setStorageVariants()`: invalida cargas anteriores al reemplazar o retirar unidades; limpia los nodos extra y el estado pendiente cuando termina la carga.
  - `confirmPartMounted()` mantiene activa la operación multiunidad hasta que concluyan todas sus cargas.
- [`parts_manifest.json`](../app/src/main/assets/3d/parts_manifest.json)
  - Añade presets de cámara explícitos para `cooler` y `case`.
  - Se revisaron las transformaciones y perfiles GPU existentes. No requirieron ajuste: las cajas quedan dentro de los gabinetes y fuera de la franja de ventiladores frontales de `gamer_vidrio`.

## Cajas verificadas de GPU

Coordenadas aproximadas en metros, como `min → max`, con transformaciones y anclas del manifest. El validador comprueba un margen de 5 mm frente a la caja exterior medida de cada gabinete.

| Variante y gabinete | Caja GPU |
|---|---|
| 3fan — `default` | `(-0.105, 0.152, -0.106) → (0.155, 0.228, -0.019)` |
| 3fan — `negro` | `(-0.105, 0.153, -0.106) → (0.155, 0.228, -0.019)` |
| 3fan — `gamer_vidrio_v2` | `(-0.105, 0.153, -0.106) → (0.155, 0.228, -0.019)` |
| 3fan — `gamer_vidrio` | `(-0.127, 0.142, -0.102) → (0.067, 0.218, -0.015)` |
| 2fan — `default` | `(-0.033, 0.152, -0.106) → (0.153, 0.228, -0.019)` |
| 2fan — `negro` | `(-0.033, 0.153, -0.106) → (0.152, 0.228, -0.019)` |
| 2fan — `gamer_vidrio_v2` | `(-0.033, 0.153, -0.106) → (0.152, 0.228, -0.019)` |
| 2fan — `gamer_vidrio` | `(-0.123, 0.142, -0.102) → (0.063, 0.218, -0.015)` |

La caja de `gamer_vidrio` va de `x=-0.150…0.150`, `y=0…0.442`, `z=-0.120…0.120`. Para ambas GPU, el extremo trasero `z=-0.102` queda dentro del límite con margen; `x_max` es menor que `0.111`, por lo que no cruza la franja de ventiladores indicada (`x=0.111…0.136`). En `default`, `negro` y `gamer_vidrio_v2`, las transformaciones conservan la caja GPU dentro de los límites del gabinete.

## Cómo probar

1. Ejecutar `node validate_parts_manifest.js`: debe terminar con `Manifest válido`, cero errores y cero warnings. El comando comprueba las cajas de GPU, RAM, SSD y cooler frente a los gabinetes y el margen configurado.
2. Ejecutar `node --check app/src/main/assets/3d/stage/stage.js`.
3. Ejecutar `.\gradlew.bat :app:testDebugUnitTest`.
4. En un teléfono:
   - Seleccionar una placa y comprobar que el spinner mantiene esa pieza aunque cambien las opciones compatibles; verificar que el total no cambia por volver a “Omitir”.
   - En el paso RAM/almacenamiento, elegir y retirar la segunda unidad; confirmar que no aparece una selección espontánea y que no quedan modelos extra.
   - Seleccionar un gabinete, varias piezas y unidades dobles; reiniciar el visor con **Reintentar** y comprobar que reconstruye la misma configuración y el total.
   - Cambiar rápidamente el gabinete mientras una pieza está cargando; comprobar que no aparecen piezas del gabinete anterior, que las seleccionadas vuelven a montarse y que los slots obligatorios faltantes recuperan sus fantasmas.
   - Omitir GPU y confirmar que no aparece fantasma GPU. Probar `cooler` y `case` y verificar que el encuadre se centra en el componente/gabinete.
5. Para revisión visual 3D, comparar las GPU en `default`, `negro`, `gamer_vidrio` y `gamer_vidrio_v2`, en especial la pared trasera y los ventiladores frontales.

## Verificación realizada y límites

- `node validate_parts_manifest.js`: 27 referencias válidas, cero errores y cero warnings; incluye las cajas y anclas de los cuatro gabinetes.
- `node --check app/src/main/assets/3d/stage/stage.js`: correcto.
- `.\gradlew.bat :app:testDebugUnitTest`: `BUILD SUCCESSFUL`.
- No se modificaron modelos `.glb`, APIs públicas, reglas de compatibilidad ni archivos fuera del alcance indicado, salvo este informe solicitado.
- El cambio de secuencias y la restauración de estado necesitan confirmación en dispositivo físico; las pruebas automatizadas no reproducen la latencia real del WebView/GLB.

## Riesgos

- Una carga de gabinete que falle conserva el root anterior, pero se debe probar el reintento con los recursos locales reales del teléfono.
- Las coordenadas de la GPU `gamer_vidrio` dejan poco margen lateral frente al límite del gabinete; cualquier cambio de modelo, ancla, escala o rotación requiere volver a ejecutar el validador y revisar visualmente la franja de ventiladores.
