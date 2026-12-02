# tacnalaptop-animaciones-ui

Copia `app/src/main/res/raw/*.webp` a tu proyecto. Son Animated WebP RGBA con fondo transparente real y bucle infinito (`loop=0`).

| Archivo | Tamaño | Frames | Duración |
|---|---|---|---|
| anim_cargando_armador.webp | 360×360 | 60 | 2.5 s |
| anim_yape_exito.webp | 360×360 | 60 | 2.5 s |
| anim_carrito_vacio.webp | 360×360 | 72 | 3.0 s |
| anim_hero_tienda.webp | 512×320 | 72 | 3.0 s |

El peso real, la calidad usada y el chequeo del bucle de cada archivo están en `verificacion.json`.

## Uso (API 28+)
```kotlin
val d = ImageDecoder.decodeDrawable(ImageDecoder.createSource(resources, R.raw.anim_yape_exito))
imageView.setImageDrawable(d)
(d as? AnimatedImageDrawable)?.apply { repeatCount = AnimatedImageDrawable.REPEAT_INFINITE; start() }
```
Decodifica fuera del hilo principal (por ejemplo, con `lifecycleScope.launch(Dispatchers.IO)`), y llama a `stop()` en `onStop`.

## Regenerar
`python tools/build_anim_ui.py <salida>` (requiere numpy y Pillow con WebP). Si un archivo supera 300 KB, el script baja la calidad automáticamente.
