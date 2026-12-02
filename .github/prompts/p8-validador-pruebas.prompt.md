---
description: 'Validador de colocación 3D, tests y checklist de regresión'
agent: 'agent'
---
# P8 — Validador, pruebas y regresión

**Modo:** Agent. Haz solo lo que pide este prompt y solo en los archivos permitidos.

**Archivos a leer primero:**
- #file:../../validate_parts_manifest.js
- #file:../../app/src/main/assets/3d/parts_manifest.json

**Skills a usar:** `tacnalaptop-colocacion-3d`, y si está instalada `review-animations`.

Este prompt es autocontenido. Si algo no coincide con el código real, dilo y propone la alternativa antes de cambiar nada.

**Archivos permitidos:** `validate_parts_manifest.js`, `app/src/test/**`, `docs/`.

### Prompt

Contexto: `validate_parts_manifest.js` hoy valida sintaxis y rutas, pero NO detecta colisiones ni piezas fuera del gabinete (por eso los errores de colocación pasaron desapercibidos).

OBJETIVO: que el validador falle cuando una pieza quede fuera del gabinete o invada zonas prohibidas, y dejar una red de seguridad de pruebas.

TAREAS
1. Lee el bounding box de cada `.glb` desde el JSON del GLB (accesores POSITION `min/max` + transformaciones de nodos), sin cargar three.js.
2. Para cada gabinete × cada pieza × cada variante, aplica la misma transformación que `placePart` (ancla del gabinete + `offset` + `rotation` + `scale` + `caseProfiles`) y calcula la caja final.
3. Reglas que deben fallar: (a) la caja sale del bounding box del gabinete (con margen de 5 mm); (b) la GPU supera `gpuMaxX` del perfil; (c) la RAM queda dentro del volumen del PCB de la placa (z entre el ancla de la placa y el frente del PCB, 0.008); (d) las claves del manifest y de `pc_compatibility_rules.json` no coinciden.
4. Salida: tabla legible `gabinete | pieza | variante | estado | detalle` y código de salida distinto de 0 si algo falla.
5. Pruebas unitarias de lógica (JUnit): selector de gabinete (determinismo y sin repetir), filtro de GPU, agrupación de pedido.
6. Checklist manual de regresión en `docs/CHECKLIST_REGRESION.md`: catálogo (colapso del hero, paginación, categorías, buscador), Armador (cada paso, omitir categoría, RAM x1–x4, GPU grande/chica, cambiar de gabinete con piezas puestas), envío del pedido, modo oscuro, "quitar animaciones", rotación de pantalla.
7. Revisión final de movimiento (estilo `review-animations`): lista cada animación del proyecto con su duración, curva, propiedades animadas y si respeta `reduced motion`; marca las que incumplan los principios del Bloque A.

CRITERIOS DE ACEPTACIÓN
- Con los datos corregidos en P2 el validador pasa; con datos adulterados (por ejemplo, devolver la rotación de la RAM) falla.
- Los tests corren con `./gradlew testDebugUnitTest`.

ENTREGABLE: `docs/CAMBIOS_VALIDADOR_Y_PRUEBAS.md`.
