# Calibrador 3D exclusivo de desarrollo

## Problema

La calibración visual de piezas y presets de cámara requería editar JSON manualmente y no había una vista local interactiva. El panel de diagnóstico Android también tenía contraste insuficiente.

## Causa raíz

No existía una herramienta de calibración fuera de `app/`; los datos de montaje viven en `parts_manifest.json` y `parts/anchors.json`. El panel de diagnóstico usaba el color de texto oscuro sobre un fondo oscuro.

## Archivo y símbolo

- `modelos3D/dev-calibrator/server.cjs`: servidor local sin dependencias, rutas estáticas de los assets 3D y `POST /api/save-calibration`.
- `modelos3D/dev-calibrator/index.html` y `calibrator.js`: visor Three.js r187, controles de transformación, comprobaciones geométricas y HUD.
- `modelos3D/dev-calibrator/vendor/controls/`: respaldo local r187 de `OrbitControls` y `TransformControls`; se usan si esm.sh no está disponible e incluyen su licencia MIT.
- `BuildPcActivity.setupDiagnosticPanel()`: contraste y tamaño del registro.
- `PcStageView.openStage()` y `stage.js`: `debug=1` condicionado a `BuildConfig.DEBUG`, helpers de cajas y telemetría de cámara en la escena Android.

## Cambio realizado

El calibrador se ejecuta desde la raíz del repositorio con `node modelos3D/dev-calibrator/server.cjs` y se abre en `http://127.0.0.1:4317/`. El servidor queda ligado a loopback, limita los recursos estáticos a la herramienta y los assets 3D, valida los datos recibidos y respalda ambos JSON en `modelos3D/dev-calibrator/backups/` antes de guardar.

El visor permite alternar los cuatro gabinetes y variantes declaradas en el manifest, seleccionar piezas montadas, ajustar transformaciones con `W`/`E`/`R` y flechas, consultar límites y colisiones en tiempo real, guardar cámara y copiar el JSON. Las modificaciones de calibración y los controles locales están fuera de `app/`, por lo que no se empaquetan en el APK.

En Android, el registro de diagnóstico usa `#F8FAFC` y 11 sp. En `stage.js`, las cajas y el badge solo se crean con `debug=1`; `PcStageView` añade ese parámetro únicamente en builds debug.

No se modificaron las coordenadas actuales de piezas ni los `.glb`; por tanto, no hay nuevas cajas finales de piezas que documentar en ninguno de los gabinetes. El visor calcula y colorea las cajas reales al ejecutarse.

## Cómo probarlo

1. Desde la raíz, ejecuta `node modelos3D/dev-calibrator/server.cjs` y abre `http://127.0.0.1:4317/`.
2. Cambia gabinete y variante, arrastra una pieza o usa `W`/`E`/`R` y las flechas. Comprueba los colores de límites y colisiones.
3. Selecciona un preset, modifica la vista, usa “Usar vista actual en este preset” y pulsa “Guardar en JSON del proyecto”. Comprueba los respaldos generados antes de los JSON actualizados.
4. Ejecuta `node validate_parts_manifest.js`.
5. Comprueba en una build debug Android que aparezcan las cajas y la telemetría; en release no se crean.

## Riesgos

- Las cajas internas son límites de calibración aproximados a las medidas documentadas del gabinete, con margen de 5 mm; no modelan obstáculos internos individuales como puerta o ventiladores.
- La copia local de controles está fijada a Three.js r187 para coincidir con el visor Android.
- El servidor solo escucha en `127.0.0.1`; la escritura requiere origen local, JSON válido y variantes existentes en el manifest.
