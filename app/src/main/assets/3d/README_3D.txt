TACNALAPTOP - modelos 3D locales

Las pantallas actuales cargan modelos desde assets/3d/parts y extras
mediante PcStageView. Los modelos clay de drawable-nodpi se muestran si el
GLB falta o WebGL no puede renderizarlo. No se requieren descargas en runtime.

El ensamblador del constructor usa three.js 0.187.0 en
  stage/vendor/three/
junto con GLTFLoader, BufferGeometryUtils y SkeletonUtils. Sus modulos se
sirven con WebViewAssetLoader y no realizan solicitudes a CDN. Se incluye
LICENSE.txt de three.js en esa carpeta.

Modelos individuales del kit nuevo:
  parts/ssd_sata.glb
  extras/nucleo_carga.glb
  extras/flota_hardware.glb
  extras/caja_pedido.glb
  extras/consola_admin.glb
  extras/router_senal.glb

Los cinco archivos GLB de extras se actualizaron con un clip de animacion
`ciclo_4s` de cuatro segundos. `stage.js` reproduce el primer clip con
`THREE.AnimationMixer` a `timeScale = 0.85`; el mixer se detiene al pausar
el escenario y no se inicia cuando el sistema tiene movimiento reducido.

Iconos 3D del menu y paneles (256 x 256 PNG con transparencia):
  drawable-nodpi/icon_3d_catalogo.png
  drawable-nodpi/icon_3d_armar_pc.png
  drawable-nodpi/icon_3d_pedidos.png
  drawable-nodpi/icon_3d_admin.png
  drawable-nodpi/icon_3d_perfil.png

Las pantallas usan flota_hardware en la bienvenida inicial, consola_admin
en la bienvenida y panel admin, y nucleo_carga/caja_pedido/router_senal
en carga, estado vacio y error de Mis Pedidos, respectivamente.

Los modelos clay del kit se copian desde modelos3D/tacnalaptop-kit-clay.
La variante SSD SATA usa parts/ssd_sata.glb con una calibracion de escala,
rotacion y desplazamiento respecto a parts/ssd.glb y slot_ssd. Si el asset
no se puede cargar, el motor intenta parts/ssd.glb como respaldo.
La calibracion visual (el bounding box resultante coincide con parts/ssd.glb)
es: scale [0.6578947368, 0.6535947712, 0.3151862464], rotation
[1.5707963268, 0, 0] rad y offset [-0.0021052632, 0, 0.0022549019] m.
Esta transformacion ajusta el modelo para la ranura del ensamblador; no
representa sus dimensiones fisicas originales.

Fuente sugerida: Poly Pizza permite buscar laptops y computadoras:
  https://poly.pizza/search/laptop
Ejemplos revisados:
  Laptop, J-Toastie: https://poly.pizza/m/UGOWjMUC5U
  Gaming Computer, Alex Safayan: https://poly.pizza/m/5cN7W4ufoII
Ambos ejemplos muestran Creative Commons Attribution 3.0 en su ficha.
Da credito al creador, nombre del modelo, fuente y licencia en esta carpeta.
La licencia puede variar por modelo: revisa la ficha antes de descargar o
redistribuir cada archivo. Si recibes GLTF/OBJ en vez de GLB, conviertelo a
glTF Binary (.glb) en Blender y prueba que texturas y materiales esten incluidos.

Sketchfab tambien tiene modelos, pero revisa la licencia de cada ficha antes
de usarlos. Evita assets con licencia Editorial para una app promocional o
comercial; no redistribuyas el archivo 3D como descarga independiente.

