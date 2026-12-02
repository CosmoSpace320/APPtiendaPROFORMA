---
name: tacnalaptop-colocacion-3d
description: Usar al tocar la colocación de piezas 3D del Armador de PC de TACNALAPTOP (parts_manifest.json, anclas slot_*, stage.js placePart, gabinetes, RAM, GPU, PSU). Incluye medidas de los .glb, la convención de ejes y los errores conocidos.
---

# Colocación 3D de piezas en TACNALAPTOP

## Cuándo usar esta skill
Cualquier tarea sobre: `parts_manifest.json`, `pc_compatibility_rules.json` (sección `modelos_3d`), `stage.js` (`placePart`, `setCase`, `setRamVariants`), anclas `slot_*` o los `.glb` en `app/src/main/assets/3d/parts/`.

## Procedimiento
1. Ejecuta `node validate_parts_manifest.js` y guarda la salida como línea base.
2. Haz el cambio en datos (manifest/reglas) antes de tocar `stage.js`.
3. Vuelve a ejecutar el validador. Debe pasar.
4. Verifica visualmente con `?debug=1` (cajas de cada pieza y del interior del gabinete) en los 3 gabinetes sólidos.
5. Documenta en `docs/CAMBIOS_*.md` la caja final de cada pieza en cada gabinete.

## Convención
+Y arriba, +Z al frente. La placa madre es un plano XY contra la pared trasera (−Z). Los `.glb` no se editan.

## Medidas (obtenidas leyendo los .glb; reconfirmar con el validador)
| Elemento | Medida (m) |
|---|---|
| Gabinetes `default`, `negro`, `gamer_vidrio_v2` | x −0.20…0.20, y 0…0.455, z −0.135…0.138 (anclas idénticas entre sí) |
| Gabinete `gamer_vidrio` | x −0.15…0.15, y 0…0.442, z −0.12…0.12 (anclas distintas) |
| Puerta `negro` | desde x ≈ 0.146 |
| Ventiladores frontales `gamer_vidrio_v2` | x 0.168…0.193 |
| Ventiladores frontales `gamer_vidrio` | x 0.111…0.136 |
| Placa madre | x ±0.11, y ±0.12; PCB z 0…0.008; componentes hasta z 0.026; centro del socket CPU en (−0.03, +0.05) |
| RAM (`ram.glb`) | 0.008 × 0.115 × 0.03 (espesor X, largo Y, sobresale en Z) |
| GPU (`gpu.glb`) | 0.075 × 0.26 × 0.087; tras rotar −90° en Z su largo queda en X |
| GPU compacta (`gpu_compacta.glb`) | largo ≈ 0.185 |
| PSU (`psu.glb`) | x ±0.10, y 0…0.10, z 0…0.138 |

Anclas medidas (aprox.): en `default/negro/v2` placa (−0.04, 0.27, −0.108), CPU (−0.07, 0.32, −0.0955), RAM x 0.01…0.055 y=0.25 z=−0.098, GPU x=0.12, PSU (−0.05, 0.025, −0.108). En `gamer_vidrio` placa (−0.02, 0.25, ≈−0.104), CPU (−0.06, 0.32, −0.096), RAM y=0.32 z=−0.096, GPU z=−0.096, PSU (−0.03, 0.045, −0.02).

## Errores conocidos (no reintroducir)
1. RAM rotada [0, −π/2, 0] con escala [1,1,0.5]: queda plana y enterrada en el PCB. Debe ir sin rotación, de pie.
2. `gamer_vidrio`: RAM flota ≈6.5 cm sobre la placa, GPU sobresale ≈2 cm por la pared trasera, CPU desfasada (−0.01, +0.02) del socket.
3. GPU de 0.26 m invade puerta/ventiladores frontales en `negro` y `v2` (llega a x ≈ 0.19) y no cabe en `gamer_vidrio`.
4. `gpu_compacta.glb` no se usa: las reglas dicen "2fan"→compacta pero el manifest apunta a `gpu.glb`.
5. GPU hundida ≈8 mm en el PCB por offset Z = 0.
6. `stage.js` solo corrige la GPU para `gamer_vidrio`; los demás gabinetes no tienen ajuste propio.
7. La clave de reglas del gabinete es `gabinete`, no `case`.

## Reglas
- Una pieza nunca puede quedar fuera del bounding box del gabinete (margen 5 mm), ni cruzar puerta, ventiladores o pared trasera.
- La RAM no puede quedar dentro del volumen del PCB.
- Manifest y reglas JSON deben coincidir en las variantes de cada pieza.
