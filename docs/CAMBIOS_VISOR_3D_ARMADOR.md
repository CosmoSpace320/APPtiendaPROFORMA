# Correcciones del visor 3D y armador

## Problema

El armador podía conservar una pieza anterior al cambiar variantes rápidamente, asignar una GPU de dos ventiladores como modelo 3fan, y montar almacenamiento secundario en posiciones aproximadas que no correspondían a sus ranuras. El cambio de gabinete también intentaba volver a montar nodos del propio gabinete como si fueran componentes.

## Causa raíz

- Las cargas asíncronas por ranura podían terminar fuera de orden y una pieza anterior podía permanecer instalada.
- Las reglas de GPU daban prioridad a patrones 3fan frente a descriptores de modelos compactos.
- Faltaban anclas independientes para el segundo NVMe y el segundo SSD SATA.
- Los offsets de GPU, RAM y SATA no estaban alineados con las dimensiones y los backplates de los modelos.
- Los nodos GLTF del gabinete marcados con `slot="case"` se incluían al reubicar componentes durante un cambio de gabinete.

## Archivos y símbolos

- [`stage.js`](../app/src/main/assets/3d/stage/stage.js): `gltfCache`, `slotLoadSeq`, `setPart`, `setRamVariants`, `setStorageVariants`, `setCase`.
- [`parts_manifest.json`](../app/src/main/assets/3d/parts_manifest.json): variantes y transformaciones de GPU, anclas de SSD y montaje SATA.
- [`anchors.json`](../app/src/main/assets/3d/parts/anchors.json): posiciones virtuales para NVMe 2 y los dos SATA en cada gabinete.
- [`pc_compatibility_rules.json`](../app/src/main/assets/data/pc_compatibility_rules.json): prioridad de variantes 2fan/3fan.
- [`BuildPcActivity.kt`](../app/src/main/java/com/example/tacnalaptop_servicios_web/BuildPcActivity.kt): `variantFor`.

## Cambios realizados

- Se conserva la caché GLTF por URL y la clonación de escena. `slotLoadSeq` invalida respuestas antiguas por ranura; `setPart` retira la malla anterior antes de esperar la nueva carga.
- La clasificación 2fan precede a 3fan en Kotlin y en las reglas: `RX 7600`, `Gaming OC`, `3X` y `Triple` usan `gpu.glb`; `Dual`, `Ventus 2X`, `2X` y `Mini` usan `gpu_compacta.glb`.
- Se ajustó la profundidad de GPU por gabinete manteniendo la orientación de ventiladores hacia +Z.
- La segunda RAM usa el ancla DIMM 3; la primera conserva DIMM 1.
- Se añadieron `slot_ssd_2` y `slot_ssd_sata_2`. Los NVMe ocupan sus dos anclas M.2; los SATA quedan apilados con 0.085 m de separación vertical y al ras del plano trasero.
- `setCase` prepara el perfil antes de reubicar piezas y excluye nodos `slot="case"` de la lista de componentes.

## Cajas finales verificadas

Coordenadas en metros, como `min → max`. Se calcularon con las transformaciones y anclas de los GLB. Los límites interiores de gabinete usados por el validador son:

| Gabinete | Caja del gabinete |
|---|---|
| `default` / `negro` | `(-0.200, 0.000, -0.135) → (0.200, 0.455, 0.141)` |
| `gamer_vidrio` | `(-0.150, 0.000, -0.120) → (0.150, 0.442, 0.120)` |
| `gamer_vidrio_v2` | `(-0.200, 0.000, -0.135) → (0.200, 0.456, 0.140)` |

