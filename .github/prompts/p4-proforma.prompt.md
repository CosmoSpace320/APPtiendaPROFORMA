---
description: 'Proforma: filtro de GPU, RAM hasta 4 y pedido'
agent: 'agent'
---
# P4 — Proforma: filtros, RAM hasta 4, pedido

**Modo:** Agent. Haz solo lo que pide este prompt y solo en los archivos permitidos.

**Archivos a leer primero:**
- `app/src/main/java/com/example/tacnalaptop_servicios_web/BuildPcActivity.kt`
- `app/src/main/java/com/example/tacnalaptop_servicios_web/PcCompatibilityBrain.kt`
- `app/src/main/assets/3d/stage/stage.js`
- `app/src/main/java/com/example/tacnalaptop_servicios_web/ui/showcase/PcStageView.kt`
Léelos completos con las herramientas de lectura del agente antes de editar (son archivos grandes).

**Skills a usar:** `tacnalaptop-colocacion-3d` (solo para la parte de RAM en 3D).

Este prompt es autocontenido. Si algo no coincide con el código real, dilo y propone la alternativa antes de cambiar nada.

**Archivos permitidos:** `BuildPcActivity.kt`, `PcCompatibilityBrain.kt`, `PcStageView.kt` (solo `setRamVariants`), `stage.js` (solo `setRamVariants`).

### Hallazgos
- **Filtro de GPU roto** (`BuildPcActivity.kt` ~línea 316): la condición contiene `hasIntegratedGraphics != false ||`. Si no hay CPU elegido o la CPU tiene gráficos integrados, **se salta el chequeo de largo de GPU contra el gabinete**. Debería evaluarse solo por largo de GPU y espacio del gabinete.
- **RAM limitada a 2** en UI (`ramSlotLimit().coerceAtMost(2)`) y en el 3D (`slice(0, 2)`), aunque las placas y los gabinetes tienen **4 anclas** de RAM.
- **Pedido** (`submitOrder`): si el usuario elige la misma RAM dos veces se envían dos líneas con el mismo `id_producto` y `cantidad: 1`; no hay validación de stock.
- Se puede crear un pedido **sin placa, CPU ni fuente**: solo se muestran avisos (severidad REQUIRED), no bloquea.
- `slotForProduct` (clasificación por regex sobre texto normalizado) se recalcula en cada paso. Con 54 productos casi no pesa; no es la causa del lag.

### Prompt

Contexto: Armador de PC (`BuildPcActivity.kt` + `PcCompatibilityBrain.kt`). Lee ambos archivos completos.

OBJETIVO: corregir la lógica de filtrado y de pedido de la proforma. No cambies el diseño.

TAREAS
1. Filtro de GPU: reescribe la condición de modo que, cuando se conoce el largo de la GPU y el gabinete elegido tiene espacio máximo de GPU, la GPU se acepte solo si cabe. Lógica correcta (adáptala a los nombres reales):
   `gpuFits = gpuLengthMm == null || caseClearanceMm == null || gpuLengthMm <= caseClearanceMm`
   La condición de gráficos integrados (`hasIntegratedGraphics`) NO debe formar parte de este chequeo. Si hay una regla de negocio distinta sobre CPUs con y sin iGPU (por ejemplo, avisar que sin iGPU la GPU es obligatoria), muévela al módulo de avisos (`advice`) y no al filtro de candidatas.
2. Cuando una GPU quede fuera por no caber, no la ocultes sin explicación: muéstrala deshabilitada con el motivo ("No cabe: 330 mm > 300 mm") o incluye una opción para ver "todas las opciones" (ya existe `showAllOptions`; reutilízala).
3. RAM hasta 4 módulos: el tope sale de `min(ranuras de la placa, 4)`. Actualiza el contador de la UI ("x / N seleccionados"), la compatibilidad (capacidad total, ranuras) y el 3D (`setRamVariants` sin `slice(0, 2)`: usa el número de anclas `slot_ram_*` del gabinete). El orden de llenado de ranuras debe ser el de las anclas (1,2,3,4).
4. Pedido (`submitOrder`): agrupa por `id_producto` y suma cantidades antes de enviar (ejemplo: dos RAM iguales → una línea con `cantidad: 2`). Antes de enviar, valida `cantidad <= stock` de cada línea y, si falla, muestra qué producto no tiene stock suficiente. Si el contrato de la API no admite `cantidad > 1`, mantén el comportamiento actual y déjalo documentado.
5. Piezas imprescindibles: si faltan placa, CPU, RAM o fuente, muestra un diálogo de confirmación ("Tu configuración está incompleta: faltan X, Y. ¿Enviar de todas formas?") con acciones "Seguir editando" (principal) y "Enviar así". No bloquees el envío de forma dura.
6. Rendimiento: evita reclasificar los 54 productos en cada `renderStage`. Calcula el `slot` por producto una vez al cargar la lista y guárdalo en un mapa `productId → slot`.
7. Tests unitarios (JUnit) para: filtro de GPU (cabe/no cabe/sin datos), agrupación de pedido, tope de RAM por ranuras y capacidad.

NO HAGAS
- No cambies textos visibles, colores ni layouts.
- No cambies el contrato de la API ni los nombres de campos del JSON de pedido.

CRITERIOS DE ACEPTACIÓN
- Elegir un gabinete pequeño filtra (o marca como no compatibles) GPUs largas, con y sin CPU elegida, con y sin iGPU.
- Se pueden elegir y ver en 3D hasta 4 módulos de RAM si la placa lo permite.
- El JSON del pedido no tiene `id_producto` repetidos.
- Los tests pasan con `./gradlew testDebugUnitTest`.

ENTREGABLE: `docs/CAMBIOS_PROFORMA.md`.
