---
applyTo: "app/src/main/res/**,app/src/main/java/**"
---
# Android (Kotlin / XML)

- Material 3. Colores, tipografía, formas y espaciado desde tokens en `res/values`, nunca valores sueltos.
- Textos en `strings.xml` (es-PE). Tamaños de texto en `sp`, distancias en `dp`, cuadrícula de 4dp.
- Zonas táctiles mínimo 48dp. Contraste mínimo WCAG AA (4.5:1 texto normal).
- Edge-to-edge con insets bien manejados. Modo oscuro soportado.
- Nada de trabajo pesado en el hilo principal. Listas con `ListAdapter` + `DiffUtil`.
- Cada vista interactiva con `contentDescription` o texto accesible.
