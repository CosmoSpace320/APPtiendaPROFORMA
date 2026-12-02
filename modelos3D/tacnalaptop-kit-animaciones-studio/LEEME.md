# tacnalaptop-kit-animaciones-studio (tema Ice Liquid Glass)

## Contenido (`app/src/main/`)
| Ruta | Qué es |
|---|---|
| `res/drawable-nodpi/anim_*.webp` | 5 escenas hero animadas: Animated WebP con alpha, 540×540, 30 fps, 90 frames, bucle de 3.0 s |
| `res/raw/anim_*.gif` | El mismo bucle en GIF de respaldo, ya compuesto sobre `#F1F5FB` (el GIF no admite alpha suave) |
| `assets/3d/parts/cooler_liquida.glb`, `ram_rgb.glb`, `gabinete_negro.glb` | Variantes clay para el armador |
| `res/drawable-nodpi/clay_cooler_liquida.png`, `clay_ram_rgb.png`, `clay_gabinete_negro.png` | Renders 512×512 de esas variantes |
| `res/drawable-nodpi/illus_*.png` | 3 ilustraciones de estado, 320×320, transparentes, con sombra |
| `res/drawable-nodpi/model_*.png` | 5 PNG de respaldo regenerados para fondo claro (renderizados desde los .glb) |
| `assets/3d/extras/*.glb` | Los 5 .glb animados (`ciclo_4s`), regenerados con el mismo pipeline de `build_menus_anim.py` |
| `assets/3d/parts_manifest.json` | El manifest actualizado con las variantes `negro`, `liquida` y `rgb` |

¿Por qué los GIF van en `res/raw/`? Android no permite dos recursos con el mismo nombre en `drawable` (`anim_x.webp` y `anim_x.gif` darían error de "Duplicate resources"). Desde código: `R.drawable.anim_x` es el WebP y `R.raw.anim_x` es el GIF.

## Uso en Android
- API 28+: `ImageDecoder.decodeDrawable(ImageDecoder.createSource(resources, R.drawable.anim_welcome_hero))` → `AnimatedImageDrawable`, con `repeatCount = REPEAT_INFINITE` y `start()`.
- Con Coil o Glide: cargan el WebP animado directo. Usa el GIF de `raw` solo para APIs < 28 sin librería.

## Calce exacto con tu kit clay (importante)
No tenía tus `gabinete.glb` ni `ram.glb` originales, así que las posiciones de los `slot_*` del gabinete negro y la escala de la RAM salieron de una estimación (a partir de `camara_presets`). Para que calcen exactos, regenera con tus archivos:

```
python tools/build_clay_variantes.py app/src/main --ref <carpeta>/assets/3d/parts
```
Con la referencia, el script:
- copia la posición y rotación exactas de cada `slot_*` de `gabinete.glb`;
- ajusta la carcasa negra a la misma caja envolvente;
- ajusta `ram_rgb` a la misma caja, orientación y lado de los pines que `ram.glb`;
- coloca el radiador del cooler bajo el techo, tomando `slot_cooler` como origen.

Sin `--ref`, el script busca solo en `app/src/main/assets/3d/parts/` y en `../assets/3d/parts/`.

## Regenerar todo
`python tools/build_studio.py <salida> [--jobs 2] [--skip-anim] [--ref <carpeta_parts>]`. Solo necesita numpy y Pillow con WebP. Tarda unos 15 min con 2 núcleos.
