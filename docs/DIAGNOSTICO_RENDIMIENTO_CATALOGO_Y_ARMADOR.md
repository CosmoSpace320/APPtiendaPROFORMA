# Diagnóstico de rendimiento y navegación — TACNALAPTOP Android

**Fecha:** 27 de noviembre de 2026  
**Objetivo:** entregar a otra IA/ingeniero un diagnóstico verificable y un orden de edición para corregir el catálogo y el armador 3D antes de continuar con cambios visuales.

## 1. Resumen ejecutivo

Las capturas actuales muestran que las correcciones anteriores no resolvieron el flujo:

1. El hero del catálogo continúa visible durante el desplazamiento.
2. La paginación aparece al pie, separada del filtro de categorías.
3. La ola inferior ocupa visualmente una franja excesiva.
4. En el armador, al seleccionar una placa se presenta un selector de cantidad de almacenamiento en un paso que no corresponde. La captura muestra una placa de **S/ 459** y un total de **S/ 918**, consistente con una cantidad duplicada.
5. El visor no presenta una imagen estática durante la espera y puede ocultarse por un error de una pieza, aunque el gabinete/escena base aún pudiera servir.
6. La escena genera varios modelos fantasma con contornos geométricos y sombras. También existe un render loop continuo mientras `modelMixer` o `modelMotion` estén activos. Esto puede explicar lag en equipos móviles, pero se debe medir en dispositivo para confirmar cuánto aporta cada elemento.

No es un problema que se resuelva solo con cambios estéticos: hay errores concretos de estructura, estado de cantidad y manejo del ciclo de vida del visor.

## 2. Evidencia disponible y límites

Se revisaron las tres capturas adjuntas:

- **Catálogo:** se ve el hero de tienda todavía ocupando la parte superior, productos y la paginación abajo (“Página 1 de 5”).
- **Armador, placa seleccionada:** aparece “Almacenamiento (1–2)” con cantidad `2` mientras el paso visible es “01 · Placa madre”; el total mostrado es el doble del precio de la placa.
- **Armador, selección inicial:** la escena muestra el gabinete blanco y varios contornos naranja sobrepuestos.

No se recibió un archivo de video reproducible en los adjuntos disponibles; el análisis de interacción y fluidez se basa en las capturas y el código inspeccionado. Tampoco se verificó aquí el inventario en vivo de la API. El JSON local de ejemplo no debe tratarse como copia garantizada de los datos actuales del servidor.

El `parts_manifest.json` suministrado en `modelos3D/tacnalaptop-maestro-unificado/` y el que consume la app son idénticos (SHA-256 `A28BED00DE7E86EF4C738CF6E90F970E70D5B3D3529352E67BC1436F185F5F89`). Cambiar o volver a copiar ese manifiesto no parece ser la solución del bloqueo por sí solo.

## 3. Hallazgos confirmados en el código

### A. El hero no puede colapsar con la estructura actual del AppBar

En `app/src/main/res/layout/activity_product.xml`, el primer hijo directo de `AppBarLayout` es `catalogToolbar` y no tiene `app:layout_scrollFlags`. Después aparece `catalogCollapsibleHeader`, que sí tiene `scroll|exitUntilCollapsed|snap`.

`AppBarLayout` calcula el rango de desplazamiento de sus hijos en orden y deja de acumularlo al encontrar el primer hijo sin `SCROLL_FLAG_SCROLL`. Por eso los flags del hero que viene después no hacen el trabajo esperado: el contenido anterior bloquea el rango de colapso. La captura coincide con este comportamiento.

**Corrección requerida:** reestructurar la cabecera para que el toolbar superior quede fijado mediante un `CollapsingToolbarLayout`/`layout_collapseMode="pin"` o una estructura equivalente probada, y que el bloque de título + hero sea la parte que colapsa. El buscador y categorías deben permanecer fijados. No agregar una animación decorativa de alpha en cada scroll como sustituto del comportamiento del AppBar.

