# Plan de correcciones: armador 3D y proforma TACNALAPTOP

**Estado:** análisis y propuesta únicamente. No se modificó código de la app ni se ejecutaron builds o pruebas.  
**Fecha:** 2026-12-02  
**Alcance:** selección/montaje de componentes 3D, variantes de RAM/GPU/almacenamiento/refrigeración y separación entre finalizar el armado y confirmar un pedido con Yape.

## 1. Objetivo

Corregir primero la confiabilidad del armado y la colocación de sus modelos; después separar la vista final de la PC del flujo de compra. La solución debe partir del catálogo real recibido por la app y de los modelos locales que ya existen. No se deben agregar productos de ejemplo ni imágenes de producto simuladas.

El trabajo futuro se dividiría en:

1. Reproducir y diagnosticar por qué una selección individual no aparece hasta que se elige otra pieza.
2. Calibrar RAM, GPU, cooler y unidades de almacenamiento sobre las anclas y variantes reales.
3. Convertir **Armar PC** en una transición a una vista final de solo lectura y conservar Yape como acción de compra separada.
4. Verificar los resultados en el teléfono, incluyendo cambios rápidos, rotación táctil y movimiento reducido.

## 2. Evidencia de las capturas

| Captura | Lo que se aprecia | Qué demuestra y qué no |
|---|---|---|
| 1 — Refrigeración | La tarjeta de producto muestra DeepCool LS720 360 mm ARGB y su imagen; en el visor se ve el conjunto de radiador/ventiladores en una posición que no parece corresponder claramente al techo de la caja. | La imagen de catálogo llega. El montaje/pivote del modelo líquido necesita verificación. La captura por sí sola no prueba un fallo de compatibilidad. |
| 2 — Almacenamiento | Se ven las miniaturas y los nombres de Kingston A400 SATA y Crucial P3 Plus NVMe; el visor sigue mostrando una pieza grande que parece estar fuera de su ranura. | La carga de las imágenes de productos funciona en esa pantalla. El fallo observado es el modelo 3D/ubicación, no necesariamente la descarga de imágenes. |
| 3 — GPU | La tarjeta de producto ASUS RTX 4070 Super está visible, mientras que en el visor la GPU aparece de canto/desalineada respecto a la placa. | El producto fue seleccionado y su imagen existe; hace falta calibrar orientación y posición de la geometría 3D. |
| 4 — Placa madre | La tarjeta seleccionada ASUS TUF B760 aparece, pero el visor conserva el gabinete esquelético y la placa naranja de referencia. | Es evidencia del síntoma “seleccionada en UI, modelo real aún no visible”. No identifica si fue carga, error, revisión obsoleta o falta de render del WebView. |
| 5 — `clay_ram.png` | Vista del recurso estático de RAM clay oscura. | Es una miniatura/referencia del kit, no prueba de cómo queda `ram.glb` dentro de la escena. |
| 6 — `clay_ram_rgb.png` | Vista del recurso estático de RAM RGB. | Muestra la variante visual deseada, pero no prueba que el nodo/material RGB esté siendo iluminado en el WebView. |

Las capturas no incluyen `Logcat`, consola WebView ni el resultado de `partMounted`/`partError`. Por ello, el retraso de montaje se tratará como un problema reproducible cuya causa aún debe aislarse, no como una causa raíz ya confirmada.

## 3. Hallazgos comprobables en el código actual

### 3.1 La selección Android y el montaje 3D son dos operaciones independientes

