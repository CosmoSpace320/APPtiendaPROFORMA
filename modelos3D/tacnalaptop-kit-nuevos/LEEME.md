# TacnaLaptop – paquete de 6 modelos nuevos

Copiar el contenido de esta carpeta dentro de `modelos3D/tacnalaptop-kit-clay/` (y a `app/src/main/` donde corresponda).

| .glb | PNG respaldo | Estilo |
|---|---|---|
| assets/3d/parts/ssd_sata.glb | res/drawable-nodpi/clay_ssd_sata.png | Clay mate |
| assets/3d/extras/nucleo_carga.glb | model_nucleo_carga.png | High-Tech Dark Glass |
| assets/3d/extras/flota_hardware.glb | model_flota_hardware.png | High-Tech Dark Glass |
| assets/3d/extras/caja_pedido.glb | model_caja_pedido.png | High-Tech Isométrico |
| assets/3d/extras/consola_admin.glb | model_consola_admin.png | High-Tech Isométrico |
| assets/3d/extras/router_senal.glb | model_router_senal.png | High-Tech Dark Glass |

## Nodos animables (three.js)
- nucleo_carga: `ring_outer`, `ring_inner` (girar en Y local; sus padres `*_tilt` fijan la inclinación), `core`, `shell`
- flota_hardware: `floating_items` (levitar), `fan_left`, `fan_right` (girar en Y), `orbit_rings`, `ring_tilt_spin`, `particles`, `lid`, `layers`
- caja_pedido: `beacon`, `beacon_ring`, `beam`, `seal`, `contents`
- consola_admin: `shield_group`/`shield` (girar en Y), `halo_ring`, `nodes`, `hologram_beam`
- router_senal: `waves` > `wave_1..3` (pulso de escala/opacidad), `antenna_left`, `antenna_right`

## Notas
- Materiales emisivos usan `KHR_materials_emissive_strength` (GLTFLoader de three.js r150+).
- `ssd_sata`: escala real (100 x 69.8 x 7 mm), origen en el centro de la carcasa, etiqueta hacia +Y, conector hacia +X.
  Si tu `ssd.glb` usa otra escala/pivote, cambia `SSD_K` en `tools/build_nuevos.py` y vuelve a ejecutar.
- Regenerar todo: `python tools/build_nuevos.py <carpeta_salida>` (requiere numpy y Pillow).
- `tools/patch_parts_manifest.py` agrega la variante `sata` al slot `ssd` (sin probar con tu manifest real).