| Pieza / ancla | `default` | `negro` / `gamer_vidrio_v2` | `gamer_vidrio` |
|---|---|---|---|
| GPU 3fan | `(-0.105, 0.152, -0.106) → (0.155, 0.228, -0.019)` | `(-0.105, 0.153, -0.106) → (0.155, 0.228, -0.019)` | `(-0.127, 0.142, -0.102) → (0.067, 0.218, -0.015)` |
| GPU 2fan | `(-0.033, 0.152, -0.106) → (0.153, 0.228, -0.019)` | `(-0.033, 0.153, -0.106) → (0.152, 0.228, -0.019)` | `(-0.123, 0.142, -0.102) → (0.063, 0.218, -0.015)` |
| Cooler líquido | `(-0.140, 0.302, -0.092) → (0.093, 0.429, 0.046)` | `(-0.140, 0.302, -0.092) → (0.093, 0.429, 0.046)` | `(-0.130, 0.302, -0.090) → (0.103, 0.429, 0.048)` |
| RAM DIMM 1 | `(0.006, 0.250, -0.096) → (0.014, 0.365, -0.066)` | `(0.006, 0.250, -0.096) → (0.014, 0.365, -0.066)` | `(0.006, 0.255, -0.094) → (0.014, 0.370, -0.064)` |
| RAM DIMM 3 | `(0.036, 0.250, -0.096) → (0.044, 0.365, -0.066)` | `(0.036, 0.250, -0.096) → (0.044, 0.365, -0.066)` | `(0.026, 0.255, -0.094) → (0.034, 0.370, -0.064)` |
| NVMe 1 (`slot_ssd`) | `(-0.105, 0.229, -0.099) → (-0.035, 0.251, -0.094)` | `(-0.105, 0.229, -0.098) → (-0.035, 0.251, -0.093)` | `(-0.105, 0.229, -0.100) → (-0.035, 0.251, -0.095)` |
| NVMe 2 (`slot_ssd_2`) | `(-0.075, 0.128, -0.099) → (-0.005, 0.150, -0.094)` | `(-0.075, 0.128, -0.099) → (-0.005, 0.150, -0.094)` | `(-0.055, 0.126, -0.095) → (0.015, 0.148, -0.090)` |
| SATA 1 (`slot_ssd_sata`) | `(0.084, 0.230, -0.114) → (0.161, 0.280, -0.109)` | `(0.084, 0.230, -0.114) → (0.161, 0.280, -0.109)` | `(0.070, 0.231, -0.110) → (0.144, 0.279, -0.105)` |
| SATA 2 (`slot_ssd_sata_2`) | `(0.084, 0.145, -0.114) → (0.161, 0.195, -0.109)` | `(0.084, 0.145, -0.114) → (0.161, 0.195, -0.109)` | `(0.070, 0.146, -0.110) → (0.144, 0.194, -0.105)` |

El cooler queda bajo el techo interno en los tres gabinetes y comparte el centro X/Y del ancla CPU. Las cajas cumplen el margen de 5 mm comprobado por el validador; no se modificaron los GLB.

## Cómo probar

1. Ejecutar `node --check app/src/main/assets/3d/stage/stage.js`.
2. Ejecutar `node validate_parts_manifest.js` y confirmar 0 errores.
3. Ejecutar `.\gradlew.bat assembleDebug`.
4. En el visor con `?debug=1`, alternar GPU 3fan/2fan rápidamente; comprobar que solo queda la variante final.
5. Montar dos RAM, dos NVMe y dos SATA; cambiar entre `negro`, `gamer_vidrio` y `gamer_vidrio_v2`, comprobando que no aparezcan errores de ancla y que el radiador quede dentro del techo.

## Verificación realizada

- `node validate_parts_manifest.js`: 26 referencias, 0 errores y 0 warnings.
- Prueba en navegador: el cambio rápido GPU 3fan → 2fan terminó montando solo `gpu_compacta.glb`; el montaje y cambio de los tres gabinetes no produjo errores `partError`.

## Riesgos

- El segundo NVMe ocupa una posición virtual inferior en la placa; un cambio futuro de geometría de placa requiere volver a revisar esa ancla.
- El gabinete `gamer_vidrio` tiene menos espacio lateral que los otros; no reducir sus márgenes ni cambiar sus perfiles de GPU, cooler o SATA sin repetir la validación por gabinete.
