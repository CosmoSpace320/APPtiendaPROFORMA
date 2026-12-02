# Contexto Integral del Proyecto 3D — App Android TACNALAPTOP (Ice Liquid Glass)

## 1. Stack Técnico y Visual Actual
- **Aplicación:** `tacnalaptop` (tienda de laptops y componentes de PC en Tacna, Perú).
- **Motor 3D en Android:** `three.js` r187 ejecutándose offline en `WebView` (`WebViewAssetLoader`, `alpha: true`, `ACESFilmicToneMapping`, `toneMappingExposure: 1.05`, iluminación brillante `HemisphereLight` + `DirectionalLight`).
- **Paleta oficial actual (`Ice Liquid Glass`):**
  - Fondo base blanco perlado: `#F1F5FB`
  - Tarjetas cristal translúcido: `#CCFFFFFF` con borde blanco puro `#FFFFFF`
  - Azul eléctrico marca: `#1D63FF`
  - Cian luminoso: `#0284C7`
  - Verde esmeralda (admin / confirmaciones): `#059669`
  - Violeta acento: `#7C3AED`

## 2. Dos Líneas Estéticas del Proyecto
1. **Línea A — Estilo Clay Mate (`assets/3d/parts/`):** Exclusivo para el **Armador de PC** (`gabinete`, `placa`, `cpu`, `cooler_stock`, `cooler_torre`, `ram`, `gpu`, `gpu_compacta`, `psu`, `ssd`, `ssd_sata`). Paleta mate: crema `#EAE5DC`, grafito `#232730`, menta `#2ED18B` y dorado `#D4AF37`.
2. **Línea B — Estilo High-Tech Cristal & Titanio (`assets/3d/extras/` y PNGs UI):** Para pantallas de carga, bienvenida, paneles y estados. Metales aclarados y cristal tintado con buen contraste sobre fondo claro `#F1F5FB` y sombra de contacto suave debajo.

## 3. Reglas Técnicas Obligatorias
- Formato glTF 2.0 binario (`.glb`), chunks alineados a 4 bytes, `accessor` min/max exactos, 0 errores, peso `< 150 KB`, unidades en metros, `+Y` arriba, `+Z` al frente.
- Animaciones nativas embebidas en clip `ciclo_4s` (`4.0s`, `LINEAR`, bucle continuo sin salto entre el frame inicial y final).
- Renders PNG de respaldo en `res/drawable-nodpi/` con fondo transparente y sombra suave para lucir limpios sobre `#F1F5FB`.