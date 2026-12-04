# Configuración de GPU, NVMe y coolers

## Problema y causa raíz

Los GLB actualizados tienen origen centrado, pero el manifest conservaba offsets de las geometrías anteriores. Además, el segundo NVMe estaba anclado por debajo de la placa; la selección de cooler no diferenciaba AIO de 360 mm, cooler stock incluido ni procesadores OEM/Tray.

## Archivos y cambios

- [`anchors.json`](../app/src/main/assets/3d/parts/anchors.json): sube `slot_ssd_2` a Y=0.175 y aplica las posiciones solicitadas para los gabinetes y perfiles.
- [`parts_manifest.json`](../app/src/main/assets/3d/parts_manifest.json): configura las nuevas GPU centradas y registra los offsets de cooler stock y AIO 360. El perfil estrecho `gamer_vidrio` reduce solo el eje X del AIO 360 a 0.75 para respetar el margen de la caja; el resto de perfiles conserva 0.82.
- [`pc_compatibility_rules.json`](../app/src/main/assets/data/pc_compatibility_rules.json): clasifica AIO 360, ML360, LS720, H150 y cualquier producto cuyo nombre indique 360 mm.
- [`BuildPcActivity.kt`](../app/src/main/java/com/example/tacnalaptop_servicios_web/BuildPcActivity.kt): resuelve la variante líquida 360; restaura cooler explícito al reintentar y muestra stock de fábrica en el visor sin agregar producto/precio cuando el CPU no es OEM.
- [`PcCompatibilityBrain.kt`](../app/src/main/java/com/example/tacnalaptop_servicios_web/PcCompatibilityBrain.kt): detecta procesadores OEM/Tray/sin cooler y emite una advertencia requerida si no se seleccionó un cooler explícito.
- [`validate_parts_manifest.js`](../validate_parts_manifest.js): valida los perfiles 360 y sus reglas de variantes.

## Cajas comprobadas

`node validate_parts_manifest.js` verifica 34 referencias en los cuatro gabinetes y termina con **0 errores y 0 warnings**. La holgura mínima del AIO 360 en `gamer_vidrio` es de 10 mm al techo y 29 mm respecto a la pared trasera −Z. GPU, cooler stock y NVMe quedan dentro de sus márgenes.

## Cómo probarlo

```powershell
node validate_parts_manifest.js
.\gradlew.bat assembleDebug
```

En la app, probar ML360/LS720/H150, seleccionar y quitar un cooler explícito, seleccionar CPUs tray/OEM y en caja, reintentar el visor, y montar dos unidades NVMe.

## Riesgos

- El AIO 360 se estrecha en X solo en el gabinete `gamer_vidrio`, el más angosto, para conservar el margen mínimo validado.
- La validación comprueba bounding boxes y reglas; no sustituye una inspección visual real de montaje del disipador sobre el CPU.
