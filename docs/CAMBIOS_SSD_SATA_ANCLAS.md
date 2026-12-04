# Ajuste de montaje SSD SATA

## Problema

Las variantes SATA del slot `ssd` heredaban la orientacion y el desplazamiento de la unidad NVMe, y usaban las anclas M.2. Esto colocaba los discos de 2.5 pulgadas en una zona incorrecta, especialmente en `gamer_vidrio`.

## Causa raiz

`setStorageVariants` usaba `slotPosition('ssd', anchorIndex)` para todas las unidades. Aunque `anchors.json` ya contiene anclas SATA dedicadas, las variantes SATA del slot `ssd` no consultaban esos nombres.

## Archivos y simbolos

- `app/src/main/assets/3d/parts_manifest.json`: `slots.ssd.variants.sata` y `slots.ssd.variants.ssd_sata`.
- `app/src/main/assets/3d/parts/anchors.json`: `slot_ssd_sata`, `slot_ssd_sata_2` y perfiles de gabinete.
- `app/src/main/assets/3d/stage/stage.js`: `namedAnchorPosition` y `setStorageVariants`.
- `validate_parts_manifest.js`: `validateProfileBounds`.

## Cambios realizados

- Las variantes SATA de `slots.ssd` usan rotacion `[1.5707963268, 1.5707963268, 0]`, offset `[0, 0, 0]` y escala `[1, 1, 1]`.
- En el perfil `gamer_vidrio`, la rotacion se anula con `[0, 0, 0]`; todos los perfiles SATA tienen offset `[0, 0, 0]`.
- Se fijaron las anclas SATA para `default`, `negro` y `gamer_vidrio_v2` en `[0.12, y, -0.1117]`, con `y` igual a `0.2986` y `0.1686`. Para `gamer_vidrio` son `[-0.076, 0.140, 0.040]` y `[0.044, 0.140, 0.040]`.
- `setStorageVariants` intenta primero la posicion del ancla SATA nombrada y conserva `slotPosition` como fallback.
- El validador ahora comprueba `sata` y `ssd_sata` contra las mismas anclas dedicadas que usa el escenario.

## Cajas finales

Las cajas siguientes son las de `ssd_sata.glb` ya rotado y trasladado. Las dos variantes, `sata` y `ssd_sata`, comparten los mismos resultados.

| Gabinete | Ancla | Min (m) | Max (m) |
|---|---|---|---|
| `default` | `slot_ssd_sata` | `[0.0825, 0.2451, -0.1155]` | `[0.1575, 0.3549, -0.1061]` |
| `default` | `slot_ssd_sata_2` | `[0.0825, 0.1151, -0.1155]` | `[0.1575, 0.2249, -0.1061]` |
| `negro` | `slot_ssd_sata` | `[0.0825, 0.2451, -0.1155]` | `[0.1575, 0.3549, -0.1061]` |
| `negro` | `slot_ssd_sata_2` | `[0.0825, 0.1151, -0.1155]` | `[0.1575, 0.2249, -0.1061]` |
| `gamer_vidrio` | `slot_ssd_sata` | `[-0.1295, 0.1362, 0.0025]` | `[-0.0197, 0.1456, 0.0775]` |
| `gamer_vidrio` | `slot_ssd_sata_2` | `[-0.0095, 0.1362, 0.0025]` | `[0.1003, 0.1456, 0.0775]` |
| `gamer_vidrio_v2` | `slot_ssd_sata` | `[0.0825, 0.2451, -0.1155]` | `[0.1575, 0.3549, -0.1061]` |
| `gamer_vidrio_v2` | `slot_ssd_sata_2` | `[0.0825, 0.1151, -0.1155]` | `[0.1575, 0.2249, -0.1061]` |

## Como probar

1. Ejecutar `node validate_parts_manifest.js`; debe terminar con `Manifest valido` y cero errores y warnings.
2. Ejecutar `node --check app/src/main/assets/3d/stage/stage.js` y `node --check validate_parts_manifest.js`.
3. En el visor con `mode=assembler`, cargar ambas variantes SATA y revisar `negro`, `gamer_vidrio` y `gamer_vidrio_v2`. Confirmar que aparecen en las dos bahias previstas.

## Riesgos

- Las anclas virtuales son coordenadas locales del gabinete; si cambia la geometria de un gabinete, deben revalidarse las cajas y la visibilidad.
- Si se agregan mas claves de variante SATA a `slots.ssd`, deben incluirse en la seleccion de anclas SATA de `stage.js` y del validador.
- La validacion de cajas confirma que las unidades quedan dentro del volumen del gabinete, pero no sustituye la revision visual de posibles oclusiones.
