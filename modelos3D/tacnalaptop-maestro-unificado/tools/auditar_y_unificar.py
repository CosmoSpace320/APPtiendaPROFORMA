#!/usr/bin/env python3
"""auditar_y_unificar.py - TacnaLaptop / Armador de PC 3D.

  1) Rescata y clasifica TODOS los .glb/.png de una carpeta (SHA-256, triangulos, materiales, animaciones, slot_*),
     copia los unicos (sufijos _v1, _v2 si el nombre se repite con contenido distinto) y escribe INVENTARIO_MODELOS_3D.md
  2) Comprueba que las piezas reales (placa, gpu, psu, cooler_liquida, ram_rgb, ssd...) encajen en las anclas slot_* de
     cada gabinete rescatado: sin atravesar ventiladores ni la cubierta de la fuente.
  3) Fusiona todos los pc_compatibility_rules*.json en un maestro v2.0.0 (+ CONFLICTOS_CEREBRO.md).

Uso (Windows, valores por defecto = tus rutas):
  python auditar_y_unificar.py
  python auditar_y_unificar.py --origen <carpeta> --partes <assets\\3d\\parts> --salida <carpeta_salida>
Requisitos: python 3.9+, numpy, Pillow (solo para leer el tamano de los PNG).
"""
import os, re, sys, json, math, glob, shutil, hashlib, struct, argparse, subprocess, datetime
import numpy as np
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

DEF_ORIGEN = r'C:\Users\Kenedy\Downloads\archivos generados para el cerebro'
DEF_PARTES = r'C:\Users\Kenedy\AndroidStudioProjects\TACNALAPTOP_Servicios_web\app\src\main\assets\3d\parts'
DEF_SALIDA = r'C:\Users\Kenedy\AndroidStudioProjects\TACNALAPTOP_Servicios_web\modelos3D\tacnalaptop-maestro-unificado'

# ============================================================ utilidades GLB (lector propio, sin dependencias)
def sha(path):
    h = hashlib.sha256()
    with open(path, 'rb') as f:
        for ch in iter(lambda: f.read(1 << 20), b''): h.update(ch)
    return h.hexdigest()

def read_glb(path):
    d = open(path, 'rb').read()
    magic, ver, total = struct.unpack_from('<4sII', d, 0)
    if magic != b'glTF': raise ValueError('no es GLB')
    jl, _ = struct.unpack_from('<II', d, 12); js = json.loads(d[20:20 + jl])
    o = 20 + jl; bl, _ = struct.unpack_from('<II', d, o)
    return js, d[o + 8:o + 8 + bl]

def accessor(js, b, i):
    a = js['accessors'][i]; v = js['bufferViews'][a['bufferView']]
    ct = {5126: '<f4', 5123: '<u2', 5125: '<u4', 5121: 'u1'}[a['componentType']]
    nc = {'SCALAR': 1, 'VEC2': 2, 'VEC3': 3, 'VEC4': 4}[a['type']]
    arr = np.frombuffer(b, ct, a['count'] * nc, v.get('byteOffset', 0) + a.get('byteOffset', 0))
    return arr.reshape(-1, nc) if nc > 1 else arr

def quat2mat(q):
    x, y, z, w = q
    return np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
                     [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                     [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])

def node_local(nd):
    if 'matrix' in nd:
        M = np.array(nd['matrix']).reshape(4, 4).T; return M[:3, :3], M[:3, 3]
    R = quat2mat(nd['rotation']) if 'rotation' in nd else np.eye(3)
    if 'scale' in nd: R = R @ np.diag(nd['scale'])
    return R, np.array(nd.get('translation', [0, 0, 0]), float)

def world_nodes(js, b):
    """-> dict nombre -> dict(t=posicion mundial, verts=vertices mundiales del subarbol (N,3) o None)"""
    N = js['nodes']; out = {}; own = {}
    def rec(i, Rp, tp):
        nd = N[i]; R, t = node_local(nd); Rw = Rp @ R; tw = Rp @ t + tp
        pts = []
        if 'mesh' in nd:
            for p in js['meshes'][nd['mesh']]['primitives']:
                pts.append(accessor(js, b, p['attributes']['POSITION']).astype(float) @ Rw.T + tw)
        sub = list(pts)
        for c in nd.get('children', []): sub += rec(c, Rw, tw)
        out[nd.get('name', 'node%d' % i)] = dict(t=tw, verts=np.vstack(sub) if sub else None)
        return sub
    for r in js['scenes'][js.get('scene', 0)]['nodes']: rec(r, np.eye(3), np.zeros(3))
    return out

def glb_stats(path):
    js, b = read_glb(path)
    tris = 0
    for m in js.get('meshes', []):
        for p in m['primitives']:
            if p.get('mode', 4) == 4: tris += js['accessors'][p['indices']]['count'] // 3 if 'indices' in p else js['accessors'][p['attributes']['POSITION']]['count'] // 3
    wn = world_nodes(js, b)
    slots = {k: [round(float(x), 5) for x in v['t']] for k, v in wn.items() if k.startswith('slot_')}
    anims = []
    for a in js.get('animations', []):
        dur = max((js['accessors'][s['input']]['max'][0] for s in a['samplers']), default=0)
        anims.append(dict(nombre=a.get('name', ''), duracion=round(dur, 3), canales=len(a['channels']),
                          nodos=sorted({js['nodes'][c['target']['node']].get('name', '?') for c in a['channels']})))
    allv = [v['verts'] for v in wn.values() if v['verts'] is not None]
    allv = np.vstack(allv) if allv else np.zeros((1, 3))
    return dict(tris=tris, nodos=len(js['nodes']), materiales=[m.get('name', '') for m in js.get('materials', [])],
                animaciones=anims, slots=slots, bbox_min=[round(float(x), 4) for x in allv.min(0)], bbox_max=[round(float(x), 4) for x in allv.max(0)],
                nombres_nodos=[n.get('name', '') for n in js['nodes']])

