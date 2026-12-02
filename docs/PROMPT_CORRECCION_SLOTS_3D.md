# Prompt para corregir slots 3D, RAM y clasificación de productos

Actúa como ingeniero Android senior especializado en Kotlin/XML, WebView y three.js para TACNALAPTOP. La Fase 1 ya fue probada y aprobada en un teléfono. Antes de empezar la Fase 2 (diagnóstico del lag), corrige los fallos funcionales de GPU, PSU, RAM y clasificación descritos abajo.

## Reglas obligatorias

- Antes de editar, lee el contenido actual de cada archivo que vayas a modificar y sigue el flujo real del código. Si este prompt o el informe no coincide con el código, explica la diferencia y no inventes rutas, recursos ni APIs.
- No modificar `ApiConfig.kt`, la URL/contrato API, Volley ni la validación de nulos de `Product.kt`.
- No insertar productos de prueba ni JSON duro en la interfaz. Usa productos que llegan del catálogo real. Las pruebas unitarias pueden construir objetos de producto aislados.
- No tocar pedidos, panel de cliente ni panel admin.
- Los modelos, texturas, scripts y librerías three.js deben seguir siendo locales. No usar CDN ni descargar dependencias.
- Mantener movimiento reducido y ciclo de vida de la escena. No iniciar animaciones que continúen al pausar la vista.
- No empezar la Fase 2 ni hacer optimizaciones generales de rendimiento. Detente al acabar esta corrección y espera mi prueba en el teléfono.

## Archivos que debes inspeccionar antes de editar

1. `app/src/main/assets/3d/parts_manifest.json`
2. Todos los `.glb` reales de `app/src/main/assets/3d/parts/`
3. `app/src/main/assets/3d/stage/stage.js`
4. `app/src/main/java/com/example/tacnalaptop_servicios_web/ui/showcase/PcStageView.kt`
5. `app/src/main/java/com/example/tacnalaptop_servicios_web/BuildPcActivity.kt`
6. `app/src/main/java/com/example/tacnalaptop_servicios_web/PcCompatibilityBrain.kt`
7. El archivo de pruebas existente para `PcCompatibilityBrain` y `app/src/main/res/layout/activity_build_pc.xml`
8. `app/src/main/assets/data/pc_compatibility_rules.json`

## Hechos comprobados en el checkout actual: verifica que sigan vigentes

- El manifiesto actual declara GPU `default` en `parts/gpu.glb`, variante `2fan` en `parts/gpu_compacta.glb` y PSU `default` en `parts/psu.glb`.
- En `app/src/main/assets/3d/parts/` existen `gpu.glb`, `gpu_compacta.glb` y `psu.glb`. No vi `gpu_dual_fan.glb` ni `psu_atx.glb`: esos nombres de los informes son ejemplos, no rutas que debas introducir.
- El gabinete contiene los anclajes `slot_*`; el código obtiene esos nodos desde `caseRoot` y coloca las piezas sobre ellos. No exijas que cada GLB de GPU, PSU o RAM contenga sus propios nodos `slot_*`. Valida los anclajes en los GLB de gabinete y la geometría/categoría en los GLB de piezas.
- `stage.js` ya tiene un mapa `slotRevisions` y compara la revisión antes de agregar resultados de cargas asíncronas. Audita y completa ese mecanismo; no añadas un segundo mapa de tokens redundante sin demostrar que el existente no cubre un caso.
- `PcCompatibilityBrain.slotForProduct()` construye actualmente `name` incluyendo `descripcion`. En la rama de categoría de procesador, `isCoolerProduct(name)` puede cambiar el resultado a `cooler`. Esto es un candidato concreto para el Ryzen 5 5600G cuya descripción puede decir “disipador incluido”; confirma la causa con datos/log antes de cambiarla.

Si cualquiera de estos hechos ya no coincide con el árbol real, informa el cambio y usa la versión que realmente existe.

## Síntomas confirmados en la prueba

1. RTX 4070 Super y RTX 4060 actualizan el total, pero no reemplazan el fantasma naranja de GPU.
2. Gigabyte Radeon RX 7600 monta una pieza incorrecta, similar a RAM o SSD M.2.
3. Al omitir o cambiar una GPU puede permanecer en el gabinete un modelo anterior.
4. MSI MAG A750BN, XPG Core Reactor 850W y Corsair CV650 actualizan el total, pero no se ven en el slot PSU.
5. Corsair Vengeance RGB y “Ram memoria prueba ike” aparecen con orientación incorrecta.
6. La segunda selección de RAM/almacenamiento se hace desde el mismo Spinner y puede reemplazar o confundir la primera selección.
7. Ryzen 5 5600G aparece en `06 · Refrigeración`, aunque la categoría recibida del catálogo es `Procesadores (CPU)`.

