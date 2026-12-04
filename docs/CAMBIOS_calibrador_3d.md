# Calibrador 3D exclusivo de desarrollo

## Problema

La herramienta de calibración leía los JSON desde `reference-media/tacnalaptop-base` y los modelos desde `generated/tacnalaptop-parts` o una carpeta de referencia. Esas carpetas no contienen necesariamente los modelos activos de Android, así que el calibrador podía mostrar variantes obsoletas o no mostrar las piezas actuales.

## Causa raíz

La ruta predeterminada del servidor no apuntaba a `app/src/main/assets/3d`, que es donde viven el manifest, las anclas y los GLB que consume la app. Además, `server.cjs` declaraba dos funciones `writeAtomically`; la segunda ocultaba la escritura de texto y hacía que el guardado intentara tratar el JSON como una ruta de archivo, provocando `ENOENT`.

## Archivo y símbolo

- `modelos3D/dev-calibrator/server.cjs`: servidor local sin dependencias, rutas estáticas de los assets 3D y `POST /api/save-calibration`; lee activos Android por defecto y da prioridad a sus modelos. `writeTextAtomically()` guarda JSON y `copyFileAtomically()` copia GLB.
- `modelos3D/dev-calibrator/index.html` y `calibrator.js`: visor Three.js r187, controles de transformación, comprobaciones geométricas y HUD.
- `modelos3D/dev-calibrator/vendor/controls/`: respaldo local r187 de `OrbitControls` y `TransformControls`; se usan si esm.sh no está disponible e incluyen su licencia MIT.
- `modelos3D/dev-calibrator/calibrator.js`: carga del manifest y anclas de la ruta de assets del proyecto.
- `modelos3D/dev-calibrator/index.html`: etiqueta del botón para instalar GLB generados.

## Cambio realizado

El calibrador se ejecuta desde la raíz del repositorio con `node modelos3D/dev-calibrator/server.cjs` y se abre en `http://127.0.0.1:4317/`. Por defecto ahora carga el manifest, anclas y GLB de `app/src/main/assets/3d`; los GLB del proyecto tienen prioridad sobre la carpeta opcional de generados. El servidor sigue ligado a loopback, limita los recursos estáticos, valida los datos recibidos y respalda ambos JSON en `modelos3D/dev-calibrator/backups/` antes de guardar. Se separó la escritura atómica de JSON de la copia atómica de GLB para que no se sombreen.

El visor permite alternar los cuatro gabinetes y las variantes declaradas en el manifest activo, incluidas las refrigeraciones líquidas 240/360 mm; seleccionar piezas montadas, ajustar transformaciones con `W`/`E`/`R` y flechas, consultar límites y colisiones en tiempo real, guardar cámara y copiar el JSON. **Guardar en JSON del proyecto** cambia directamente el manifest/anclas activos después de crear respaldos. El calibrador sigue fuera de `app/` y no se empaqueta en el APK.

No se modificaron coordenadas de piezas ni archivos `.glb`; el cambio hace que el calibrador lea los assets activos y deja que el usuario guarde sus ajustes desde la herramienta.

## Cómo probarlo

1. Desde la raíz, ejecuta `node modelos3D/dev-calibrator/server.cjs` y abre `http://127.0.0.1:4317/`.
2. Comprueba que la lista contiene variantes del manifest Android (por ejemplo, `cooler_liquida.glb` y `cooler_liquida_360.glb`); cambia gabinete y pieza, ajusta la transformación y revisa los límites.
3. Guarda una calibración solo cuando quieras modificar los JSON; confirma que se creó respaldo en `modelos3D/dev-calibrator/backups/`.
4. Ejecuta `node validate_parts_manifest.js` desde la raíz del proyecto.
5. El guardado del servidor se verificó con una copia aislada de manifest/anclas: HTTP 200, dos respaldos y transformación persistida; los JSON reales de Android permanecieron intactos durante la prueba.

## Riesgos

- Las cajas internas son límites de calibración aproximados a las medidas documentadas del gabinete, con margen de 5 mm; no modelan obstáculos internos individuales como puerta o ventiladores.
- La copia local de controles está fijada a Three.js r187 para coincidir con el visor Android.
- Guardar escribe directamente los JSON de assets Android; se recomienda validar después de cada calibración guardada.
- El servidor solo escucha en `127.0.0.1`; la escritura requiere origen local, JSON válido y variantes existentes en el manifest.
