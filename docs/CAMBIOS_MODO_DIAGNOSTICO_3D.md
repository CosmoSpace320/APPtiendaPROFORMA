# Modo de diagnostico 3D

## Problema

Los errores JavaScript, fallos de carga de piezas y montajes del visor WebView no se podian revisar facilmente desde la pantalla Android del armador.

## Causa raiz

`PcStageView` no reenviaba la consola del WebView y `stage.js` no emitia errores JavaScript al puente Android. `BuildConfig` tampoco se generaba en el modulo, por lo que no era posible aplicar el modo solicitado usando `BuildConfig.DEBUG`.

## Archivos y simbolos

- `app/build.gradle.kts`: `android.buildFeatures`.
- `app/src/main/java/com/example/tacnalaptop_servicios_web/ui/showcase/PcStageView.kt`: `ensureWebView`, `openStage`, `handleEvent` y `StageBridge`.
- `app/src/main/assets/3d/stage/stage.js`: listeners de `error` y `unhandledrejection`.
- `app/src/main/java/com/example/tacnalaptop_servicios_web/BuildPcActivity.kt`: `setupDiagnosticPanel`, `appendDiagnostic` y `copyDiagnostics`.

## Cambios realizados

- Se habilito la generacion de `BuildConfig` sin agregar dependencias.
- En debug, `PcStageView` reenvia mensajes de consola con nivel, texto, archivo y linea, ademas de eventos `jsError`, `partError`, `partFallback` y `partMounted`.
- `stage.js` escucha errores globales y rechazos de promesas solo cuando Android envia `diagnostics=1`; los datos se envian mediante `emit('jsError', ...)`.
- `BuildPcActivity` activa la depuracion del contenido WebView solo en debug y muestra un panel superpuesto semitransparente.
- El historial reside en `DiagnosticsLog`, una lista estatica en memoria limitada a 300 grupos; sobrevive a recreaciones de la Activity y recargas del visor mientras el proceso siga activo.
- Las repeticiones consecutivas del mismo mensaje se agrupan en una entrada con su hora inicial `HH:mm:ss.SSS` y un contador `×N`. Los errores se resaltan en rojo.
- El panel inicia colapsado con una barra de una linea que prioriza el ultimo error (o el evento mas reciente si no hay errores). Al expandirlo, ofrece los filtros independientes "Solo errores" y "Solo partMounted", ambos desactivados inicialmente.
- "Copiar todo" ignora los filtros y copia todos los grupos del historial, con hora, contador, version de la app y nombre del gabinete elegido.
- El panel y el reenvio de eventos no cambian la seleccion, compatibilidad ni montaje de componentes.

## Como probar

1. Ejecutar `.\gradlew.bat compileDebugKotlin testDebugUnitTest`.
2. Ejecutar `node --check app/src/main/assets/3d/stage/stage.js`.
3. Abrir la pantalla BuildPcActivity en una compilacion debug y confirmar que aparece el panel.
4. En las herramientas WebView de depuracion, generar un mensaje de consola, un error JavaScript y un rechazo de promesa; comprobar su nivel, archivo/linea y color.
5. Montar componentes para comprobar que los eventos de montaje, fallback y error aparecen en la lista.
6. Confirmar que el historial agrupa repeticiones consecutivas, conserva como maximo 300 grupos y que los filtros no alteran lo copiado.
7. Colapsar/expandir el panel y comprobar que la barra colapsada prioriza el ultimo error; copiar todo y verificar hora, contador, version y gabinete.
8. Recrear la Activity o recargar el visor y confirmar que el historial se conserva mientras el proceso permanece activo.
9. Probar una compilacion release y confirmar que no aparece el panel ni se habilita la depuracion WebView.

## Verificacion realizada

- `.\gradlew.bat compileDebugKotlin testDebugUnitTest`: `BUILD SUCCESSFUL`.
- `.\gradlew.bat compileReleaseKotlin`: `BUILD SUCCESSFUL`; the existing `HeroAnimationView` deprecation warnings remain.
- `node --check app/src/main/assets/3d/stage/stage.js`: correcto.
- `git diff --check`: correcto.

## Riesgos

- La verificacion automatica no sustituye la comprobacion manual del panel en dispositivo ni la prueba de copiar/pegar.
- El historial es volatil: se pierde si Android termina el proceso de la aplicacion.
- Un mismo error puede aparecer tanto por `WebChromeClient` como por el evento global `jsError`; ambas fuentes se conservan para no perder mensajes.
- El contenido copiado puede incluir rutas locales de assets; la funcion solo esta disponible en builds debug.