No des por hecho que el fallo de GPU/PSU es solo un problema de nombre de variante. Sigue la selección de extremo a extremo y verifica el modelo realmente cargado.

## 1. Diagnóstico de cada producto y modelo antes de corregir

Para cada producto real probado, crea en tu respuesta una tabla con:

| Producto e ID | Categoría recibida | Slot enviado | Variant de `BuildPcActivity` | Clave del manifiesto resuelta | Ruta GLB cargada | Bounding box final |
|---|---|---|---|---|---|---|

Incluye al menos RTX 4070 Super, RTX 4060, Radeon RX 7600 y las tres PSU nombradas. Usa nombre, ID y categoría del catálogo actual; no fabriques IDs ni registros.

Rastrea en código, no por suposición:

1. La clasificación y el slot actual del producto.
2. El valor devuelto por `variantFor()` y, cuando corresponda, por `PcCompatibilityBrain.modelVariant()`.
3. La búsqueda de esa variante en `parts_manifest.json`.
4. La ruta exacta que `variantPath()` abre y el GLB que termina montándose.
5. Las dimensiones del bounding box del modelo luego de aplicar la transformación usada al colocarlo. Reporta las tres dimensiones y las unidades del manifiesto.

Para PSU verifica además en cada variante de gabinete usada:

- Que exista el nodo real `slot_psu`.
- Su posición mundial/local y la escala/transformación final con que se coloca `psu.glb`.
- Que el modelo no quede detrás de la pared del gabinete, fuera del encuadre o a escala incorrecta.

Si algún producto no se puede reproducir con los datos actuales, indícalo claramente. No inventes un resultado de carga.

## 2. Mapeo, variantes y fallback para GPU/PSU

- Corrige la variante de Radeon para que resuelva a una GPU real, nunca a RAM o almacenamiento.
- Asegura que cualquier variante GPU desconocida o sin entrada específica resuelva al `default` de GPU del manifiesto. En el checkout actual ese recurso es `parts/gpu.glb`. Conserva `parts/gpu_compacta.glb` para la variante compacta solo si la regla y el producto justifican usarla.
- Asegura que cualquier variante PSU desconocida o sin entrada específica resuelva al `default` PSU. En el checkout actual ese recurso es `parts/psu.glb`.
- Antes de escribir rutas, vuelve a listar los GLB locales y verifica que existan. Si falta un modelo base necesario, detente en ese punto, informa la ruta ausente y no simules ni renombres un modelo de otra categoría para aparentar que funciona.
- `variantPath()` ya puede resolver `variants.default` cuando una variante no existe. Revisa por qué la selección actual no produce una pieza visible y corrige la causa real, incluyendo los casos en que `modelVariant()` devuelve una variante que no tiene entrada de manifiesto.
- Cuando se use el default porque la variante pedida no existe, la app debe emitir un evento recuperable de fallback y `PcStageView` debe registrar:
  `Log.w("PcStageView", "slot=<slot> variant=<variant> fallback")`
  Puede incluir la ruta efectiva como dato adicional. El fallback no debe llamar a `fail()`, ocultar el gabinete ni ocultar el visor.
- Mantén separado `partError` de un fallback correcto: el fallback es un warning recuperable; `partError` indica que no se pudo cargar ni montar una pieza.

## 3. Limpieza del slot y cargas asíncronas rápidas

- Añade o completa una función `clearSlot(slot)` que retire solo la geometría instalada de ese slot, incluidas las piezas RAM numeradas y la segunda unidad de SSD cuando corresponda. No debe borrar el gabinete ni piezas de otros slots.
- Inválida la carga anterior al recibir `null`/“Omitir esta categoría” y antes de empezar otra variante. Toda promesa de GLB debe verificar el token/revisión capturado inmediatamente antes de agregar la pieza o fallback a la escena.
- Reutiliza `slotRevisions` si sigue siendo el mecanismo existente. Incrementa la revisión para omitir y reemplazar, cubre todas las ramas async (modelo pedido y fallback) y descarta resultados obsoletos sin volver a agregarlos.
- Si una carga vigente falla, deja la ranura en un estado coherente: sin el mesh anterior pegado y con el fantasma/estado recuperable correspondiente. Un fallo de pieza no debe quitar la escena base.
- Al descartar un clon obsoleto, libera sus recursos propios si es necesario, sin disponer geometrías/materiales compartidos del caché.
- Prueba omitir GPU/PSU, cambiar rápidamente entre dos productos, cambiar de nuevo antes de que termine el primer GLB y provocar una ruta fallida. El último producto elegido debe ser el único que permanezca instalado.