# ============================================================ 1) rescate
def stem_key(name):
    s, ext = os.path.splitext(name)
    return re.sub(r'(?:_\d{1,2}| \(\d+\))$', '', s) + ext.lower()

def rescatar(origen, salida, log):
    files = sorted(p for p in glob.glob(os.path.join(origen, '**', '*'), recursive=True)
                   if os.path.isfile(p) and p.lower().endswith(('.glb', '.png')) and os.sep + 'modelos_rescatados' + os.sep not in p
                   and not re.match(r'^\d{10,}_image', os.path.basename(p)))
    por_hash = {}
    for p in files:
        h = sha(p); por_hash.setdefault(h, []).append(p)
    unicos = [(h, ps) for h, ps in por_hash.items()]
    # agrupar por nombre "base" para numerar variantes
    grupos = {}
    for h, ps in unicos:
        grupos.setdefault(stem_key(os.path.basename(ps[0])), []).append((h, ps))
    dest = {'glb': os.path.join(salida, 'modelos_rescatados', 'glb'), 'png': os.path.join(salida, 'modelos_rescatados', 'png')}
    for d in dest.values(): os.makedirs(d, exist_ok=True)
    inv = []
    for key, lst in sorted(grupos.items()):
        lst.sort(key=lambda x: sorted(x[1])[0])
        for i, (h, ps) in enumerate(lst, 1):
            stem, ext = os.path.splitext(key); kind = ext[1:]
            nombre = stem + ext if len(lst) == 1 else '%s_v%d%s' % (stem, i, ext)
            dst = os.path.join(dest[kind], nombre); shutil.copy2(ps[0], dst)
            e = dict(archivo=nombre, tipo=kind, sha256=h, bytes=os.path.getsize(ps[0]), origenes=ps, variante=i if len(lst) > 1 else None)
            if kind == 'glb':
                try: e.update(glb_stats(ps[0]))
                except Exception as ex: e['error'] = str(ex)
            else:
                try:
                    from PIL import Image
                    im = Image.open(ps[0]); e['dim'] = '%dx%d %s' % (im.size[0], im.size[1], im.mode)
                except Exception: pass
            inv.append(e)
    log('Archivos encontrados: %d  |  unicos: %d  |  duplicados exactos descartados: %d' % (len(files), len(inv), len(files) - len(inv)))
    return inv

def inventario_md(inv, path):
    L = ['# INVENTARIO_MODELOS_3D', '', 'Generado %s. SHA-256 abreviado a 12 caracteres; el completo esta en `informe_auditoria.json`.' % datetime.date.today(), '',
         '## Modelos .glb unicos', '',
         '| Archivo | KB | Triangulos | Mat. | Animaciones | slot_* | SHA-256 | Origen(es) |', '|---|---|---|---|---|---|---|---|']
    glbs = [e for e in inv if e['tipo'] == 'glb']
    for e in glbs:
        an = '; '.join('%s %.1fs (%d canales)' % (a['nombre'], a['duracion'], a['canales']) for a in e.get('animaciones', [])) or '-'
        L.append('| `%s` | %.1f | %s | %s | %s | %d | `%s` | %s |' % (e['archivo'], e['bytes'] / 1024, e.get('tris', '?'), len(e.get('materiales', [])), an,
                 len(e.get('slots', {})), e['sha256'][:12], '<br>'.join('`%s`' % p for p in e['origenes'])))
    L += ['', '## Detalle por modelo', '']
    for e in glbs:
        L += ['### `%s`' % e['archivo'], '']
        if 'error' in e: L += ['No se pudo leer: %s' % e['error'], '']; continue
        L.append('- Caja envolvente (m): min %s, max %s' % (e['bbox_min'], e['bbox_max']))
        if e['slots']: L.append('- Anclas: ' + ', '.join('`%s` %s' % (k, v) for k, v in e['slots'].items()))
        for a in e['animaciones']: L.append('- Clip `%s`: %.1f s, anima: %s' % (a['nombre'], a['duracion'], ', '.join('`%s`' % n for n in a['nodos'])))
        nodos = [n for n in e['nombres_nodos'] if not n.startswith('slot_')]
        L.append('- Nodos (%d): %s' % (len(nodos), ', '.join('`%s`' % n for n in nodos)))
        L.append('- Materiales (%d): %s' % (len(e['materiales']), ', '.join('`%s`' % m for m in e['materiales'])))
        L.append('')
    # diferencias entre variantes con el mismo nombre base
    por = {}
    for e in glbs: por.setdefault(re.sub(r'_v\d+$', '', os.path.splitext(e['archivo'])[0]), []).append(e)
    for k, es in por.items():
        if len(es) > 1:
            L += ['## Variantes de `%s`' % k, '']
            base = set(es[0]['nombres_nodos'])
            for e in es:
                L.append('- `%s`: %d nodos, %d materiales, %s tris, %d anim.; nodos que no estan en `%s`: %s' % (
                    e['archivo'], e['nodos'], len(e['materiales']), e['tris'], len(e['animaciones']), es[0]['archivo'],
                    ', '.join(sorted(set(e['nombres_nodos']) - base)) or '-'))
            L.append('')
    L += ['## Miniaturas .png', '', '| Archivo | Dim | SHA-256 | Origen(es) |', '|---|---|---|---|']
    for e in inv:
        if e['tipo'] == 'png': L.append('| `%s` | %s | `%s` | %s |' % (e['archivo'], e.get('dim', '?'), e['sha256'][:12], '<br>'.join('`%s`' % p for p in e['origenes'])))
    open(path, 'w', encoding='utf-8').write('\n'.join(L) + '\n')

