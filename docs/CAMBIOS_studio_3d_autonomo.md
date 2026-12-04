# Studio 3D autónomo

## Problema

El calibrador anterior cargaba modelos y Three.js desde las rutas del proyecto Android, así que no era una herramienta autocontenida para trabajar desde `HerramientaRecursosGIGA`.

## Causa raíz

Las rutas de manifest, anclas, GLB y vendor Three.js estaban ligadas a `app/src/main/assets/3d/` y no existía un flujo explícito para promover modelos generados a la app.

## Archivos y símbolos

- `modelos3D/dev-calibrator/server.cjs`: raíces de recursos configurables, resolución GLB generado/referencia y endpoint confirmado `/api/sync-to-android`.
- `modelos3D/dev-calibrator/calibrator.js` e `index.html`: rutas locales autocontenidas y botón “Sincronizar a App Android”.
- `modelos3D/dev-calibrator/validate_parts_manifest.js`: copia autónoma del validador, con compatibilidad y búsqueda de archivos local.
- `modelos3D/dev-calibrator/README.md`: uso y rutas por defecto.

## Cambio realizado

Se prepara el calibrador con Three.js y controles locales bajo `playground/tacnalaptop-studio/`; las referencias se guardan bajo `reference-media/tacnalaptop-base/`. El servidor prioriza GLB en `generated/tacnalaptop-parts/` y responde desde las referencias si no hay un archivo generado. La sincronización requiere confirmación, copia solo GLB generados y JSON calibrados, ejecuta el validador Android y restaura los archivos previos si falla.

No se modificaron archivos de `app/` en este paso.

## Cómo probarlo

1. Desde `playground/tacnalaptop-studio/`, ejecuta `node server.cjs`.
2. Abre `http://127.0.0.1:4317/`, cambia gabinete y variante, y verifica que se prioriza el GLB generado.
3. Ejecuta el validador autónomo en `reference-media/tacnalaptop-base/`.
4. Con GLB generados listos, confirma la sincronización desde el HUD y revisa el resultado del validador Android.

## Riesgos

- La sincronización escribe deliberadamente en los assets Android indicados tras la confirmación del usuario.
- Si la validación falla, la sincronización revierte los archivos afectados.
- El servidor local queda ligado a `127.0.0.1`; el acceso a APIs de escritura requiere un origen local permitido.