- [`BuildPcActivity.updateSelection`](../app/src/main/java/com/example/tacnalaptop_servicios_web/BuildPcActivity.kt#L340) actualiza el mapa de selección, total y tarjeta del producto; después encola `setPart()` o `setRamVariants()`, además de llamar al resaltado y actualizar los fantasmas.
- [`PcStageView.setPart`](../app/src/main/java/com/example/tacnalaptop_servicios_web/ui/showcase/PcStageView.kt#L123) no devuelve un resultado de carga a Kotlin. La llamada entra a una cola/evaluación JavaScript y la Activity puede mostrar el producto como seleccionado antes de que el GLB esté montado.
- [`PcStageView.enqueue`](../app/src/main/java/com/example/tacnalaptop_servicios_web/ui/showcase/PcStageView.kt#L320) usa `evaluateJavascript` sin callback de confirmación de la operación. El puente recibe `partMounted`, `partFallback` o `partError` en [`handleEvent`](../app/src/main/java/com/example/tacnalaptop_servicios_web/ui/showcase/PcStageView.kt#L328), pero `partMounted` se usa solo para log de depuración y el estado visual de la Activity no representa “cargando pieza”.
- [`stage.js.setPart`](../app/src/main/assets/3d/stage/stage.js#L621) y [`setRamVariants`](../app/src/main/assets/3d/stage/stage.js#L672) esperan la carga del GLB de forma asíncrona. El `partMounted` se emite después de añadir el objeto a la escena y se solicita un render después del montaje.
- [`stage.js.renderFrame`](../app/src/main/assets/3d/stage/stage.js#L123) renderiza bajo demanda. La carga del GLB solicita un render, pero la captura de la pantalla no permite verificar que se procesó el render posterior a la inserción de la pieza.

**Conclusión:** el contrato actual no da a la UI una confirmación observable de que “la pieza solicitada ya está en la escena”. Esto puede ocultar un error o una carga en curso, pero no basta para afirmar que sea la única causa de que la primera selección no aparezca. Se debe capturar una secuencia por ranura con identificador de solicitud, tiempo, variante y resultado.

### 3.2 Variantes y transforms 3D no están alineados entre archivos

- En [`pc_compatibility_rules.json`](../app/src/main/assets/data/pc_compatibility_rules.json#L2546), la regla de GPU `2fan` resuelve `parts/gpu_compacta.glb`.
- En el manifest de runtime [`parts_manifest.json`](../app/src/main/assets/3d/parts_manifest.json#L46), la variante `2fan` apunta actualmente a `parts/gpu.glb`. Por eso la ruta indicada por la regla no corresponde a la ruta que resuelve el visor.
- El manifest del kit clay [`modelos3D/tacnalaptop-kit-clay/assets/3d/parts_manifest.json`](../modelos3D/tacnalaptop-kit-clay/assets/3d/parts_manifest.json) conserva el mapeo antiguo a `gpu_compacta.glb`. También hay manifests en otros kits. Es una divergencia de versiones, no una razón para mover carpetas.
- La GPU runtime tiene una rotación y un offset comunes para `default`, `3fan` y `2fan`. [`stage.js.placePart`](../app/src/main/assets/3d/stage/stage.js#L410) añade una excepción distinta para `gamer_vidrio`. Un único offset para todos los modelos/cajas puede mover la GPU fuera de la placa; las coordenadas deben validarse contra cada perfil de gabinete.
- La convención documentada en [`GUIA_ARMADO_PC_3D.md`](../modelos3D/GUIA_ARMADO_PC_3D.md) indica +Y arriba, +Z hacia el frente, placa en XY y GPU con eje largo en X. También indica no editar los GLB: las correcciones de colocación van en el manifest o en `stage.js`.

**Conclusión:** antes de cambiar números de rotación/offset se debe comparar bounds, origen/pivote y ejes de `gpu.glb` y `gpu_compacta.glb`, y validar las tres cajas disponibles. No se debe corregir “a ojo” usando una sola captura.

### 3.3 RAM por defecto y RAM RGB

- El manifest runtime [`parts_manifest.json`](../app/src/main/assets/3d/parts_manifest.json#L75) ya ofrece `ram.glb` como `default` y `ram_rgb.glb` como `rgb`, con la misma rotación y escala.
- La regla de variante en [`pc_compatibility_rules.json`](../app/src/main/assets/data/pc_compatibility_rules.json#L2546) selecciona RGB mediante términos del nombre/modelo/marca y termina en un patrón comodín para el modelo clay normal.
- La selección de variante ocurre en [`BuildPcActivity.variantFor`](../app/src/main/java/com/example/tacnalaptop_servicios_web/BuildPcActivity.kt#L435), que consume la variante del cerebro y luego el manifest.
- El manifest describe un nodo `rgb_bar`, pero el [`stage.js`](../app/src/main/assets/3d/stage/stage.js) actual no contiene lógica que busque ese nodo o le configure `emissiveIntensity`. Por tanto, el archivo puede ser la variante RGB sin que el visor destaque su barra.
- El producto TeamGroup referido por el usuario no está identificado por ID/nombre exacto en las capturas disponibles. No se debe crear una excepción de marca hasta contrastar el producto real y los campos `nombre`, `modelo` y `marca` que devuelve la API.

**Conclusión:** la preferencia deseada se puede expresar con el modelo clay normal como default. Una memoria solo debería elegir `rgb` si los datos reales del producto lo indican. La versión RGB necesitará una apariencia propia en el visor; no conviene animar un ciclo de color por cada selección, sino usar una emisión estática y visible, salvo que el usuario solicite explícitamente una animación.

### 3.4 NVMe, SSD SATA y HDD

- Las reglas actuales distinguen NVMe/M.2 y SATA, pero el patrón final comodín de almacenamiento usa `parts/ssd.glb`. Un producto HDD sin patrón específico puede terminar recibiendo el modelo default de SSD/NVMe.
- El manifest de runtime asigna `ssd` a un único `slot_ssd` tanto para `ssd.glb` como para `ssd_sata.glb`.
- [`stage.js.setStorageVariants`](../app/src/main/assets/3d/stage/stage.js#L708) monta ambos productos en ese mismo ancla; a la segunda unidad le suma siempre `0.075` al eje X, independientemente de que sea NVMe o SATA.
- La referencia de anclas runtime [`anchors.json`](../app/src/main/assets/3d/parts/anchors.json#L27) contiene `slot_ssd`, no anclas separadas para M.2, bahía de 2.5" o bahía de 3.5".
- En los assets encontrados existen `ssd.glb` y `ssd_sata.glb`; en las rutas revisadas no se encontró un GLB identificado como HDD/disco duro. La existencia de un producto HDD en el catálogo no implica que exista un modelo 3D HDD.

**Conclusión:** no es seguro ubicar una unidad SATA o HDD en `slot_ssd`, que representa el punto de la unidad M.2. Primero se debe distinguir tipo y forma física del producto; después mapearlo a una posición de bahía verificada por gabinete. No inventar el GLB HDD ni una coordenada. Si el catálogo incluye HDD y no hay modelo compatible, mantener la selección real y dejar explícito que aún no tiene representación 3D.

### 3.5 Refrigeración líquida

- El manifest asigna modelos de refrigeración líquida por variante y documenta el origen de `cooler_liquida.glb` en `slot_cooler`; el modelo contiene bomba, mangueras y radiador.
- La regla de variantes identifica refrigeración líquida por términos como AIO/360 mm. En la captura el producto es un DeepCool LS720 de 360 mm.
- `placePart` posiciona el GLB completo usando el ancla `slot_cooler`; el manifest no tiene un transform independiente que ubique la bomba sobre CPU y el radiador en el techo para cada gabinete.

**Conclusión:** se debe verificar pivote, dimensiones, orientación, radiador de 360 mm y colisiones con RAM/GPU/tapa. La alerta de compatibilidad física y el montaje visual son problemas diferentes; no asumir que pasar una regla del cerebro garantiza que el radiador quepa en la escena.

### 3.6 “Armar PC” actualmente abre el flujo de pedido

- El botón `btnCreateOrder` está enlazado a `showOrderSummary()` en [`BuildPcActivity`](../app/src/main/java/com/example/tacnalaptop_servicios_web/BuildPcActivity.kt#L154).
- [`showOrderSummary`](../app/src/main/java/com/example/tacnalaptop_servicios_web/BuildPcActivity.kt#L725) inicia `startFinalShowcase()` y luego muestra un BottomSheet con resumen, consejos, total y el botón “Confirmar pedido con Yape”.
- El POST solo se ejecuta después de la confirmación explícita de ese modal, en [`submitOrder`](../app/src/main/java/com/example/tacnalaptop_servicios_web/BuildPcActivity.kt#L857). El flujo actual es un pedido con método Yape; en el código revisado no se encontró una acción independiente de “finalizar armado” que congele la selección y mantenga una vista libre.
- El layout ya tiene el WebView `pcBuildStage`, la zona desplazable `buildControlsScroll`, `layoutBuildChecks` y la barra inferior `buildBottomBar`/`btnCreateOrder` en [`activity_build_pc.xml`](../app/src/main/res/layout/activity_build_pc.xml#L85).

**Conclusión:** “Armar PC” mezcla dos intenciones. La pantalla final de configuración debe ser un paso local, sin petición de red. La creación del pedido/proforma y la confirmación Yape deben permanecer como acciones posteriores y explícitas.

### Resumen visual Antes / Después / Por qué

| Antes | Después | Por qué |
|---|---|---|
| La tarjeta nativa confirma una pieza seleccionada antes de que el WebView confirme su montaje. | Mostrar estado de carga y resultado por ranura; conservar placeholder o pieza válida hasta el resultado. | Evita interpretar “seleccionado” como “montado” y permite diagnosticar el primer componente sin seleccionar otro. |
| La GPU puede quedar de canto/fuera de la placa y las variantes `2fan` no tienen el mismo mapeo entre reglas y manifest. | Unificar la ruta real de cada variante y calibrar transforms por gabinete, usando la orientación documentada. | Corrige la pieza visible y elimina una discrepancia de configuración confirmada. |
| RAM normal/RGB comparte transform y no hay lógica runtime que destaque `rgb_bar`. | Mantener clay oscura como default; activar una apariencia RGB visible solo cuando el producto real corresponda a esa variante. | Respeta la preferencia del usuario sin clasificar por marca a ciegas. |
| SATA/NVMe/HDD usa el mismo `slot_ssd`; la segunda unidad se desplaza siempre en X. | Montar cada tipo en una ubicación física validada y no representar HDD con un GLB de NVMe. | La forma de almacenamiento determina su posición; un único ancla M.2 no representa una bahía SATA/HDD. |
| “Armar PC” inicia la presentación y abre el resumen que ofrece confirmar Yape; la selección sigue editable detrás. | “Armar PC” entra a una vista final de solo lectura; “Crear proforma / continuar con Yape” inicia aparte la compra explícita. | Separa explorar la configuración de enviar un pedido y evita cambios accidentales. |

## 4. Plan de cambios por archivo

| Archivo | Cambio que se propone realizar | Verificación específica |
|---|---|---|
| [`BuildPcActivity.kt`](../app/src/main/java/com/example/tacnalaptop_servicios_web/BuildPcActivity.kt) | Separar estado editable del estado final/solo lectura. Cambiar el listener del botón para que “Armar PC” cierre la edición y active la vista final, no `showOrderSummary()`. En modo final, impedir cambios de spinner, cambio/quitar segunda unidad y navegación de componentes; agregar una salida deliberada a modo edición si se aprueba. Separar la acción “Crear proforma / continuar con Yape”, que reutiliza el resumen y `submitOrder()` solo tras confirmación. En taps del visor, seleccionar el producto asociado sin reabrir el stepper si la PC está finalizada. | Presionar Armar PC no envía POST ni abre el resumen Yape; componentes y total quedan congelados; una acción separada permite llegar a la confirmación de pedido. |
| [`activity_build_pc.xml`](../app/src/main/res/layout/activity_build_pc.xml) | Reutilizar el `PcStageView` estable. Añadir/ordenar una sección de vista final debajo del visor con tarjetas de los productos reales seleccionados e información del componente tocado. Mover allí los consejos que hoy solo aparecen en el BottomSheet. Ocultar/deshabilitar spinner, anterior/siguiente y controles de RAM/SSD en modo final. Adaptar el footer para distinguir “Armar PC” de “Crear proforma”. | En teléfono, el visor continúa siendo arrastrable y el usuario ve la lista/imagen de los productos y consejos debajo sin que tapen la escena. |
| [`PcStageView.kt`](../app/src/main/java/com/example/tacnalaptop_servicios_web/ui/showcase/PcStageView.kt) | Extender el puente de depuración para correlacionar solicitud, ranura, producto/variante y resultado `partMounted`/`partError`; exponer estado de carga/error recuperable a la Activity. Mantener errores de una pieza separados de los errores fatales del escenario. Las trazas detalladas solo se habilitarían en debug. | Al seleccionar solo una placa, Logcat muestra una solicitud y un resultado final identificable, sin necesitar seleccionar CPU para que aparezca. |
| [`stage.js`](../app/src/main/assets/3d/stage/stage.js) | Hacer verificable y consistente el ciclo “solicitar → cargar → montar → renderizar”. Conservar las revisiones por ranura para descartar cargas obsoletas; evitar borrar la pieza actualmente visible antes de que la nueva esté lista, o mantener un placeholder claro hasta confirmar el montaje. No ocultar un error como si fuera éxito. Distinguir instancias RAM/SSD por índice en los taps para que el panel final presente el producto correcto. Aplicar apariencia RGB a materiales clonados de `rgb_bar`; no alterar materiales compartidos del caché. Separar el montaje por tipo de unidad y perfil de caja. | Primera selección se monta/produce error sin evento adicional; cambio rápido no deja duplicados ni monta una variante antigua; cada pieza montada solicita un render; tap en cada módulo presenta la tarjeta correspondiente. |
| [`parts_manifest.json`](../app/src/main/assets/3d/parts_manifest.json) | Recalibrar `rotation`, `scale`, `offset` y `caseProfiles` con dimensiones/ejes medidos. Alinear `2fan` con la decisión de variante de las reglas. Definir transforms de RAM y refrigeración por variante y, donde se confirme posición física, perfiles de almacenamiento por caja. No copiar números sin una medición/preview real. | Manifest y archivos reales coinciden; cada gabinete soportado aloja GPU/RAM/cooler/unidades sin quedar fuera ni atravesar paneles. |
| [`pc_compatibility_rules.json`](../app/src/main/assets/data/pc_compatibility_rules.json) | Validar patrones de GPU/RAM/almacenamiento contra productos reales. Garantizar que lo que la regla llama `2fan`, `rgb`, `nvme` o `sata` exista con el mismo identificador en el manifest runtime. Añadir una regla HDD solo si el tipo aparece realmente en el catálogo y definir el resultado si no hay GLB HDD. | Contraste por ID/nombre/modelo/marca, sin falsos positivos; probar TeamGroup con los campos reales, no con el nombre supuesto. |
| [`PcCompatibilityBrainTest.kt`](../app/src/test/java/com/example/tacnalaptop_servicios_web/PcCompatibilityBrainTest.kt) | Añadir casos de clasificación y selección de variantes para RAM normal/RGB, GPU 2/3 ventiladores y SSD NVMe/SATA/HDD (si aplica a catálogo); verificar que descripción de compatibilidad no cambie la identidad del producto. | Pruebas unitarias específicas fallan antes del arreglo y pasan después. |
| [`validate_parts_manifest.js`](../validate_parts_manifest.js) | Ampliar, si los cambios de configuración lo requieren, las comprobaciones para ruta efectiva por variante, tamaños plausibles y perfiles/anclas disponibles. Conservar su función actual de validar archivos/bounds; no usarlo como sustituto de la inspección visual real. | `node --check app/src/main/assets/3d/stage/stage.js` y `node validate_parts_manifest.js` pasan después de implementar. |
| `app/src/main/res/values/strings.xml` | Añadir los textos de estado final, carga/error y acciones separadas, evitando nuevos textos permanentes hardcodeados en la Activity/XML. | Textos consistentes en español y no se truncan en el tamaño real de pantalla. |
| `docs/CAMBIOS_armador_proforma.md` | Crear al terminar la implementación con problema, causa raíz comprobada, archivos/símbolos, cambio, pruebas y riesgos. Este archivo actual es el plan, no el informe de cambios ejecutados. | El documento final diferenciará las causas probadas de las hipótesis descartadas. |

### Archivos que no propongo modificar

- `ApiConfig.kt`, contrato API, Volley y validación de nulos de `Product.kt`.
- Catálogo, `ProductActivity`, pedidos administrativos, paneles de usuario/admin y productos del backend.
- No mover ni renombrar carpetas existentes bajo `modelos3D/` o `app/src/main/assets/3d/`.
- No editar los `.glb` directamente. La guía 3D del proyecto indica que la colocación debe corregirse en manifest/escena. Si los GLB disponibles no permiten deducir una posición de bahía fiable, se documentará el bloqueo y se pedirá confirmación antes de alterar modelos binarios.
- No añadir un GLB ficticio de HDD, datos JSON de prueba en la interfaz ni dependencia/CDN.

## 5. Orden propuesto para implementar

### Fase A — Diagnóstico del montaje individual

1. Usar un APK generado desde el estado actual de la rama y anotar versión/build para no mezclar capturas de versiones distintas.
2. En un build debug, habilitar inspección de consola WebView solo para depuración y capturar `chrome://inspect`.
3. Instrumentar eventos por solicitud con: identificador, slot, id/nombre de producto, variante, ruta, tiempo de carga, posición/rotación/escala, resultado de montaje y motivo de error. No registrar cada frame.
4. Probar primero una placa y esperar el resultado sin cambiar de paso ni elegir CPU. Repetir con CPU y cooler por separado.
5. Si la carga acaba con `partError`, resolver primero ruta/archivo/ancla. Si `partMounted` llega y la pieza no se ve, verificar render, matrices, profundidad/material, cámara y oclusión. Si no llega ni error ni montaje, revisar cola WebView, revisión cancelada y excepciones JS.
6. Confirmar que el placeholder/fantasma no se elimine antes de tener una pieza o un error final visible. El estado de la tarjeta y el estado del visor deben distinguir “seleccionado” de “montado”.

**Criterio para cerrar esta fase:** elegir una sola pieza produce una confirmación de montaje/error y una escena coherente sin interacción adicional. Una selección posterior no es un workaround ni un paso necesario.

### Fase B — Inventario y calibración de variantes

1. Crear una tabla de una sola fuente de verdad: categoría + variante + GLB de runtime + GLB fuente del kit + transform + cajas compatibles.
2. Comparar bounds/orientación de las dos GPU. Alinear la regla `2fan` y el manifest, después probar los modelos sobre `slot_gpu` con motherboard ya montada.
3. Hacer que `ram.glb` sea el default clay oscuro. Activar `ram_rgb.glb` solo en productos que incluyan una señal RGB confirmada por datos del catálogo. Confirmar que la barra RGB se vea, no solo que se use el archivo distinto.
4. Validar visualmente la RAM de pie contra la placa. Probar una y dos unidades; confirmar que cada ancla corresponde a una ranura real y no atraviesa el disipador/cooler.
5. Separar almacenamiento NVMe/M.2 de SSD SATA y HDD:
   - NVMe usa ancla M.2.
   - SATA 2.5" necesita posición de bandeja/soporte por caja.
   - HDD 3.5" solo tendrá representación si se identifica un modelo real disponible.
   - No aplicar un desplazamiento fijo de segunda unidad sin considerar tipo y caja.
6. Revisar `cooler_liquida` completa en cada gabinete. Verificar bomba sobre CPU, mangueras y radiador en el lugar indicado; comprobar especialmente que un AIO de 360 mm no choque con RAM/GPU ni salga de la caja.
7. Calibrar con las cajas `default`, `negro`, `gamer_vidrio` y `gamer_vidrio_v2`, porque las dimensiones y anclas de `gamer_vidrio` no son iguales.

**Criterio para cerrar esta fase:** una pieza por ranura, sin huecos/flotación/solapamiento evidente en los modelos elegidos; cambiar variante o caja mantiene las partes alineadas. Las limitaciones sin modelo/ancla deben quedar explicadas en el producto y no enmascararse con una pieza incorrecta.

### Fase C — Vista final “PC armada” y compra separada

1. Al pulsar **Armar PC**, validar que haya al menos un componente y congelar la selección actual.
2. Cambiar a una vista final de solo lectura: sin spinner, navegación de pasos, agregar/quitar módulos ni cambios de producto.
3. Mantener el modelo en la misma pantalla con órbita libre y sin animación de giro obligatoria. El giro lento puede mantenerse únicamente como presentación deliberada, cancelable y omitido cuando el sistema tiene movimiento reducido.
4. Mostrar bajo el visor una lista de componentes seleccionados con nombre, miniatura real del producto, variante/unidad y precio. Un toque sobre una pieza puede enfocar/resaltar esa categoría y seleccionar la tarjeta informativa correspondiente, sin habilitar edición.
5. Mostrar las recomendaciones del cerebro en esa zona de resumen, no como contenido oculto solo en la confirmación de pedido.
6. Mantener una acción aparte **Crear proforma / continuar con Yape**. Esa acción abre el resumen actual y la red solo se usa tras el botón explícito **Confirmar pedido con Yape**. No llamar a `submitOrder()` al entrar a vista final.
7. Definir si se ofrece una acción explícita **Volver a editar** para abandonar el modo final. Mientras el usuario esté en vista final, no debe poder alterar piezas accidentalmente.

**Criterio para cerrar esta fase:** “Armar PC” no genera solicitud de pedido, no abre directamente el pago y deja el armado visible/consultable; el pedido solo se crea después de la confirmación de Yape.

## 6. Pruebas de aceptación en teléfono

Las capturas actuales no sustituyen estas pruebas. Registrar modelo de teléfono, versión Android, versión del APK y estado de animaciones del sistema.

### Selección y montaje 3D

1. Abrir el armador desde cero, seleccionar únicamente una placa y esperar sin cambiar de componente. Confirmar que aparece, se puede arrastrar la cámara y se emite un solo resultado de montaje/error.
2. Repetir con CPU y cooler seleccionados individualmente.
3. Cambiar una pieza A → B → A rápidamente. Confirmar que no termina montada una petición antigua, no se duplican objetos y el visor sigue respondiendo al gesto.
4. Cambiar de etapa sin cambiar el producto; confirmar que la selección existente no desaparece ni se vuelve a “Omitir”.
5. Probar modo de animaciones activado y desactivado; errores de una pieza no deben ocultar el gabinete ni detener el render de la escena.

### Geometría y variantes

1. Placa + CPU + GPU 2-fan y GPU 3-fan, por separado; revisar ranura PCIe y profundidad/orientación de la tarjeta.
2. RAM clay default y producto RGB real; después dos módulos. Confirmar orientación vertical y que RGB destaque en el visor solo para la variante RGB.
3. NVMe M.2, SSD SATA y HDD si existe el producto/modelo real. Confirmar que cada uno se monta en su tipo de soporte; una imagen de catálogo visible no cuenta como modelo 3D montado.
4. Cooler stock, torre y líquido 360 mm; observar RAM, GPU, bomba, mangueras, techo y ventiladores del gabinete.
5. Repetir en `negro`, `gamer_vidrio` y `gamer_vidrio_v2`; comprobar que no haya diferencias de posición por el perfil.
6. Rotar a vistas frontal, lateral y superior. La prueba no se aprueba mirando solo el preset de cámara del paso.

### Vista final y proforma

1. Completar una selección, pulsar **Armar PC** y confirmar que no quedan controles de agregar/quitar/cambiar.
2. Arrastrar la PC libremente; seleccionar/tocar GPU, RAM, SSD y cooler y comprobar que el panel informa el componente/producto correcto.
3. Confirmar que imágenes, nombre, unidades, total y consejos corresponden a `selectedProducts`/`multiSelections` reales.
4. Volver a editar solo mediante la acción intencional que se acuerde; al volver, mantener selección y total sin duplicados.
5. Confirmar que no se hizo POST al armar la PC. Solo tras **Crear proforma / continuar** y **Confirmar pedido con Yape** debe pasar por el flujo de autenticación/pedido existente.

### Logs a guardar

- Filtrar Logcat por `PcStageView` y `BuildPcActivity`.
- Guardar secuencias de `partRequested`, `partMounted`, `partFallback` y `partError` con slot, variante, path e identificador.
- Guardar la consola WebView de `chrome://inspect` alrededor de una selección de placa aislada y cualquier error de carga/recurso.
- No guardar logs por frame ni introducir `console.log` permanente en producción.

## 7. Riesgos y decisiones pendientes

1. **Causa del retraso inicial aún no confirmada.** La arquitectura asíncrona no muestra estado de carga a la Activity; instrumentar antes de atribuirlo a GPU, cámara o rendimiento.
2. **HDD no identificado entre los GLB revisados.** `ssd_sata.glb` sí existe, pero no equivale a un modelo HDD. Si se requiere representación HDD, se necesita localizar un recurso existente o aprobar un recurso nuevo.
3. **Bahías SATA/HDD sin ancla específica documentada.** `slot_ssd` corresponde a la representación M.2 actual. No escribir offsets arbitrarios como solución definitiva.
4. **Variantes de GPU divergentes entre kits y runtime.** Elegir qué asset debe representar cada variante tras comparar bounds y verlo dentro del gabinete; mantener la regla y el manifest sincronizados.
5. **Producto TeamGroup RGB sin ID confirmado.** Obtener el producto exacto de la API antes de ajustar patrones; no inferir por marca únicamente.
6. **Cambiar “Armar PC” puede alterar una expectativa de compra.** La interfaz final debe separar claramente vista/armado de pedido/pago. Confirmar el texto de la acción de compra antes de implementar.
7. **No se debe afirmar compatibilidad física certificada.** Los consejos del cerebro son recomendaciones basadas en especificaciones disponibles; faltantes de medidas deben comunicarse como “no verificado”, no como compatible/incompatible.

## 8. Resultado de esta revisión

Solo se creó este documento de plan. No se cambió `BuildPcActivity`, XML, `PcStageView`, `stage.js`, manifests ni reglas; no se ejecutó código, build o prueba. La implementación debe comenzar por la Fase A y no considerar corregida la escena hasta verificar el montaje de una sola pieza en el dispositivo.
