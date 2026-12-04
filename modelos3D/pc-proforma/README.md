# TACNALAPTOP · PC Proforma Asset Pack

Paquete autocontenido preparado para copiar a `TACNALAPTOP_Servicios_web`. La carpeta Android de referencia no fue modificada.

## Contenido

- `app/src/main/assets/3d/parts/`: modelos `.glb` mejorados para placa, RAM/RGB, coolers, monitor, teclado y mouse; incluye los demás GLB originales requeridos por el manifiesto.
- `app/src/main/assets/3d/parts_manifest.json` y `parts/anchors.json`: manifiesto de salida y anclas de referencia, conservando unidades en metros, +Y arriba y +Z al frente.
- `app/src/main/assets/3d/stage/stage.js`: escenario cinematográfico con foco por componente, rim lights Fresnel, glow radial de piso, modo de armado completo y animación de nodos `fan_blades`.
- `app/src/main/assets/3d/stage/preview.html`: prueba local con controles de foco y showcase.
- `tools/generate_assets.py` y `previews/`: generador procedural y vistas previas de los diez modelos creados.

La placa conserva los centros locales del socket CPU `(-0.030, 0.050)`, M.2 `(-0.030, -0.030)`, PCIe x16 `(-0.020, -0.075)` y DIMM `x = [0.050, 0.065, 0.080, 0.095]`. Los coolers 240/360 llevan offsets por perfil de gabinete ajustados al validador.

## Integración

Al copiar, integra el contenido de `app/src/main/assets/` en la carpeta homónima de la app. Desde JavaScript, el escenario expone:

```js
window.TacnaStage.focusComponent('gpu');
window.TacnaStage.setBuildCompleteMode(true);
window.TacnaStage.setBuildCompleteMode(false);
```

El renderer mantiene el límite de `devicePixelRatio` de `1.5` y no activa sombras dinámicas. `focusComponent` admite los slots definidos por el manifiesto; `setBuildCompleteMode(true)` activa rotación continua de ventiladores y permite la rotación táctil existente.

## Pruebas

Desde la raíz del proyecto generador:

```powershell
python -m http.server 8765
```

Abre `http://localhost:8765/generated/pc-proforma/app/src/main/assets/3d/stage/preview.html?mode=assembler`.

Desde esta carpeta, valida el JavaScript y el manifiesto:

```powershell
node --check app\src\main\assets\3d\stage\stage.js
node validate_parts_manifest.cjs
```

Última validación: 34 referencias GLB comprobadas y cero advertencias.
