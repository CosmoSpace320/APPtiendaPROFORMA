---
description: 'Interfaz HTML/CSS del visor 3D'
agent: 'agent'
---
# P7 — UI dentro del WebView (HTML/CSS del visor)

**Modo:** Agent. Haz solo lo que pide este prompt y solo en los archivos permitidos.

**Archivos a leer primero:**
- #file:../../app/src/main/assets/3d/stage/index.html

**Skills a usar:** `frontend-design`, y si están instaladas `emil-design-eng` y `review-animations`.

Este prompt es autocontenido. Si algo no coincide con el código real, dilo y propone la alternativa antes de cambiar nada.

**Archivos permitidos:** `stage/index.html` y su CSS/JS de interfaz.

### Prompt

Contexto: el visor 3D tiene una capa de interfaz en HTML (`stage/index.html`): overlay de carga, mensajes, indicadores de pieza y ranuras fantasma. Lee el archivo completo.

OBJETIVO: pulir la interfaz del visor con criterios de design engineering y accesibilidad, sin tocar la lógica 3D.

TAREAS
1. Tokens CSS en `:root` (colores, radios, espaciado, duraciones, curvas), con versión oscura bajo `@media (prefers-color-scheme: dark)`. Nada de colores sueltos.
2. Animaciones solo con `transform` y `opacity`. Prohibido `transition: all`: lista cada propiedad. Duraciones: pulsación 100–140 ms, aparición/desaparición 180–260 ms. Curva de entrada ease-out fuerte (por ejemplo `cubic-bezier(0.23, 1, 0.32, 1)`); las salidas más cortas.
3. Los elementos no aparecen desde `scale(0)`: usa `scale(0.95)` + opacity.
4. Estados `:active` con `transform: scale(0.97)` en controles tocables. Efectos `:hover` solo dentro de `@media (hover: hover) and (pointer: fine)`.
5. `@media (prefers-reduced-motion: reduce)`: elimina movimientos; deja solo cambios de opacidad cortos.
6. Overlay de carga: aparición con fade corto, y que nunca bloquee el gesto de rotación cuando ya no es necesario (`pointer-events: none` al terminar); mensaje de error con texto claro y botón "Reintentar".
7. Táctil: `touch-action` correcto en el canvas, `-webkit-tap-highlight-color: transparent`, zonas de toque ≥ 44px.
8. Accesibilidad: `role` y `aria-live="polite"` para mensajes de estado; contraste AA.

NO HAGAS
- No cambies `stage.js` ni el protocolo de mensajes con Kotlin.
- No agregues frameworks ni librerías externas.

CRITERIOS DE ACEPTACIÓN
- Sin `transition: all` en todo el archivo.
- Todas las animaciones respetan `prefers-reduced-motion`.
- El overlay no interfiere con los gestos tras cargar.

ENTREGABLE: `docs/CAMBIOS_UI_VISOR.md`.
