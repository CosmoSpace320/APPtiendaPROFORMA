# CONFLICTOS_CEREBRO

Fuentes fusionadas:

- `pc_compatibility_rules.json` (es_cruce, v1.0.0, sha 5ece8931dd6c)
- `pc_compatibility_rules_1.json` (kotlin_en, v1.1.0, sha 2322410d0fad)
- `pc_compatibility_rules_43a3a3.json` (es_modelos3d, v1.0.0, sha c9326b94f463)

## Decisiones por conflicto

### psu_watts.formula.sistema_base_w

```
{"base v1.0.0": 50, "v1.1.0": 100, "modelos_3d": 80}
```
Se conserva 50 W (base, la que pasa los 395 casos de prueba). Los 100 W de v1.1.0 son mas conservadores: si prefieres margen extra, cambia este valor.

### psu_watts.formula.redondeo_comercial_w

```
{"base": [300, 350, 400, 450, 500, 550, 600, 650, 700, 750, 850, 1000, 1200, 1600], "v1.1.0": [300, 350, 400, 450, 500, 550, 600, 650, 700, 750, 850, 1000, 1200, 1600], "modelos_3d": [450, 500, 550, 600, 650, 750, 850, 1000, 1200, 1600]}
```
Se conserva la lista de la base (la mas completa).

### psu_watts.tablas CPU/GPU

```
{"base": [34, 78], "v1.1.0": [4, 6], "modelos_3d": [20, 54]}
```
Se conservan las tablas de la base (por modelo). v1.1.0 solo tiene 4 niveles de CPU y 6 de GPU; no se mezclan para no duplicar reglas.

### severidades

```
{"base": "verde/amarillo/rojo/info", "v1.1.0": "yellow/orange"}
```
Se agrega 'naranja' (conflicto tecnico no bloqueante) a la base y se traduce yellow->amarillo, orange->naranja.

### ram_types.placas.slots_dimm

```
{"base": "A520M, H610M, A320M, B450M-A", "v1.1.0": "A520M, H610M, A320M, B450M-A, B650M-H"}
```
Se mantiene la base (el texto '4 DIMM' siempre prevalece). B650M-H queda solo en ram_types.deteccion_cantidad_modulos.two_slot_boards (v1.1.0); revisa esa placa.

### modelos_3d

```
{"fuente": "gabinete/ram/cooler/gpu del JSON es_modelos3d"}
```
Copiado tal cual; se agregaron 'almacenamiento' (NVMe ssd.glb vs SATA ssd_sata.glb), defaults de placa/cpu/psu y la variante manual gamer_vidrio_v2. Los patrones solo se probaron con test_rules_v2.py.

### motor.texto_de_busqueda

```
{"base": "modelo + ' ' + nombre + ' ' + marca", "v1.1.0": "{categoria} {nombre} {marca} {modelo} {descripcion}"}
```
v1.1.0 concatena categoria+nombre+marca+modelo+descripcion en un solo texto: contradice tu regla. Se conserva la base (principal primero, descripcion solo como respaldo y nunca para modelos de CPU).

### recomendaciones.power_backup.system_base_watts

```
{"v1.1.0": 100, "maestro": 50}
```
Unificado con psu_watts.formula.sistema_base_w para que fuente y UPS no se contradigan.

## Regex que no compilan en Python

Ninguno (319 patrones compilados).