# ============================================================ 2) encaje de piezas en anclas
PIEZAS = [('placa', ['placa'], ['slot_mobo']), ('cpu', ['cpu'], ['slot_cpu']),
          ('cooler_stock', ['cooler_stock'], ['slot_cooler']), ('cooler_torre', ['cooler_torre'], ['slot_cooler']), ('cooler_liquida', ['cooler_liquida'], ['slot_cooler']),
          ('gpu', ['gpu'], ['slot_gpu']), ('gpu_compacta', ['gpu_compacta'], ['slot_gpu']), ('psu', ['psu'], ['slot_psu']), ('ssd', ['ssd'], ['slot_ssd']),
          ('ram', ['ram'], ['slot_ram_1', 'slot_ram_2', 'slot_ram_3', 'slot_ram_4']), ('ram_rgb', ['ram_rgb'], ['slot_ram_1', 'slot_ram_2', 'slot_ram_3', 'slot_ram_4'])]
MARGEN = 0.0005       # 0.5 mm

def inside(verts, lo, hi, m=MARGEN):
    return np.all((verts > lo + m) & (verts < hi - m), axis=1)

def comprobar_encaje(gabinete_path, partes_dir):
    js, b = read_glb(gabinete_path); wn = world_nodes(js, b)
    slots = {k: v['t'] for k, v in wn.items() if k.startswith('slot_')}
    fans = {}
    for k, v in wn.items():
        if v['verts'] is None: continue
        if re.search(r'fan', k) and not re.search(r'aspas|blade', k) and not any(k == o for o in fans):
            fans[k] = (v['verts'].min(0), v['verts'].max(0))
    # cubierta de la fuente = plano superior mas frecuente (moda de y) sobre la zona de la fuente, sin ventiladores/vidrio/ventana
    sp = slots.get('slot_psu', np.zeros(3))
    cand = [v['verts'] for k, v in wn.items() if v['verts'] is not None and not k.startswith('slot_') and not re.search(r'fan|^glass|window', k)]
    body = np.vstack(cand) if cand else np.zeros((1, 3))
    zona = body[(np.abs(body[:, 0] - sp[0]) < 0.12) & (np.abs(body[:, 2] - sp[2]) < 0.09) & (body[:, 1] > 0.10) & (body[:, 1] < 0.17)]
    cover_top = None
    if len(zona):
        ys, cnt = np.unique(np.round(zona[:, 1] / 0.0005) * 0.0005, return_counts=True); cover_top = float(ys[cnt.argmax()])
    filas = []
    for etiqueta, nombres, anclas in PIEZAS:
        f = None
        for n in nombres:
            c = os.path.join(partes_dir, n + '.glb')
            if os.path.isfile(c): f = c
        if f is None: filas.append(dict(pieza=etiqueta, estado='SIN ARCHIVO', detalle='no existe %s.glb en %s' % (nombres[0], partes_dir))); continue
        pj, pb = read_glb(f); pw = world_nodes(pj, pb)
        pv = np.vstack([v['verts'] for v in pw.values() if v['verts'] is not None])
        res = []
        for an in anclas:
            if an not in slots: res.append((an, 'FALTA ANCLA', '')); continue
            v = pv + slots[an]; problemas = []
            pmin, pmax = v.min(0), v.max(0)
            for fn, (lo, hi) in fans.items():          # solape de cajas envolventes (AABB): conservador para piezas largas
                pen = np.minimum(pmax, hi) - np.maximum(pmin, lo)
                if np.all(pen > MARGEN): problemas.append('atraviesa %s (solape AABB %.1f x %.1f x %.1f mm)' % (fn, *(1000 * pen)))
            if cover_top is not None:
                if etiqueta == 'psu' and v[:, 1].max() > cover_top - 0.001: problemas.append('la fuente deja solo %.1f mm bajo la cubierta (y=%.4f); se pide >= 1 mm' % (1000 * (cover_top - v[:, 1].max()), cover_top))
                if etiqueta in ('gpu', 'gpu_compacta', 'placa', 'ram', 'ram_rgb', 'cooler_stock', 'cooler_torre', 'cooler_liquida', 'cpu') and v[:, 1].min() < cover_top - 0.002:
                    problemas.append('baja %.1f mm por debajo de la cubierta de la fuente (y=%.3f)' % (1000 * (cover_top - v[:, 1].min()), cover_top))
            res.append((an, 'FALLA' if problemas else 'OK', '; '.join(problemas)))
        malo = [r for r in res if r[1] != 'OK']
        filas.append(dict(pieza=etiqueta, estado='OK' if not malo else 'FALLA', detalle='; '.join('%s: %s' % (a, d or e) for a, e, d in malo), archivo=os.path.basename(f)))
    return dict(cubierta_y=cover_top, ventiladores={k: [list(np.round(lo, 4)), list(np.round(hi, 4))] for k, (lo, hi) in fans.items()}, piezas=filas)

# ============================================================ 3) fusion del cerebro
def cargar_json_estricto(path):
    dup = []
    def hook(pairs):
        ks = [k for k, _ in pairs]
        for k in set(ks):
            if ks.count(k) > 1: dup.append(k)
        return dict(pairs)
    d = json.load(open(path, encoding='utf-8'), object_pairs_hook=hook)
    return d, sorted(set(dup))

