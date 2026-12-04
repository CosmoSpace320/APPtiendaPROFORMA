# Reemplazo de AIO 240 y 360 mm

## Problema

Los modelos del catálogo debían reemplazarse por los GLB de refrigeración líquida proporcionados, conservando el montaje por ancla y evitando que salgan de los gabinetes.

## Causa raíz

Los nuevos GLB tienen dimensiones y jerarquía distintas a los modelos anteriores. Con los perfiles existentes, el AIO 240 superaba por 2 mm el margen del gabinete `gamer_vidrio`.

## Archivo y símbolo

- `app/src/main/assets/3d/parts/cooler_liquida.glb`: modelo AIO 240 mm.
- `app/src/main/assets/3d/parts/cooler_liquida_360.glb`: modelo AIO 360 mm.
- `app/src/main/assets/3d/parts_manifest.json`: `slots.cooler.variants.liquida`, `liquid`, `aio`, `liquida_360` y `aio_360`.

## Cambio realizado

Se sustituyeron los dos GLB con los archivos indicados. Para el AIO 240 se ajustó la escala X de `gamer_vidrio` de `0.95` a `0.92` en sus tres aliases. Los demás perfiles se conservaron.

Tras confirmarlo, se optimizaron para móvil con `optimizeGlbBuffer` (`weld`, `dedup`, `prune`). Esta operación no reubica piezas; el validador confirmó que las cajas de montaje se mantienen. El AIO 240 pasó de 208.212 a 172.156 bytes (−17,32 %), con 6.119 → 4.584 vértices y 8.532 triángulos sin cambio. El AIO 360 pasó de 248.716 a 205.336 bytes (−17,44 %), con 7.348 → 5.508 vértices y 10.162 triángulos sin cambio.

## Cajas finales validadas

Todas las medidas están en metros; el validador exige 5 mm de margen a las paredes.

| Modelo | Gabinete | Caja final min (X,Y,Z) | Caja final max (X,Y,Z) | Techo | Pared trasera |
|---|---|---|---|---:|---:|
| AIO 240 | default | (-0.156, 0.290, -0.110) | (0.138, 0.423, -0.002) | 0.032 | 0.025 |
| AIO 240 | negro | (-0.156, 0.290, -0.110) | (0.138, 0.423, -0.002) | 0.032 | 0.025 |
| AIO 240 | gamer_vidrio | (-0.129, 0.273, -0.102) | (0.141, 0.392, -0.030) | 0.050 | 0.018 |
| AIO 240 | gamer_vidrio_v2 | (-0.156, 0.290, -0.110) | (0.138, 0.423, -0.002) | 0.033 | 0.025 |
| AIO 360 | default | (-0.195, 0.294, -0.109) | (0.168, 0.411, -0.007) | 0.044 | 0.026 |
| AIO 360 | negro | (-0.195, 0.294, -0.109) | (0.168, 0.411, -0.007) | 0.044 | 0.026 |
| AIO 360 | gamer_vidrio | (-0.135, 0.274, -0.102) | (0.113, 0.391, -0.030) | 0.050 | 0.018 |
| AIO 360 | gamer_vidrio_v2 | (-0.195, 0.294, -0.109) | (0.168, 0.411, -0.007) | 0.045 | 0.026 |

## Cómo probarlo

Ejecutar `node validate_parts_manifest.js` y `.\gradlew.bat assembleDebug`. Para comprobar intersecciones visuales con RAM, CPU, ventiladores y puerta, abrir el Armador con `?debug=1` y revisar `negro`, `gamer_vidrio` y `gamer_vidrio_v2`.

## Riesgos

El validador comprueba las cajas envolventes respecto al gabinete, no intersecciones entre superficies internas. No se pudo hacer la inspección visual en esta sesión porque no hay `adb` ni emulador Android disponible; por tanto, el ajuste garantiza el margen de caja validado, pero no permite afirmar ausencia de todo clipping entre mallas. En `gamer_vidrio`, el perfil existente reduce la escala del AIO 360 para que quepa en el gabinete angosto.
