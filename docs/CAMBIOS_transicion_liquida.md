# Transición líquida nativa

## Problema

Los cambios al catálogo y al Armador podían mostrar la Activity vacía mientras cargaban sus datos y el visor 3D.

## Causa raíz

Las Activities se iniciaban sin una transición de contenido coordinada con la carga del catálogo o con la primera escena renderizada.

## Archivo y símbolo

- `app/src/main/java/com/example/tacnalaptop_servicios_web/ui/components/LiquidLoadingOverlay.kt`: `LiquidLoadingOverlay`, modos de entrada, espera y salida.
- `app/src/main/java/com/example/tacnalaptop_servicios_web/ui/components/LiquidNavigator.kt`: `LiquidNavigator.navigate`.
- Activities de Login, bienvenida, catálogo y Armador: navegación y notificación de contenido listo.

## Cambio realizado

Se añadió una transición Canvas con ola de entrada, bucle de carga y salida radial con borrado `CLEAR`. El catálogo espera los productos aplicados al adaptador; el Armador espera tanto la escena 3D como la respuesta del catálogo, con un límite de espera de 6,5 segundos.

## Cómo probarlo

Ejecutar `.\gradlew.bat assembleDebug`, iniciar sesión y abrir el catálogo; después entrar al Armador desde el catálogo y desde el perfil. Verificar también el arranque en primera ejecución y el acceso al catálogo desde Splash.

## Riesgos

El primer render de WebView/3D depende del dispositivo. Si no está listo a los 6,5 segundos, se muestra la pantalla disponible y el visor conserva su indicador/error normal. Con reduced motion, se omiten las animaciones y se conserva la espera por contenido listo.