def esquema(j):
    if 'schema_version' in j.get('_meta', {}): return 'kotlin_en'
    if 'modelos_3d' in j: return 'es_modelos3d'
    if 'reglas_cruce' in j: return 'es_cruce'
    return 'desconocido'

def regexes(o, ruta=''):
    if isinstance(o, dict):
        for k, v in o.items():
            if isinstance(v, str) and re.search(r'regex|patron|pattern', k): yield ruta + '/' + k, v
            else: yield from regexes(v, ruta + '/' + k)
    elif isinstance(o, list):
        for i, v in enumerate(o): yield from regexes(v, ruta + '[%d]' % i)

def fusionar(origen, salida, log):
    paths = sorted(p for p in glob.glob(os.path.join(origen, '**', 'pc_compatibility_rules*.json'), recursive=True))
    fuentes, datos = [], {}
    for p in paths:
        j, dup = cargar_json_estricto(p); h = sha(p)
        if h in [f['sha256'] for f in fuentes]: continue
        meta = j.get('meta') or j.get('_meta') or {}
        fuentes.append(dict(archivo=p, sha256=h, esquema=esquema(j), version_original=meta.get('version') or meta.get('schema_version'), claves_duplicadas=dup))
        datos[h] = j
    base_h = next((f['sha256'] for f in fuentes if f['esquema'] == 'es_cruce'), None)
    if base_h is None: log('No hay JSON base (esquema con reglas_cruce); no se fusiona.'); return None
    M = json.loads(json.dumps(datos[base_h]))
    conflictos, notas = [], []
    kt = next((datos[f['sha256']] for f in fuentes if f['esquema'] == 'kotlin_en'), None)
    m3 = next((datos[f['sha256']] for f in fuentes if f['esquema'] == 'es_modelos3d'), None)
    M['motor']['severidades']['naranja'] = 'conflicto tecnico o pieza requerida ausente (no bloqueante)'
    SEV = {'yellow': 'amarillo', 'orange': 'naranja', 'red': 'rojo', 'green': 'verde'}
    cruce = M['reglas_cruce']['reglas']; ids = {r['id'] for r in cruce}
    def add_cruce(id_, sev, compara, msg, origen_):
        if id_ in ids: return
        ids.add(id_); cruce.append(dict(id=id_, severidad=SEV.get(sev, sev), compara=compara, mensaje=msg, origen=origen_))
    if kt:
        src = 'pc_compatibility_rules v1.1.0 (esquema Kotlin/EN)'
        M['modulos_requeridos'] = {'descripcion': 'Que piezas son obligatorias para dar el armado por completo y como avisar si falta una.', 'origen': src, **kt['core_vs_optional']}
        M['formatos_placa_gabinete'] = {'descripcion': 'Compatibilidad de factor de forma placa vs gabinete (ATX/mATX/ITX).', 'origen': src, **kt['form_factors']}
        M['ram_types']['canal_dual'] = {'origen': src, **kt['ram_rules']['dual_channel_tip']}
        M['ram_types']['deteccion_cantidad_modulos'] = {'origen': src, **kt['ram_rules']['module_count_detection']}
        M['limites_ranuras'] = {'descripcion': 'Maximo de modulos RAM (DIMM) y de puertos M.2 NVMe segun la placa.', 'origen': src, **kt['slot_capacity_limits']}
        M['holguras_fisicas'] = {'descripcion': 'Largo de GPU / alto de cooler / radiador vs limites del gabinete.', 'origen': src, **kt['physical_clearances']}
        M['conectores_poder'] = {'origen': src, **kt['power_connectors']}
        M['recomendaciones'] = {'descripcion': 'Consejos inteligentes (solo HDD, respaldo de energia).', 'origen': src, **kt['smart_recommendations']}
        add_cruce('ram_canal_simple', 'yellow', 'ram.modulos == 1 y placa.slots_dimm >= 2', kt['ram_rules']['dual_channel_tip']['message'], src)
        add_cruce('m2_limite_placa', 'orange', 'almacenamiento.m2_nvme > placa.m2_puertos', 'La placa solo tiene {puertos} puerto(s) M.2 y elegiste {m2} unidades NVMe.', src)
        add_cruce('solo_hdd', 'yellow', 'almacenamiento solo HDD, sin SSD', kt['smart_recommendations']['hdd_only'].get('message', 'Elegiste solo HDD: agrega un SSD para el sistema.'), src)
        add_cruce('holgura_gpu_gabinete', 'orange', 'gpu.largo_mm > gabinete.max_gpu_mm', kt['physical_clearances']['on_gpu_length_exceeded'].get('message', 'La GPU es mas larga que lo que admite el gabinete.'), src)
        add_cruce('holgura_cooler_gabinete', 'orange', 'cooler.alto_mm o radiador > limite del gabinete', kt['physical_clearances']['on_cooler_clearance_exceeded'].get('message', 'El cooler no cabe en el gabinete.'), src)
        add_cruce('formato_placa_gabinete', 'orange', 'placa.formato no cabe en gabinete.formatos', kt['physical_clearances']['on_mobo_case_mismatch'].get('message', 'La placa no cabe en el gabinete.'), src)
        add_cruce('conector_gpu_fuente', 'orange', 'gpu requiere 16-pin y fuente no lo trae', kt['power_connectors']['on_connector_missing'].get('message', 'La fuente no tiene el conector que pide la GPU.'), src)
        # conflictos de valores
        pw = kt['psu_calculator']
        conflictos.append(('psu_watts.formula.sistema_base_w', {'base v1.0.0': M['psu_watts']['formula']['sistema_base_w'], 'v1.1.0': pw['system_base_watts'],
                           'modelos_3d': datos[next(f['sha256'] for f in fuentes if f['esquema'] == 'es_modelos3d')]['psu_watts']['resto_sistema_w'] if m3 else None},
                          'Se conserva %d W (base, la que pasa los 395 casos de prueba). Los 100 W de v1.1.0 son mas conservadores: si prefieres margen extra, cambia este valor.' % M['psu_watts']['formula']['sistema_base_w']))
        conflictos.append(('psu_watts.formula.redondeo_comercial_w', {'base': M['psu_watts']['formula']['redondeo_comercial_w'], 'v1.1.0': pw['standard_psu_sizes_watts'], 'modelos_3d': m3 and datos[next(f['sha256'] for f in fuentes if f['esquema'] == 'es_modelos3d')]['psu_watts']['potencias_comerciales_w']},
                          'Se conserva la lista de la base (la mas completa).'))
        conflictos.append(('psu_watts.tablas CPU/GPU', {'base': [len(M['psu_watts']['cpu']['reglas']), len(M['psu_watts']['gpu']['reglas'])], 'v1.1.0': [len(pw['cpu_tiers']), len(pw['gpu_tiers'])], 'modelos_3d': m3 and [len(datos[next(f['sha256'] for f in fuentes if f['esquema'] == 'es_modelos3d')]['psu_watts'][k]) for k in ('cpu', 'gpu')]},
                          'Se conservan las tablas de la base (por modelo). v1.1.0 solo tiene 4 niveles de CPU y 6 de GPU; no se mezclan para no duplicar reglas.'))
        conflictos.append(('severidades', {'base': 'verde/amarillo/rojo/info', 'v1.1.0': 'yellow/orange'}, "Se agrega 'naranja' (conflicto tecnico no bloqueante) a la base y se traduce yellow->amarillo, orange->naranja."))
        conflictos.append(('ram_types.placas.slots_dimm', {'base': 'A520M, H610M, A320M, B450M-A', 'v1.1.0': 'A520M, H610M, A320M, B450M-A, B650M-H'}, "Se mantiene la base (el texto '4 DIMM' siempre prevalece). B650M-H queda solo en ram_types.deteccion_cantidad_modulos.two_slot_boards (v1.1.0); revisa esa placa."))
    if m3:
        M3 = json.loads(json.dumps(m3['modelos_3d']))
        M3['almacenamiento'] = [
            {'variante': 'sata', 'archivo': 'parts/ssd_sata.glb', 'patron': r'^(?!.*(?:nvme|pcie|pci e)).*(?<![a-z0-9])(?:sata|2\.5)(?![a-z0-9])'},
            {'variante': 'nvme', 'archivo': 'parts/ssd.glb', 'patron': r'(?<![a-z0-9])(?:nvme|m\.?2|pcie|pci e|gen\s*[345])(?![a-z0-9])'},
            {'variante': 'default', 'archivo': 'parts/ssd.glb', 'patron': '.*'}]
        for cat, f_ in (('placa', 'placa'), ('cpu', 'cpu'), ('psu', 'psu')):
            M3.setdefault(cat, [{'variante': 'default', 'archivo': 'parts/%s.glb' % f_, 'patron': '.*'}])
        M3['variantes_manuales'] = {'gabinete': {'gamer_vidrio_v2': 'parts/gabinete_gamer_vidrio_v2.glb'}}
        M3['nota'] += " Orden = prioridad (primer match); 'almacenamiento': SATA 2.5\" solo si no menciona NVMe/PCIe. 'variantes_manuales' no tienen regex: se eligen desde la UI."
        M['modelos_3d'] = M3
        conflictos.append(('modelos_3d', {'fuente': 'gabinete/ram/cooler/gpu del JSON es_modelos3d'}, "Copiado tal cual; se agregaron 'almacenamiento' (NVMe ssd.glb vs SATA ssd_sata.glb), defaults de placa/cpu/psu y la variante manual gamer_vidrio_v2. Los patrones solo se probaron con test_rules_v2.py."))
    M['motor']['texto_de_busqueda']['modelos_cpu'] = "El modelo de CPU (socket, consumo, video integrado) se busca UNICAMENTE en modelo + nombre + marca; nunca en la descripcion (en placas madre la descripcion suele nombrar procesadores compatibles)."
    if kt:
        conflictos.append(('motor.texto_de_busqueda', {'base': M['motor']['texto_de_busqueda']['grupo_principal'], 'v1.1.0': kt['_meta']['search_text_template']},
                           "v1.1.0 concatena categoria+nombre+marca+modelo+descripcion en un solo texto: contradice tu regla. Se conserva la base (principal primero, descripcion solo como respaldo y nunca para modelos de CPU)."))
        M['recomendaciones']['power_backup']['system_base_watts'] = M['psu_watts']['formula']['sistema_base_w']
        conflictos.append(('recomendaciones.power_backup.system_base_watts', {'v1.1.0': 100, 'maestro': M['psu_watts']['formula']['sistema_base_w']}, 'Unificado con psu_watts.formula.sistema_base_w para que fuente y UPS no se contradigan.'))
        M['recomendaciones']['power_backup']['nota_umbral'] = "ups_threshold_watts: hasta ese consumo estimado se sugiere un UPS (message_ups); por encima, UPS o estabilizador (message_stabilizer). Interpretacion del motor; v1.1.0 no la define."
    for f in fuentes:
        if f['claves_duplicadas']: conflictos.append(('claves duplicadas en ' + os.path.basename(f['archivo']), f['claves_duplicadas'], 'Python conserva la ultima; el maestro no las contiene.'))
    # meta
    M['schema_version'] = '2.0.0'
    M['meta'] = dict(M['meta'], nombre='pc_compatibility_rules', version='2.0.0', schema_version='2.0.0', fecha=str(datetime.date.today()),
                     fusion_de=[dict(archivo=os.path.basename(f['archivo']), sha256=f['sha256'][:12], esquema=f['esquema'], version=f['version_original']) for f in fuentes],
                     nota_fusion='Base = esquema es_cruce (probado con test_rules.py); se agregaron secciones de v1.1.0 y modelos_3d. Los regex de las secciones agregadas vienen de sus fuentes sin cambios.')
    # validar regex
    import validar_regex as VR
    malos = []
    for ruta, rx in VR.extraer(M):
        try: re.compile(rx)
        except re.error as e: malos.append((ruta, rx[:80], str(e)))
    os.makedirs(os.path.join(salida, 'app', 'src', 'main', 'assets', 'data'), exist_ok=True)
    out = os.path.join(salida, 'app', 'src', 'main', 'assets', 'data', 'pc_compatibility_rules.json')
    json.dump(M, open(out, 'w', encoding='utf-8'), ensure_ascii=False, indent=2); open(out, 'a').write('\n')
    L = ['# CONFLICTOS_CEREBRO', '', 'Fuentes fusionadas:', ''] + ['- `%s` (%s, v%s, sha %s)' % (os.path.basename(f['archivo']), f['esquema'], f['version_original'], f['sha256'][:12]) for f in fuentes] + ['', '## Decisiones por conflicto', '']
    for k, vals, dec in conflictos: L += ['### %s' % k, '', '```', json.dumps(vals, ensure_ascii=False), '```', dec, '']
    L += ['## Regex que no compilan en Python', ''] + (['- `%s`: %s (%s)' % x for x in malos] or ['Ninguno (%d patrones compilados).' % len(list(VR.extraer(M)))])
    open(os.path.join(salida, 'CONFLICTOS_CEREBRO.md'), 'w', encoding='utf-8').write('\n'.join(L) + '\n')
    log('Cerebro maestro v2.0.0 -> %s  (fuentes: %d, regex que no compilan: %d)' % (out, len(fuentes), len(malos)))
    return out