### B. La ola se dimensiona al 42 % de la pantalla incluso en reposo

En `ProductActivity.onCreate`, `catalogLiquidWave` cambia su altura a aproximadamente el `42 %` de la altura de pantalla. `LiquidWaveView.showBottomStrip()` cambia el nivel de dibujo, pero no reduce la altura del `View`; por tanto, el área de la ola sigue siendo grande aunque no esté en overscroll.

**Corrección requerida:** quitar el cambio de `layoutParams.height` proporcional a la pantalla y mantener una vista fija pequeña para la franja inferior. Si se conserva el indicador al llegar al final, cambiar solo el nivel dibujado dentro de esa franja. La lista debe seguir reservando espacio inferior suficiente para que la ola no tape tarjetas.

### C. La paginación se colocó después de la lista, en el pie del contenido

En `activity_product.xml`, `catalogPagination` está después del `FrameLayout` que contiene el `RecyclerView`. Por eso se dibuja debajo de la lista, junto al borde inferior, tal como aparece en la captura.

**Corrección requerida:** mover los controles a la misma fila visual que el selector de categorías (o inmediatamente junto a esa fila), manteniéndolos fuera del área que se desplaza. Usar controles compactos de primera página, anterior, número actual, siguiente y última página, por ejemplo `|<  <  1/5  >  >|`. No abrir un selector de página. Ocultarlos si solo existe una página; deshabilitar primera/anterior y siguiente/última en los extremos. Mantener el tamaño táctil accesible aunque los iconos sean visualmente pequeños.

### D. Los controles de cantidad se muestran para piezas que no deben tener cantidad

En `BuildPcActivity.renderSelectedProduct`, `layoutBuildQuantity` se hace visible para cualquier producto que no sea RAM/almacenamiento múltiple. Así también aparece al seleccionar placa, procesador, GPU, cooler, PSU o gabinete.

Además, `changeQuantity()` permite hasta dos unidades para cualquier paso no múltiple. Esto concuerda con la captura: una placa cuesta S/ 459, aparece con cantidad `2` y el total es S/ 918.

**Corrección requerida:** ocultar/eliminar el control legado de `layoutBuildQuantity` en los pasos de pieza única y no permitir cantidad 2 para motherboard, CPU, GPU, cooler, PSU o gabinete. RAM y almacenamiento deben usar exclusivamente el flujo de unidades dobles que ya existe (`layoutBuildMultiCards`/selecciones), con cantidad y total derivados de esas unidades. Una placa debe sumar exactamente su precio unitario.

### E. Un error de una pieza puede apagar todo el visor

`PcStageView.handleEvent()` trata cualquier evento JS de tipo `error` llamando a `fail()`. `fail()` oculta el WebView completo y muestra el drawable de respaldo. En `stage.js`, errores de carga de un fantasma o componente también emiten ese mismo tipo de evento.

Por lo tanto, un fallo no fatal de una pieza puede ocultar la escena base completa. El resultado depende del tipo de error ocurrido durante el montaje, no solo de que WebGL o el gabinete base hayan fallado.

**Corrección requerida:** separar errores fatales de inicialización (WebGL, manifiesto, gabinete base) de errores recuperables de componentes/variantes. Un error recuperable no debe ocultar `PcStageView`; conservar el gabinete, mostrar una pieza de respaldo del slot cuando exista y dar feedback localizado. Registrar el error con slot y ruta sin convertirlo en un cierre global del visor.

### F. No hay imagen de respaldo visible mientras el visor carga

`PcStageView.showLoading()` oculta `fallback` inmediatamente. La pantalla depende entonces del WebView/loader para mostrar algo. En `BuildPcActivity`, además, el overlay animado se oculta por un timeout fijo de 3500 ms aunque `onSceneReady` no haya llegado.

**Corrección requerida:** mostrar desde el primer frame una imagen local estática de gabinete (por ejemplo, el recurso `R.drawable.clay_gabinete`, que ya es el respaldo configurado) detrás del WebView y conservarla hasta que el WebView confirme el primer frame renderizado. Si el primer frame falla, mantener la imagen y presentar una acción clara de reintento. El timeout no debe fingir que el visor está listo ni quitar la única señal de carga.

