---
applyTo: "app/src/main/assets/3d/**"
---
# Visor 3D (three.js en WebView)

- Los `.glb` no se editan manualmente. Se pueden regenerar proceduralmente con `modelos3D/tacnalaptop-kit-animaciones-studio/tools/tacna_glbkit.py` desde un script versionado en `modelos3D/`; no parchear bytes ni mallas exportadas a mano.
- Tras regenerar modelos, validar cabecera, geometría, dimensiones y colocación con el generador y `node validate_parts_manifest.js`.
- Todo ajuste de colocación va en `app/src/main/assets/3d/parts_manifest.json` (offset, rotation, scale, `caseProfiles`) o en `stage.js`.
- Convención de modelos: +Y arriba, +Z hacia el frente. La placa madre es un plano XY pegado a la pared trasera del gabinete (−Z) y mira hacia +Z.
- Las anclas son nodos `slot_*` dentro de cada gabinete (`slot_mobo`, `slot_cpu`, `slot_cooler`, `slot_ram_1..4`, `slot_gpu`, `slot_psu`, `slot_ssd`).
- Gabinetes: `default` (esqueleto translúcido, solo placeholder), `negro`, `gamer_vidrio`, `gamer_vidrio_v2`. `gamer_vidrio` es más angosto (0.30 m) y tiene anclas distintas a los demás.
- La RAM debe quedar de pie (perpendicular a la placa). La GPU tiene su eje largo a lo largo de X.
- Ninguna pieza puede quedar fuera del gabinete ni cruzar puerta, ventiladores frontales o pared trasera.
- Tras cualquier cambio de datos 3D ejecuta `node validate_parts_manifest.js` y reporta el resultado.
- Para detalles y medidas, usa la skill `tacnalaptop-colocacion-3d`.
- UI HTML del visor: solo `transform` y `opacity` para animar, nunca `transition: all`, respetar `prefers-reduced-motion`.