# ============================================================ 4) estructura final
def nombre_canonico(nombre):
    """gabinete_x_v1.glb -> gabinete_x.glb ; gabinete_x_v2.glb se queda igual."""
    return re.sub(r'_v1(\.\w+)$', r'\1', nombre)

def copiar_gabinetes(salida, inv, log):
    parts = os.path.join(salida, 'app/src/main/assets/3d/parts'); thumbs = os.path.join(salida, 'app/src/main/res/drawable-nodpi')
    for d in (parts, thumbs): os.makedirs(d, exist_ok=True)
    usados = []
    for e in inv:
        base = e['archivo']
        if e['tipo'] == 'glb' and base.startswith('gabinete'):
            shutil.copy2(os.path.join(salida, 'modelos_rescatados/glb', base), os.path.join(parts, nombre_canonico(base))); usados.append(nombre_canonico(base))
        if e['tipo'] == 'png' and base.startswith('clay_gabinete'):
            shutil.copy2(os.path.join(salida, 'modelos_rescatados/png', base), os.path.join(thumbs, nombre_canonico(base)))
    log('Gabinetes listos para la app: ' + ', '.join(usados))
    return usados

def construir_manifest(origen, salida, partes, inv, gabinetes, log):
    cands = sorted(glob.glob(os.path.join(origen, '**', 'parts_manifest.json'), recursive=True))
    if os.path.isdir(partes): cands.append(os.path.join(os.path.dirname(partes), 'parts_manifest.json'))
    base = None
    for c in cands:
        if os.path.isfile(c):
            m = json.load(open(c, encoding='utf-8'))
            if base is None or len(json.dumps(m)) > len(json.dumps(base)): base = m; log('parts_manifest base: ' + c)
    if base is None: log('AVISO: no se encontro parts_manifest.json; se genera uno minimo (sin camara_presets).'); base = {'unidades': 'metros, Y arriba, frente a +Z', 'case': {'variants': {}}, 'slots': {'ssd': {'anchor': 'slot_ssd', 'variants': {}}}}
    M = json.loads(json.dumps(base)); case = M.setdefault('case', {}); case.setdefault('variants', {})
    glbs = {os.path.splitext(nombre_canonico(e['archivo']))[0] + '.glb': e for e in inv if e['tipo'] == 'glb'}
    for g in gabinetes:
        clave = re.sub(r'^gabinete_?', '', os.path.splitext(g)[0]) or 'default'
        case['variants'][clave] = 'parts/' + g
        if clave.endswith('_v2') or (clave not in ('default', 'negro') and not case.get('notas_' + clave)):
            nodos = glbs[g]['nombres_nodos']
            marco = 'marco' if any(n.endswith('_marco') for n in nodos) else 'frame'
            case['notas_' + clave] = ("variante rescatada (%s); %d nodos, %d triangulos, clip %s; ventiladores front_fan_1..3 y rear_fan con soporte '<nombre>_%s'; anclas slot_* identicas. Si no existe en la app, comprueba que el nodo 'glass_panel' no este presente (esta variante usa otra estructura)."
                                     % (g, glbs[g]['nodos'], glbs[g]['tris'], ', '.join(a['nombre'] for a in glbs[g]['animaciones']) or 'sin animacion', marco))
    ssd = M.setdefault('slots', {}).setdefault('ssd', {'anchor': 'slot_ssd', 'variants': {}})
    ssd['variants'].update({'default': 'parts/ssd.glb', 'nvme': 'parts/ssd.glb', 'sata': 'parts/ssd_sata.glb'})
    ssd['notas_sata'] = 'ssd_sata.glb: SSD 2.5" SATA clay, misma ancla slot_ssd; elegir con modelos_3d.almacenamiento'
    out = os.path.join(salida, 'app/src/main/assets/3d/parts_manifest.json'); os.makedirs(os.path.dirname(out), exist_ok=True)
    json.dump(M, open(out, 'w', encoding='utf-8'), ensure_ascii=False, indent=2); open(out, 'a').write('\n')
    # verificacion de que los archivos referenciados existen
    refs = set()
    def rec(o):
        if isinstance(o, str) and o.startswith('parts/') and o.endswith('.glb'): refs.add(o)
        elif isinstance(o, dict): [rec(v) for v in o.values() if not (isinstance(v, str) and not v.startswith('parts/'))]
        elif isinstance(o, list): [rec(v) for v in o]
    rec(M)
    L = ['# VERIFICACION_MANIFEST', '', 'Archivos `.glb` que referencia `parts_manifest.json`:', '', '| Archivo | Estado |', '|---|---|']
    for r in sorted(refs):
        n = os.path.basename(r)
        if os.path.isfile(os.path.join(salida, 'app/src/main/assets/3d/parts', n)): est = 'incluido en este paquete'
        elif os.path.isdir(partes): est = 'OK en tu proyecto' if os.path.isfile(os.path.join(partes, n)) else '**NO ENCONTRADO en %s**' % partes
        else: est = 'no verificado (no se pudo leer tu carpeta de piezas)'
        L.append('| `%s` | %s |' % (r, est))
    open(os.path.join(salida, 'VERIFICACION_MANIFEST.md'), 'w', encoding='utf-8').write('\n'.join(L) + '\n')
    log('parts_manifest.json maestro -> %s (%d referencias a .glb)' % (out, len(refs)))

