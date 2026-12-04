# TACNALAPTOP 3D Studio

Servidor local y visor de calibración para modelos de PC. No requiere paquetes npm ni modifica el proyecto Android hasta que se pulsa **Sincronizar a App Android** y se confirma la operación.

## Contenido

- `server.cjs`, `index.html` y `calibrator.js`: servidor HTTP local, visor Three.js r187 y controles de montaje.
- `vendor/three/`: runtime y addons GLTF empaquetados; no depende de la carpeta de assets Android.
- `vendor/controls/`: respaldo local r187 de OrbitControls y TransformControls si esm.sh no responde.
- `validate_parts_manifest.js`: copia autónoma del validador para verificar el manifest y los GLB de referencia/generados.

## Inicio

Abre PowerShell en `D:\02_proyectosVISUAL\HerramientaRecursosGIGA\playground\tacnalaptop-studio` y ejecuta:

```powershell
node server.cjs
```

Visita `http://127.0.0.1:4317/`. El servidor escucha únicamente en loopback.

## Recursos y prioridad

- JSON de calibración y GLB de referencia: `D:\02_proyectosVISUAL\HerramientaRecursosGIGA\reference-media\tacnalaptop-base\`.
- Modelos con prioridad: `D:\02_proyectosVISUAL\HerramientaRecursosGIGA\generated\tacnalaptop-parts\<archivo>.glb`.
- El visor busca cada GLB generado por nombre; si no existe, sirve el GLB de referencia con ese nombre.
- Ejecuta `node D:\02_proyectosVISUAL\HerramientaRecursosGIGA\reference-media\tacnalaptop-base\validate_parts_manifest.js` para validar la referencia y los modelos generados.

El servidor admite `TACNALAPTOP_RESOURCE_ROOT`, `TACNALAPTOP_REFERENCE_ROOT`, `TACNALAPTOP_GENERATED_ROOT`, `TACNALAPTOP_ANDROID_PROJECT_ROOT` y `PORT` para configurar rutas alternativas. Por defecto, la app destino es `C:\Users\Kenedy\AndroidStudioProjects\TACNALAPTOP_Servicios_web`.

## Sincronización Android

1. Revisa las piezas y guarda la calibración en `reference-media/tacnalaptop-base/`.
2. Deja los `.glb` que quieras instalar en `generated/tacnalaptop-parts/`.
3. Pulsa **Sincronizar a App Android** y confirma el diálogo.

El servidor copia los GLB generados y los dos JSON calibrados a los assets Android y ejecuta `validate_parts_manifest.js` de la raíz del proyecto Android. Si la validación falla, restaura los assets que había antes y muestra la salida del validador. No se sincronizan automáticamente las copias de referencia.

## Controles

- Clic en una pieza: seleccionarla.
- `W`, `E`, `R`: mover, rotar y escalar.
- Flechas: pasos de 0.001 m; `Mayús` + flechas ajusta Z.
- Arrastrar y usar la rueda: orbitar y acercar/alejar la cámara.
