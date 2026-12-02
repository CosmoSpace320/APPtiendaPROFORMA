# Reglas del proyecto TACNALAPTOP (Android + WebView three.js)

Estructura del proyecto: app Android (Kotlin + XML) en `app/`, visor 3D en `app/src/main/assets/3d/` (three.js dentro de WebView), reglas en `app/src/main/assets/data/pc_compatibility_rules.json`, validador `validate_parts_manifest.js` en la raíz, documentación en `docs/`.

Hay prompts de tarea en `.github/prompts/` (se ejecutan con `/p1-catalogo`, `/p2-datos-3d`, etc.) y skills en `.github/skills/`.

## Comportamiento
- Cambia SOLO los archivos que el prompt autoriza. Si necesitas tocar otro, detente y pregunta.
- Antes de editar, lee el archivo completo y busca por nombre de símbolo (los números de línea pueden haber cambiado).
- No renombres IDs de vistas, claves del manifest ni clases públicas salvo que el prompt lo pida.
- Cambios mínimos y reversibles. Un commit por prompt. Mensajes de commit en español, formato: `tipo(área): descripción`.
- No inventes APIs ni dependencias. Si añades una dependencia, justifícala y usa la versión estable más reciente ya presente en el proyecto si existe.
- Al terminar, crea el documento `docs/CAMBIOS_<tema>.md` con: problema, causa raíz, archivo y símbolo, cambio realizado, cómo probarlo, riesgos.
- Si algo del prompt no coincide con el código real, dilo y propone la alternativa. No lo adivines.

## Movimiento (principios de diseño tipo Emil Kowalski, adaptados a Android y web)
- Pregunta primero: ¿esto debe animarse? Si ocurre muchas veces al día o es una acción repetitiva, no animes o hazlo mínimo.
- Toda animación tiene un propósito (orientar, dar feedback, mostrar causa-efecto). Si no, se quita.
- Anima solo propiedades baratas: transform/alpha (Android: translation, scale, alpha). No animes ancho/alto/márgenes.
- Duraciones: feedback táctil 90–150 ms; entradas y salidas de UI 180–280 ms; nada de UI por encima de ~300 ms salvo transiciones grandes. Las salidas son más rápidas que las entradas.
- Entradas con curva de desaceleración (ease-out); movimientos dentro de la pantalla con ease-in-out. Nunca `linear` para movimiento de UI.
- Nada aparece desde escala 0: usa escala inicial ~0.95 combinada con alpha.
- Feedback de pulsación: escala ~0.97 al presionar, vuelve al soltar.
- Las animaciones deben poder interrumpirse y revertirse sin saltos.
- Respeta "reducir animaciones": en Android, `ANIMATOR_DURATION_SCALE == 0`; en web, `prefers-reduced-motion`. En ese caso solo cambios de opacidad o ninguno.
- En web: nunca `transition: all`; efectos hover solo bajo `@media (hover: hover) and (pointer: fine)`.
- Listas: stagger corto (≤ 30 ms por elemento) y máximo 6 elementos animados.

## Calidad
- No dejes `println`/`console.log` de depuración activos en producción.
- Todo cambio de lógica compatible/incompatible de piezas se refleja en `validate_parts_manifest.js` o en pruebas.
