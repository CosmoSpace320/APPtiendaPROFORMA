# Integracion de modelos GPU delgados

## Problema

Las GPU del armador sobresalian demasiado en vertical dentro del gabinete. Se agregaron dos modelos generados mas delgados que los recursos actuales.

## Causa raiz

Los modelos anteriores tenian su eje largo local en Y y usaban una rotacion de 90 grados para alinearlo con X. Los modelos nuevos ya tienen el largo en X y el perfil delgado en Y. Reutilizar la rotacion anterior orientaba el largo en Z y dejaba las transformaciones desalineadas.

## Archivos y simbolos

- `modelos3D/modelos-reciengenerados/gpu.glb`: modelo completo nuevo, `0.255 x 0.052 x 0.105 m`.
- `modelos3D/modelos-reciengenerados/gpu_compacta.glb`: modelo compacto nuevo, `0.185 x 0.045 x 0.095 m`.
- `app/src/main/assets/3d/parts/gpu.glb`: recurso integrado para `default` y `3fan`.
- `app/src/main/assets/3d/parts/gpu_compacta.glb`: recurso integrado para `2fan`.
- `app/src/main/assets/3d/parts_manifest.json`: `slots.gpu.variants`.
- `validate_parts_manifest.js`: validacion de referencias y limites de gabinete.

## Cambios realizados

- Se reemplazaron los recursos de GPU de la app con los modelos generados. Los SHA-256 de origen y destino coinciden.
- Se conservaron los nombres de archivo para mantener intactas las reglas de variante y sus referencias `archivo`.
- Las transformaciones usan rotacion `[0, 0, 0]`; los dos modelos ya tienen su eje largo en X.
- En `gamer_vidrio`, la variante de 3 ventiladores usa escala `[0.75, 1, 1]` para conservar holgura lateral, ya que el eje X ahora es el largo.
- Se ajustaron los offsets Z para compensar que el origen de los modelos nuevos esta en el plano trasero del modelo.
- Los archivos `tacnalaptop-motion-pack.css` y `tacnalaptop-motion-pack.js` del directorio fuente no corresponden a piezas del armador y no se integraron.

## Cajas finales

Todas las medidas estan en metros y corresponden a las cajas transformadas dentro del gabinete.

| Gabinete | Variante | Min | Max |
|---|---|---|---|
| `default` | `3fan` | `[-0.1625, 0.2120, -0.0630]` | `[0.0925, 0.2640, 0.0420]` |
| `negro` | `3fan` | `[-0.1625, 0.2120, -0.0630]` | `[0.0925, 0.2640, 0.0420]` |
| `gamer_vidrio` | `3fan` | `[-0.1376, 0.1690, -0.0935]` | `[0.0536, 0.2210, 0.0115]` |
| `gamer_vidrio_v2` | `3fan` | `[-0.1625, 0.2120, -0.0630]` | `[0.0925, 0.2640, 0.0420]` |
| `default` | `2fan` | `[-0.1645, 0.2155, -0.0585]` | `[0.0205, 0.2605, 0.0365]` |
| `negro` | `2fan` | `[-0.1645, 0.2155, -0.0585]` | `[0.0205, 0.2605, 0.0365]` |
| `gamer_vidrio` | `2fan` | `[-0.1375, 0.1725, -0.0885]` | `[0.0475, 0.2175, 0.0065]` |
| `gamer_vidrio_v2` | `2fan` | `[-0.1645, 0.2155, -0.0585]` | `[0.0205, 0.2605, 0.0365]` |

## Como probar

1. Ejecutar `node validate_parts_manifest.js`; debe reportar cero errores y warnings.
2. Ejecutar `node --check app/src/main/assets/3d/stage/stage.js`.
3. Ejecutar `.\gradlew.bat :app:assembleDebug` para confirmar que los nuevos GLB quedan empaquetados.
4. En el armador, probar las variantes `3fan` y `2fan` en `default`, `negro`, `gamer_vidrio` y `gamer_vidrio_v2`; confirmar el eje largo horizontal y que no invadan la pared o el panel lateral.

## Riesgos

- La validacion automatica verifica limites del gabinete, no colisiones con cada componente ni la holgura real del slot PCIe.
- La vista previa local confirmo el montaje en el visor; la comprobacion final de ventiladores y backplate en un dispositivo Android fisico sigue siendo recomendable.