## 4. Validador local de `parts_manifest.json`

Crea `validate_parts_manifest.js` en la raíz del proyecto para ejecutarlo así:

```powershell
node validate_parts_manifest.js
```

El validador debe:

1. Resolver y comprobar que existe cada ruta de GLB usada por `case`, variantes, slots, periféricos y hero del manifiesto.
2. Comprobar que los GLB de gabinete contienen los nodos ancla requeridos por los slots declarados y usados en `stage.js` (incluidos todos los `slot_ram_*`). No exijas anclas dentro de cada GLB de componente: las anclas de montaje pertenecen al gabinete.
3. Comprobar que cada GLB de componente contiene geometría válida y calcular dimensiones plausibles en metros. Contrastar como mínimo la dimensión mayor aproximada de GPU (~0.25–0.35 m) y RAM (~0.13–0.15 m); reporta también los valores reales para que un rango incorrecto no oculte un asset mal escalado.
4. Fallar con un mensaje claro si una variante de GPU/PSU apunta a un GLB identificado como RAM o almacenamiento, o viceversa.
5. Informar ruta, slot, variante y error concreto; terminar con código distinto de cero ante errores.

Usa herramientas/parsers locales ya disponibles. No descargues paquetes ni uses servicios externos. Si el mecanismo de lectura no puede comprobar dimensiones o nodos con fiabilidad, no anuncies que la validación pasó: explica qué comprobación falta.

## 5. Orientación correcta de RAM mediante transformación por variante

- Usa transformaciones de cada variante en `parts_manifest.json` (`file`, `rotation`, `offset` y `scale` según el formato que ya soporte `variantTransform()`).
- No introduzcas una rotación fija especial para RAM en `stage.js`; el placement genérico debe leer la transformación por pieza del manifiesto.
- Verifica la convención del proyecto: +Y arriba y +Z frente. Prueba tanto `slot_ram_1` como `slot_ram_2`, con `ram.glb` y `ram_rgb.glb` y con los dos productos reales indicados.
- El disipador/barra RGB debe quedar hacia el frente de la placa, no invertido. No afirmes que está resuelto con solo compilar: registra la transformación aplicada y confirma visualmente en el teléfono.

## 6. Segundo Spinner independiente para RAM y almacenamiento

- En `activity_build_pc.xml` agrega un segundo Spinner dedicado para seleccionar la unidad 2 de RAM o almacenamiento. Solo se muestra al pulsar `+ Agregar (opcional)` y después de que exista la unidad 1.
- El Spinner principal conserva la unidad 1. El nuevo Spinner solo controla `multiSelections[slot][1]`; cambiarlo no debe reemplazar ni limpiar la primera tarjeta/selección.
- Mantén estado independiente para unidad 1 y 2, total y vista 3D. Debe permitirse elegir un producto distinto o repetir el mismo producto en la segunda ranura; no filtres el producto principal de las opciones de la segunda unidad.
- RAM y almacenamiento deben poder quitar la segunda unidad sin afectar la primera. Respeta el máximo actual de dos unidades y el cálculo de compatibilidad/cantidad existente.
- Aplica el patrón de binding de la Fase 1 a ambos Spinners: `bindingStep` (o flags equivalentes separados), `setSelection(index, false)` y protección contra `onItemSelected` disparado durante el binding. Reconstruir las opciones del segundo Spinner no puede disparar una selección falsa sobre el principal.
- Mantén el contrato de pedido actual; verifica que dos unidades, incluso con el mismo ID, se representen correctamente en el resumen y en los items enviados. No cambies API/Volley para resolver el estado UI.

## 7. Diagnóstico y corrección de Ryzen 5 5600G en refrigeración

Primero reproduce y registra el motivo exacto. En el checkout actual, `slotForProduct()` incorpora la descripción al texto evaluado y la rama de categoría procesador llama `isCoolerProduct(name)`; verifica si palabras como “disipador incluido” en la descripción son las que desvían el producto a `cooler`.