### G. Trabajo pesado concurrente al abrir o seleccionar en el armador

En `BuildPcActivity.onCreate`, se encolan `configureAssembler()`, `setGhostSlots(requiredGhostSlots)` y `setCase(null)`. `startAssembler()` ya carga el gabinete predeterminado del manifiesto; volver a llamar `setCase(null)` puede clonar y reemplazar el gabinete de nuevo durante la inicialización, además de volver a sincronizar fantasmas. Revisar y eliminar ese trabajo redundante si se confirma que el `startAssembler()` ya instala el gabinete requerido.

`setGhostSlots` inicia la carga de hasta cinco modelos guía (`placa`, `cpu`, `ram`, `ssd`, `psu`). `showGhost()` crea `EdgesGeometry` por cada mesh del modelo. Esta geometría y los materiales transparentes se preparan en el contexto JS/WebGL; generar muchos contornos en paralelo puede causar pausas y sobrecarga de dibujo en teléfonos modestos.

`stage.js` también mantiene `requestAnimationFrame` activo mientras `modelMixer` exista o `modelMotion.length > 0`. En el modo armador, `startAssembler()` inicia el mixer si el gabinete incluye clips y el movimiento del sistema está habilitado. Un loop continuo puede elevar consumo y temperatura aunque el usuario no esté interactuando.

**Corrección requerida:** medir con perfiles y probar primero un modo de armador estático con una sola pieza base, sin cinco fantasmas ni contornos ni mixer. Reintroducir solo lo que se demuestre fluido. Priorizar render bajo demanda; el bucle debe continuar únicamente durante una transición real, una animación activa necesaria o una interacción, y detenerse en reposo/pausa. No quitar el seguimiento táctil de cámara.

### H. Trabajo de clasificación/compatibilidad ejecutado en el hilo de UI

`BuildPcActivity.renderStage()` clasifica de nuevo todos los productos con `PcCompatibilityBrain.slotForProduct()` y luego aplica compatibilidad antes de reconstruir el `Spinner`. Las funciones de normalización y regex se ejecutan sincrónicamente. Al seleccionar placa o CPU se vuelve a llamar `renderStage()`.

Si el catálogo remoto ya es mucho mayor que el JSON de ejemplo, esta ruta también puede bloquear la interfaz. Es una causa plausible distinta del render 3D y debe medirse por separado.

**Corrección requerida:** no volver a inferir categoría/perfil cada vez que cambia el paso. Precalcular o cachear slot y perfil por producto cuando llega la lista; evitar compilar el mismo conjunto de regex en cada evaluación. Mantener el trabajo pesado fuera del hilo principal y actualizar la UI solo al terminar. No modificar el contrato ni el cliente Volley para esta optimización.

### I. La opción de pantalla completa sigue en layout y Kotlin

`activity_build_pc.xml` contiene `btnBuildFullscreen` y `btnExitBuildFullscreen`; `BuildPcActivity` registra listeners y conserva `enterBuildFullscreen()`/`exitBuildFullscreen()`.

**Corrección requerida:** eliminar ambos controles y sus listeners/métodos asociados. El armador debe permanecer en una sola pantalla normal, con el visor a una altura estable y el resto de los controles desplazables. No esconder el paso, controles o total detrás de un modo alterno.

## 4. Orden de trabajo solicitado a la IA que implemente

Seguir este orden; no empezar con rediseños generales:

1. **Corregir primero los estados/errores funcionales:**
   - El control de cantidad solo puede aplicar donde el producto realmente admite unidades múltiples.
   - Verificar que placa, CPU y cooler se clasifiquen en el paso esperado con los datos actuales de API.
   - Separar errores fatales del visor de fallos recuperables de una pieza.
   - Mostrar el respaldo estático inmediatamente y dejar de ocultar el loader por un timeout que no confirma `sceneReady`.
