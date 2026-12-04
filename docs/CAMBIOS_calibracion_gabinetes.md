# Propagacion de calibracion entre gabinetes

## Problema

Las transformaciones ajustadas manualmente en `gamer_vidrio` no se reflejaban en los otros perfiles de gabinete, obligando a calibrar las piezas desde cero.

## Causa raiz

El manifest guarda las transformaciones por variante dentro de `caseProfiles`. El calibrador puede guardar un perfil para un gabinete, pero no propaga automaticamente sus valores a los demas.

## Archivo y simbolo

- `app/src/main/assets/3d/parts_manifest.json`: `slots.*.variants.*.caseProfiles` y `camara_presets.general`.
- `app/src/main/assets/3d/parts/anchors.json`: anclas propias de cada gabinete; se conservaron.

## Cambio realizado

Se copiaron los valores efectivos de `offset`, `rotation` y `scale` de `gamer_vidrio` a los perfiles `default`, `negro` y `gamer_vidrio_v2` para 23 variantes. Se conservaron los archivos GLB y las anclas de cada gabinete.

El preset `camara_presets.general` ya estaba guardado y es global, por lo que se mantuvo sin cambios y sigue aplicandose a los cuatro gabinetes. No se crearon presets de camara independientes ni se ajustaron los presets de enfoque por pieza.

## Como probarlo

1. Abrir el calibrador y comprobar las variantes en `default`, `negro`, `gamer_vidrio` y `gamer_vidrio_v2`.
2. Ejecutar `node validate_parts_manifest.js` desde la raiz del proyecto.
3. Las transformaciones se compararon entre los cuatro perfiles: 92 verificaciones, sin diferencias.
4. En la vista del calibrador con cajas de diagnostico, seleccionar la GPU default en cada gabinete solido: `negro` y `gamer_vidrio_v2` informan `COLISION RAM / GPU / cooler`; `gamer_vidrio` informa `Dentro del gabinete`.

## Riesgos

- Las mismas transformaciones relativas pueden no ser ideales para gabinetes con anclas o dimensiones diferentes; se conservaron exactamente por solicitud.
- El validador informa 9 errores y 1 warning: faltan las anclas virtuales `slot_m2`, `slot_pcie_x16` y `slot_dimm_1..4`; el AIO 240 en `gamer_vidrio` excede 1 mm el margen del techo; las dos posiciones del SSD SATA exceden 1 mm el margen lateral; y la GPU genera un warning de dimension aproximada.
- El calibrador tambien marca solapamiento GPU/RAM/cooler en `negro` y `gamer_vidrio_v2`. Se preservaron esos valores exactos; no se modificaron para eliminar las alertas.
- Esos valores no se corrigieron para preservar la calibracion manual. La validacion de cajas tampoco sustituye una inspeccion visual de colisiones entre piezas.