- Añade logging de diagnóstico solo en build debug y limitado al producto afectado/casos de clasificación relevantes. Registra ID, categoría recibida, nombre, modelo, si coincidió una regla de cooler y slot final. No registres toda la descripción de todos los productos ni datos privados.
- Conserva la categoría explícita de la API como fuente primaria. Para `Procesadores (CPU)`, la descripción comercial no debe convertir un CPU en cooler.
- Para la heurística de seguridad, usa únicamente nombre y modelo: si contienen `ryzen`, `core i3/i5/i7/i9` o `procesador`, y no contienen términos de producto cooler (`cooler`, `disipador`, `ventilador`, `líquida`, `aio`), clasifica como CPU. No uses la descripción para decidir esta regla: las descripciones de coolers suelen enumerar CPUs compatibles.
- Mantén la clasificación real de coolers cuando la categoría o el nombre/modelo identifique un cooler. No resuelvas el bug haciendo que cualquier texto de compatibilidad Ryzen sea CPU.
- Añade pruebas unitarias enfocadas en `PcCompatibilityBrain`:
  - Ryzen 5 5600G de categoría `Procesadores (CPU)` con descripción “disipador incluido” -> CPU.
  - CPU Intel/AMD de categoría de procesador cuya descripción menciona un disipador -> CPU.
  - Cooler cuya descripción enumera Ryzen/Core compatibles -> cooler.
  - Categoría vacía con nombre/modelo CPU -> CPU.
  - Nombre/modelo explícito de cooler -> cooler.

## Verificación obligatoria

Ejecuta y corrige fallos hasta obtener éxito:

```powershell
node --check app\src\main\assets\3d\stage\stage.js
node validate_parts_manifest.js
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

No des por buena la solución solo porque compile. Entrega:

1. La tabla de diagnóstico GPU/PSU solicitada y dimensiones/ubicación de PSU.
2. Archivos modificados y motivo de cada cambio.
3. Resultado íntegro de los tres comandos de verificación.
4. Qué etiquetas/filtros buscar en Logcat. `PcStageView` no debe mostrar `partError` para las GPUs/PSU válidas; si se usa default, debe verse `slot=<slot> variant=<variant> fallback`.
5. Qué probar en el teléfono:
   - RTX 4070 Super, RTX 4060 y Radeon RX 7600; confirmar GPU visible.
   - Cambiar rápidamente entre las tres y luego omitir GPU; confirmar que no quedan meshes viejos.
   - MSI MAG A750BN, XPG Core Reactor 850W y Corsair CV650; confirmar pieza visible y posición correcta.
   - Seleccionar Corsair Vengeance RGB y “Ram memoria prueba ike”; probar la orientación de módulos 1 y 2.
   - Añadir una segunda RAM distinta y también repetir la misma; verificar que la primera no cambia. Repetir el flujo para almacenamiento.
   - Entrar a `06 · Refrigeración`; confirmar que Ryzen 5 5600G no aparece y que coolers reales sí.
   - Repetir con animaciones del sistema activadas y desactivadas.

Detente tras esta corrección y espera mi confirmación de la prueba real en el teléfono. No empieces la Fase 2 ni continúes con diagnóstico de lag por iniciativa propia.


## Adiciones

A. HIPÓTESIS A PROBAR PRIMERO (antes de editar el manifiesto): en la prueba, lo que resuelve a `default` de GPU (`gpu.glb`) o PSU (`psu.glb`) no se ve, mientras que lo que resuelve a una variante (Radeon → `2fan` → `gpu_compacta.glb`) sí se dibuja, aunque mal. Carga `gpu.glb`, `psu.glb` y `gpu_compacta.glb` por separado y reporta: tamaño de archivo, número de meshes, bounding box con unidades, escala efectiva al montar y si la carga resuelve o se rechaza. Confirma qué es realmente `gpu_compacta.glb`: si es una tarjeta mal orientada o escalada, la corrección es su transformación en el manifiesto, no solo la ruta. Si `gpu.glb` o `psu.glb` están dañados o vacíos, informa y detente en ese punto.

B. COMMITS: haz un commit de git por bloque (1-3 GPU/PSU/limpieza de slot, 4 validador, 5 orientación RAM, 6 segundo Spinner, 7 clasificación de CPU) para poder revertir uno sin perder los demás.

C. VALIDADOR SIN DEPENDENCIAS: un GLB se puede leer con Node puro. Lee el chunk JSON, toma el min/max del accessor POSITION de cada mesh y aplica las transformaciones de nodo para calcular el bounding box. No anuncies que "no se puede verificar" sin intentarlo así.