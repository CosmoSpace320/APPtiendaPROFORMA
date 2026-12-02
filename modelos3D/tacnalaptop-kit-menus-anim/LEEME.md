# TacnaLaptop – kit menús + animaciones (tema Ice Liquid Glass)

Copiar `app/src/main/assets/3d/extras/*.glb` y `app/src/main/res/drawable-nodpi/icon_3d_*.png` sobre tu `app/src/main/`
(los 5 .glb reemplazan a los del kit anterior).

## Animaciones (clip único `ciclo_4s`, 4.0 s, LINEAR, bucle sin salto)
| .glb | Canales |
|---|---|
| nucleo_carga | `ring_outer` +360°, `ring_inner` −360°, `core` pulso de escala ±5 % |
| flota_hardware | `floating_items` levitación Y (±1.2 cm), `fan_left`/`fan_right` 2 vueltas, `ring_tilt_spin` 1 vuelta |
| caja_pedido | `beacon` levitación Y (±1 cm), `beacon_ring` 1 vuelta |
| consola_admin | `shield` 1 vuelta, `halo_ring` pulso de escala ±12 % |
| router_senal | `wave_1..3` escala ±14 % con desfase de 1/3 de ciclo |

three.js:
```js
const mixer = new THREE.AnimationMixer(gltf.scene);
mixer.clipAction(gltf.animations[0]).play();   // en el loop: mixer.update(clock.getDelta());
```
Más lento: `action.timeScale = 0.5`. Los clips cierran exactamente en el frame inicial (las rotaciones terminan en q = −q0, la misma orientación).

## Contraste sobre fondo claro
Metales (`ti_slate`, `ti_edge`) aclarados un tono y cristal (`glass_dark*`) más tintado/opaco para que se lean sobre #F1F5FB.
Con fondo claro conviene un `Environment`/luces más brillantes en three.js; con ACES y exposición ~1.0 los emisivos mantienen el color.

## Íconos (256×256, PNG transparente, sombra suave incluida)
icon_3d_catalogo · icon_3d_armar_pc · icon_3d_pedidos · icon_3d_admin · icon_3d_perfil

Regenerar: `python tools/build_menus_anim.py <salida>` (numpy + Pillow).