2. **Arreglar la navegación del catálogo:**
   - Reestructurar `AppBarLayout` para que el hero colapse de verdad y toolbar/buscador/categorías permanezcan disponibles.
   - Mover la paginación junto al filtro de categorías con controles primera/anterior/número/siguiente/última.
   - Reducir la vista de ola a una franja fija; no cambiar su altura al porcentaje de pantalla.
3. **Eliminar la opción de pantalla completa** por completo del armador.
4. **Perfilar y simplificar el visor 3D:**
   - Medir tiempo de carga/parseo de GLB, tiempo de `renderStage`, número de draw calls/triángulos si es posible, FPS y pausas del hilo principal.
   - Comparar en el mismo teléfono: gabinete solo; gabinete + una pieza; fantasmas; sombras; mixer/animación. Rehabilitar los elementos individualmente para identificar cuál provoca la regresión.
   - Retirar el `setCase(null)` inicial si es redundante.
   - Evitar generar simultáneamente geometrías de contorno para todos los fantasmas.
   - Usar render bajo demanda cuando la escena esté quieta.
5. **No avanzar al pulido visual general** hasta que selección, visor, filtro/paginación y navegación pasen los criterios de aceptación.

## 5. Criterios de aceptación verificables

### Catálogo

- Al desplazarse hacia abajo, desaparecen completamente título, subtítulo y hero; permanecen toolbar, búsqueda y categorías.
- La franja inferior no ocupa una porción grande de la pantalla y no tapa las tarjetas.
- Los controles de página están junto a categorías, muestran la página actual y permiten primera/anterior/siguiente/última.
- En una búsqueda/categoría con una sola página, los controles se ocultan.
- Probar 0, 1, 12, 13, 24 y más de 24 resultados; probar también la última página parcial y cambiar de filtro mientras se está en una página posterior.

### Armador

- Seleccionar una motherboard de S/ 459 muestra total S/ 459 con cantidad uno; no aparece “Almacenamiento (1–2)” en ese paso.
- CPU, GPU, refrigeración, PSU y gabinete no admiten ni muestran cantidad 2.
- RAM y almacenamiento conservan su propio flujo de selección múltiple y el total coincide con sus unidades seleccionadas.
- Hay una imagen de gabinete visible durante la carga en frío. Si falla un modelo de pieza, el gabinete/visor principal no desaparece.
- El toque de selección responde sin congelar el hilo de UI; la pieza aparece en el slot correspondiente o se comunica un error recuperable.
- Rotación táctil funciona y la escena deja de consumir frames continuamente cuando queda quieta, salvo que haya una animación intencional activa.
- No existe botón de pantalla completa ni modo de salida de pantalla completa.

### Validación en dispositivos

- Instalar un APK debug en el teléfono de las capturas y repetir un caso frío (forzar cierre antes de abrir) y otro caliente (volver a un paso ya cargado).
- Guardar Logcat de `PcStageView`, errores GL/WebView y ANR; medir el tiempo entre selección y actualización de UI/primer frame.
- Revisar en un teléfono de gama baja o de rendimiento equivalente. No aceptar como prueba solo que compile o que funcione en emulador.
- Repetir con animaciones del sistema activadas y desactivadas.

## 6. Restricciones del proyecto

- No modificar `ApiConfig.kt`, la URL/contrato API, Volley ni la validación de nulos de `Product.kt`.
- No introducir productos de prueba en la interfaz ni reemplazar la respuesta del catálogo por JSON duro.
- No cambiar los flujos de pedidos, panel de cliente o administrador: están fuera del alcance de este bloqueo.
- Mantener los modelos y texturas locales; no agregar CDN ni dependencias de assets de red para el visor.
- Respetar `docs/design-system/MASTER.md` y `.github/skills/emil-android/`: scroll y paginación frecuentes no llevan animaciones decorativas; las animaciones de escena deben detenerse cuando corresponda y respetar movimiento reducido.
