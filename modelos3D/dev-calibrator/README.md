# Calibrador 3D TACNALAPTOP

Servidor local y visor para ajustar las piezas del proyecto Android con controles Three.js. No requiere paquetes npm; los cambios a las transformaciones se guardan en los JSON del proyecto tras confirmarlo.

## Contenido

- `server.cjs`, `index.html` y `calibrator.js`: servidor HTTP local, visor Three.js r187 y controles de montaje.
- Three.js y GLTFLoader se sirven desde el runtime que usa el visor Android (`app/src/main/assets/3d/stage/vendor/three/`).
- `vendor/controls/`: respaldo local r187 de OrbitControls y TransformControls si esm.sh no responde.
- `validate_parts_manifest.js` en la raíz del repositorio valida los assets reales de Android.

## Inicio

Desde la raíz del repositorio ejecuta:

```powershell
node modelos3D/dev-calibrator/server.cjs
```

Visita `http://127.0.0.1:4317/`. El servidor escucha únicamente en loopback.

## Modelos y datos

- Por defecto, carga `app/src/main/assets/3d/parts_manifest.json`, `parts/anchors.json` y los GLB de `parts/`; por eso el calibrador presenta las variantes instaladas en la app, incluidos los AIO 240/360.
- **Guardar en JSON del proyecto** escribe directamente en esos JSON y crea respaldos en `modelos3D/dev-calibrator/backups/`.
- Si un GLB no existe en `app/src/main/assets/3d/parts/`, el servidor puede buscarlo en `generated/tacnalaptop-parts/`.
- Ejecuta `node validate_parts_manifest.js` desde la raíz para validar los assets reales de Android.

El servidor admite `TACNALAPTOP_RESOURCE_ROOT`, `TACNALAPTOP_REFERENCE_ROOT`, `TACNALAPTOP_GENERATED_ROOT`, `TACNALAPTOP_ANDROID_PROJECT_ROOT` y `PORT` para configurar rutas alternativas. Por defecto, el root del calibrador y el proyecto Android se deducen de la ubicación de este archivo.

## Sincronización Android

1. Selecciona un gabinete y una variante de la lista; son los datos del manifest de Android.
2. Ajusta la pieza con `W`/`E`/`R` y las flechas.
3. Pulsa **Guardar en JSON del proyecto** para guardar directamente la transformación en el manifest del proyecto y conservar un respaldo.
4. Opcionalmente, coloca GLB nuevos en `generated/tacnalaptop-parts/` y pulsa **Instalar GLB generados en App Android** para copiarlos y ejecutar el validador.

La instalación de modelos generados requiere confirmación. Si la fuente de calibración es externa, también copia los JSON; si ya es el propio directorio de assets Android, no vuelve a copiar los mismos archivos. Si la validación falla, restaura los assets previos.

## Controles

- Clic en una pieza: seleccionarla.
- `W`, `E`, `R`: mover, rotar y escalar.
- Flechas: pasos de 0.001 m; `Mayús` + flechas ajusta Z.
- Arrastrar y usar la rueda: orbitar y acercar/alejar la cámara.