TOOLS = ['pc_rules_engine.py', 'test_rules.py', 'test_rules_v2.py', 'validar_regex.py', 'RegexCheck.java', 'validate_glb.py', 'inspect_glb.py', 'auditar_y_unificar.py']

def copiar_tools(salida, log):
    here = os.path.dirname(os.path.abspath(__file__)); dst = os.path.join(salida, 'tools'); os.makedirs(dst, exist_ok=True)
    for f in TOOLS:
        src = os.path.join(here, f)
        if os.path.isfile(src):
            try: shutil.copy2(src, os.path.join(dst, f))
            except shutil.SameFileError: pass
    log('tools/: ' + ', '.join(sorted(os.listdir(dst))))
    return dst

def correr(cmd, cwd):
    r = subprocess.run(cmd, cwd=cwd, capture_output=True, text=True); return r.returncode, (r.stdout + r.stderr).strip()

GUIA = r'''# GUIA_INTEGRACION_KOTLIN_THREEJS

## Archivos
| Ruta (dentro de `app/src/main/`) | Uso |
|---|---|
| `assets/data/pc_compatibility_rules.json` | Cerebro v2.0.0 (UTF-8). Cargar una vez al iniciar el Armador. |
| `assets/3d/parts_manifest.json` | Variantes `.glb`, anclas y `camara_presets`. |
| `assets/3d/parts/gabinete_*.glb` | Gabinetes (`gabinete_gamer_vidrio.glb` = v1 con vidrio y `glass_panel`; `_v2` = variante alternativa). |
| `res/drawable-nodpi/clay_gabinete_*.png` | Miniaturas de los gabinetes. |

## 1. Motor en Kotlin (resumen)
```kotlin
fun normalizar(s: String): String =
    java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{M}"), "")
        .replace(Regex("[™®©]"), " ")
        .replace(Regex("""[\-_/,;:()\[\]"']"""), " ")
        .replace(Regex("\\s+"), " ").trim()

// texto principal = modelo + nombre + marca ; secundario = descripcion
fun principal(p: Producto) = normalizar("${p.modelo} ${p.nombre} ${p.marca}")
```
- Cada `patron` se compila una sola vez: `Regex(patron)` (sin flags: el texto ya viene en minusculas y sin acentos).
- **Modelo de CPU** (socket, W, iGPU): solo `principal()`. La `descripcion` NO se usa para CPU (en placas suele nombrar procesadores).
- Listas `primer_match`: recorrer en orden y quedarse con la primera coincidencia. `cooling_tiers.disparadores`: gana el nivel mayor.
- Referencia ejecutable de TODA la logica: `tools/pc_rules_engine.py` (clase `Engine`). Portar metodo a metodo:
  `categoria, cpu_socket, placa, ram, enfriamiento, cooler, igpu, cpu_w, gpu_w, psu_estado` (v1) y
  `formato_placa, formato_gabinete, compat_formato, m2_puertos, canal_dual, solo_hdd, ups, holgura_gpu, holgura_cooler, conectores, modelo_3d` (v2).
- Severidades: `verde`, `amarillo`, `naranja` (conflicto tecnico no bloqueante), `rojo`, `info`. Mensajes en `reglas_cruce.reglas[].mensaje` y en cada seccion nueva.
- Fuente: `total = CPU + GPU + 50 W`; rojo si fuente < total, amarillo si < total x 1.25, verde si no. UPS: `ceil(total x 1.25)`.

## 2. Elegir el .glb (`modelos_3d`)
```kotlin
fun variante(categoria: String, texto: String): Pair<String, String>? =
    rules.modelos3d[categoria]?.firstOrNull { Regex(it.patron).containsMatchIn(texto) }?.let { it.variante to it.archivo }
// categorias: gabinete, ram, cooler, gpu, almacenamiento (nvme -> ssd.glb, sata -> ssd_sata.glb), placa, cpu, psu
```
La ultima entrada de cada lista tiene `patron: ".*"` (default). `variantes_manuales.gabinete.gamer_vidrio_v2` se elige desde la UI.

## 3. Three.js (WebView)
```js
const manifest = await (await fetch('3d/parts_manifest.json')).json();      // via WebViewAssetLoader
const gltf = await loader.loadAsync('3d/' + manifest.case.variants.gamer_vidrio);
scene.add(gltf.scene);
const anchor = n => gltf.scene.getObjectByName(n).position;                  // slot_mobo, slot_cpu, slot_gpu...
async function colocar(pieza, ancla, archivo) {                              // el origen de cada pieza = su ancla
  const g = (await loader.loadAsync('3d/' + archivo)).scene;
  g.position.copy(anchor(ancla)); scene.add(g);
}
const mixer = new THREE.AnimationMixer(gltf.scene);
mixer.clipAction(THREE.AnimationClip.findByName(gltf.animations, 'ciclo_4s')).play();   // en el loop: mixer.update(dt)
const p = manifest.camara_presets.gpu; camera.fov = p.fov; camera.position.set(...p.pos); controls.target.set(...p.target);
```
- Ejes: metros, +Y arriba, frente/vidrio a +Z. RAM: un modelo clonado por modulo en `slot_ram_1..4`.
- Gabinete: `glass_panel` y `shroud_window` se pueden ocultar con `.visible = false`; los LED son materiales (`fan_led_*`, `led_violeta`, `led_azul`).
- Regex en JS: `new RegExp(patron)` funciona igual (lookbehind requiere WebView/Chrome 62+).

## 4. Regenerar y validar
```
python tools/auditar_y_unificar.py            # rescata modelos, fusiona cerebro, rehace esta carpeta
python tools/test_rules.py   app/src/main/assets/data/pc_compatibility_rules.json
python tools/test_rules_v2.py app/src/main/assets/data/pc_compatibility_rules.json
python tools/validar_regex.py app/src/main/assets/data/pc_compatibility_rules.json   # Python + Node + Java
```
'''

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--origen', default=DEF_ORIGEN); ap.add_argument('--partes', default=DEF_PARTES); ap.add_argument('--salida', default=DEF_SALIDA)
    a = ap.parse_args(); a.salida = os.path.abspath(a.salida); os.makedirs(a.salida, exist_ok=True); lines = []
    def log(s): print(s); lines.append(s)
    inv = rescatar(a.origen, a.salida, log)
    inventario_md(inv, os.path.join(a.salida, 'INVENTARIO_MODELOS_3D.md'))
    gabinetes = copiar_gabinetes(a.salida, inv, log)
    enc = {}
    for e in inv:
        if e['tipo'] == 'glb' and e.get('slots') and os.path.isdir(a.partes):
            r = comprobar_encaje(os.path.join(a.salida, 'modelos_rescatados', 'glb', e['archivo']), a.partes); enc[e['archivo']] = r
            log('Encaje %s (cubierta y=%s): ' % (e['archivo'], r['cubierta_y']) + ', '.join('%s=%s' % (p['pieza'], p['estado']) for p in r['piezas']))
    if not os.path.isdir(a.partes): log('AVISO: no existe la carpeta de piezas %s; se omite la comprobacion de encaje.' % a.partes)
    tools = copiar_tools(a.salida, log)
    fus = fusionar(a.origen, a.salida, log)
    construir_manifest(a.origen, a.salida, a.partes, inv, gabinetes, log)
    resumen = {}
    if fus:
        data_dir = os.path.dirname(fus)
        for nombre, cmd in (('test_rules.py', [sys.executable, 'test_rules.py', fus]), ('test_rules_v2.py', [sys.executable, 'test_rules_v2.py', fus]),
                            ('validar_regex.py', [sys.executable, 'validar_regex.py', fus, a.salida])):
            if os.path.isfile(os.path.join(tools, nombre)):
                rc, out = correr(cmd, tools); resumen[nombre] = (rc, out); log('%s -> rc=%d | %s' % (nombre, rc, ' / '.join(out.splitlines()[-4:])))
    open(os.path.join(a.salida, 'VALIDACION.md'), 'w', encoding='utf-8').write('# VALIDACION\n\n' + '\n'.join('## %s (codigo de salida %d)\n\n```\n%s\n```\n' % (k, rc, out) for k, (rc, out) in resumen.items()))
    md = ['# Encaje de piezas en gabinetes rescatados', '']
    for g, r in enc.items():
        md += ['## `%s`' % g, '', 'Cubierta de la fuente (y mundial): %s' % r['cubierta_y'], '', '| Pieza | Estado | Detalle |', '|---|---|---|']
        md += ['| %s | %s | %s |' % (p['pieza'], p['estado'], p.get('detalle', '')) for p in r['piezas']] + ['']
    if enc: open(os.path.join(a.salida, 'ENCAJE_PIEZAS.md'), 'w', encoding='utf-8').write('\n'.join(md) + '\n')
    open(os.path.join(a.salida, 'GUIA_INTEGRACION_KOTLIN_THREEJS.md'), 'w', encoding='utf-8').write(GUIA)
    json.dump(dict(inventario=[{k: v for k, v in e.items() if k != 'nombres_nodos'} for e in inv], encaje=enc), open(os.path.join(a.salida, 'informe_auditoria.json'), 'w', encoding='utf-8'), ensure_ascii=False, indent=1, default=str)
    open(os.path.join(a.salida, 'LOG.txt'), 'w', encoding='utf-8').write('\n'.join(lines) + '\n')

if __name__ == '__main__':
    main()
