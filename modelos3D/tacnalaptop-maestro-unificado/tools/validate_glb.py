#!/usr/bin/env python3
"""Validador estricto de .glb (glTF 2.0) + reglas del proyecto TacnaLaptop. Solo requiere numpy.

NO es el Khronos glTF-Validator oficial (no hay red/binario en el entorno de build); implementa
las comprobaciones de la especificacion que mas fallan en la practica. Si tienes Node:
    npx gltf-validator gabinete_gamer_vidrio.glb
sirve como segunda opinion.

Uso:  python validate_glb.py  <archivo.glb>  [--ref gabinete_negro.glb]  [--max-kb 150]
Devuelve codigo 0 si hay 0 errores.
"""
import sys, json, struct, math, argparse
import numpy as np

CT = {5120: ('b', 1), 5121: ('B', 1), 5122: ('h', 2), 5123: ('H', 2), 5125: ('I', 4), 5126: ('f', 4)}
NC = {'SCALAR': 1, 'VEC2': 2, 'VEC3': 3, 'VEC4': 4, 'MAT2': 4, 'MAT3': 9, 'MAT4': 16}
NP = {5120: '<i1', 5121: '<u1', 5122: '<i2', 5123: '<u2', 5125: '<u4', 5126: '<f4'}

class V:
    def __init__(s): s.err, s.warn, s.info = [], [], []
    def e(s, m): s.err.append(m)
    def w(s, m): s.warn.append(m)
    def ok(s, c, m):
        if not c: s.e(m)
        return c

def validate(path, ref=None, max_kb=150, strict_names=True):
    v = V()
    d = open(path, 'rb').read()
    size = len(d)
    v.info.append(f'tamano: {size} bytes ({size/1024:.1f} KiB)')
    v.ok(size < max_kb * 1000, f'peso {size} B >= {max_kb} KB (1 KB = 1000 B, criterio conservador)')
    # ---------------- contenedor GLB
    if not v.ok(len(d) >= 28, 'archivo demasiado corto'): return v
    magic, ver, total = struct.unpack('<4sII', d[:12])
    v.ok(magic == b'glTF', 'magic != glTF'); v.ok(ver == 2, 'version GLB != 2')
    v.ok(total == size, f'longitud de cabecera {total} != tamano de archivo {size}')
    off, chunks = 12, []
    while off < size:
        if off + 8 > size: v.e('chunk truncado'); break
        cl, ct = struct.unpack('<II', d[off:off + 8])
        v.ok(cl % 4 == 0, f'chunk 0x{ct:08X} con longitud {cl} no multiplo de 4')
        chunks.append((ct, d[off + 8:off + 8 + cl])); off += 8 + cl
    v.ok(off == size, 'bytes sobrantes tras el ultimo chunk')
    if not v.ok(len(chunks) >= 1 and chunks[0][0] == 0x4E4F534A, 'el primer chunk no es JSON'): return v
    binc = chunks[1][1] if len(chunks) > 1 and chunks[1][0] == 0x004E4942 else b''
    v.ok(len(chunks) == 2 and chunks[1][0] == 0x004E4942, 'se esperaba exactamente JSON + BIN')
    raw = chunks[0][1]
    stripped = raw.rstrip(b' ')
    v.ok(stripped.endswith(b'}'), 'el padding del chunk JSON debe ser solo espacios (0x20)')
    try: js = json.loads(raw.decode('utf-8'))
    except Exception as ex: v.e(f'JSON invalido: {ex}'); return v
    v.ok(js.get('asset', {}).get('version') == '2.0', 'asset.version != 2.0')
    # ---------------- buffers / bufferViews
    bufs, views, accs = js.get('buffers', []), js.get('bufferViews', []), js.get('accessors', [])
    v.ok(len(bufs) == 1 and 'uri' not in bufs[0], 'buffer unico embebido (sin uri) requerido')
    if bufs:
        v.ok(bufs[0]['byteLength'] <= len(binc) and len(binc) - bufs[0]['byteLength'] < 4,
             f'buffer.byteLength {bufs[0]["byteLength"]} vs chunk BIN {len(binc)}')
    for i, bv in enumerate(views):
        o, l = bv.get('byteOffset', 0), bv['byteLength']
        v.ok(o % 4 == 0, f'bufferView[{i}] byteOffset {o} no alineado a 4')
        v.ok(o + l <= len(binc), f'bufferView[{i}] fuera del buffer')
        v.ok(bv.get('target') in (None, 34962, 34963), f'bufferView[{i}] target invalido')
        v.ok('byteStride' not in bv, f'bufferView[{i}] byteStride inesperado')
    # ---------------- accessors
    def read(i):
        a = accs[i]; bv = views[a['bufferView']]
        n, dt = NC[a['type']], np.dtype(NP[a['componentType']])
        o = bv.get('byteOffset', 0) + a.get('byteOffset', 0)
        return np.frombuffer(binc, dtype=dt, count=a['count'] * n, offset=o).reshape(a['count'], n)
    for i, a in enumerate(accs):
        if not v.ok(a.get('bufferView') is not None and a['bufferView'] < len(views), f'accessor[{i}] bufferView invalido'): continue
        bv = views[a['bufferView']]; cs = CT[a['componentType']][1]; n = NC[a['type']]
        v.ok(a.get('byteOffset', 0) % cs == 0, f'accessor[{i}] byteOffset no alineado al tipo')
        v.ok(a.get('byteOffset', 0) + a['count'] * cs * n <= bv['byteLength'], f'accessor[{i}] excede su bufferView')
        v.ok(a['count'] >= 1, f'accessor[{i}] count 0')
        if a['componentType'] == 5126:
            arr = read(i)
            v.ok(np.isfinite(arr).all(), f'accessor[{i}] contiene NaN/Inf')
        if 'min' in a or 'max' in a:
            arr = read(i).astype(np.float64)
            mn, mx = arr.min(0).tolist(), arr.max(0).tolist()
            v.ok(a.get('min') == mn and a.get('max') == mx, f'accessor[{i}] min/max NO exactos (calc {mn}/{mx} vs {a.get("min")}/{a.get("max")})')
    # ---------------- materiales
    mats = js.get('materials', []); used_ext = set(js.get('extensionsUsed', []))
    for i, m in enumerate(mats):
        p = m.get('pbrMetallicRoughness', {})
        bc = p.get('baseColorFactor', [1, 1, 1, 1])
        v.ok(len(bc) == 4 and all(0 <= x <= 1 for x in bc), f'material[{i}] baseColorFactor fuera de [0,1]')
        v.ok(0 <= p.get('metallicFactor', 1) <= 1 and 0 <= p.get('roughnessFactor', 1) <= 1, f'material[{i}] metal/rough fuera de [0,1]')
        ef = m.get('emissiveFactor', [0, 0, 0]); v.ok(all(0 <= x <= 1 for x in ef), f'material[{i}] emissiveFactor fuera de [0,1]')
        if bc[3] < 1: v.ok(m.get('alphaMode') == 'BLEND', f'material[{i}] "{m.get("name")}" alpha<1 sin alphaMode BLEND')
        if m.get('alphaMode') == 'BLEND': v.ok(m.get('doubleSided') is True, f'material[{i}] BLEND sin doubleSided')
        for ext in (m.get('extensions') or {}):
            v.ok(ext in used_ext, f'material[{i}] usa {ext} sin declararla en extensionsUsed')
    for ext in js.get('extensionsRequired', []): v.ok(ext in used_ext, f'extensionsRequired {ext} no esta en extensionsUsed')
    # ---------------- meshes
    tri_total = vert_total = 0; used_acc, used_mat, used_mesh = set(), set(), set()
    for mi, mesh in enumerate(js.get('meshes', [])):
        for pi, pr in enumerate(mesh['primitives']):
            tag = f'mesh[{mi}].prim[{pi}]'
            at = pr['attributes']; mode = pr.get('mode', 4)
            v.ok(mode == 4, f'{tag} mode != TRIANGLES')
            if not v.ok('POSITION' in at, f'{tag} sin POSITION'): continue
            pa = accs[at['POSITION']]; v.ok(pa['type'] == 'VEC3' and pa['componentType'] == 5126, f'{tag} POSITION debe ser VEC3 float')
            v.ok('min' in pa and 'max' in pa, f'{tag} POSITION sin min/max')
            nrm = read(at['NORMAL']) if 'NORMAL' in at else None
            pos = read(at['POSITION']).astype(np.float64)
            if nrm is not None:
                v.ok(len(nrm) == len(pos), f'{tag} NORMAL count != POSITION count')
                ln = np.linalg.norm(nrm.astype(np.float64), axis=1)
                v.ok(np.abs(ln - 1).max() < 5e-4, f'{tag} normales no unitarias (max desvio {np.abs(ln-1).max():.2e})')
            else: v.w(f'{tag} sin NORMAL')
            for k, i in at.items(): used_acc.add(i)
            if 'indices' in pr:
                ia = accs[pr['indices']]; used_acc.add(pr['indices'])
                v.ok(ia['componentType'] in (5123, 5125) and ia['type'] == 'SCALAR', f'{tag} indices deben ser SCALAR u16/u32')
                v.ok(views[ia['bufferView']].get('target') == 34963, f'{tag} indices sin target ELEMENT_ARRAY_BUFFER')
                idx = read(pr['indices']).reshape(-1).astype(np.int64)
                v.ok(len(idx) % 3 == 0, f'{tag} numero de indices no multiplo de 3')
                v.ok(idx.max() < len(pos), f'{tag} indice fuera de rango ({idx.max()} >= {len(pos)})')
                v.ok(ia['componentType'] != 5123 or idx.max() != 65535, f'{tag} indice 65535 reservado (primitive restart)')
                tris = idx.reshape(-1, 3); tri_total += len(tris); vert_total += len(pos)
                p0, p1, p2 = pos[tris[:, 0]], pos[tris[:, 1]], pos[tris[:, 2]]
                fn = np.cross(p1 - p0, p2 - p0); area = np.linalg.norm(fn, axis=1)
                deg = int((area < 1e-12).sum())
                v.ok(deg == 0, f'{tag} {deg} triangulos degenerados')
                if nrm is not None:
                    an = nrm[tris[:, 0]].astype(np.float64) + nrm[tris[:, 1]] + nrm[tris[:, 2]]
                    bad = int(((fn * an).sum(1) <= 0).sum())
                    v.ok(bad == 0, f'{tag} {bad} triangulos con orientacion CCW contraria a su normal')
                v.ok(len(np.unique(tris)) == len(pos), f'{tag} hay vertices sin usar')
            else: v.w(f'{tag} sin indices')
            mti = pr.get('material')
            if v.ok(mti is not None and mti < len(mats), f'{tag} material invalido'): used_mat.add(mti)
    # ---------------- nodos / escena
    nodes = js.get('nodes', []); parent = {}
    v.ok(js.get('scene') == 0 and len(js.get('scenes', [])) == 1, 'escena 0 unica requerida')
    for i, n in enumerate(nodes):
        for c in n.get('children', []):
            if v.ok(0 <= c < len(nodes), f'node[{i}] hijo {c} invalido'):
                v.ok(c not in parent, f'node[{c}] con mas de un padre'); parent[c] = i
        if 'mesh' in n:
            v.ok(n['mesh'] < len(js['meshes']), f'node[{i}] mesh invalido'); used_mesh.add(n['mesh'])
        if 'rotation' in n:
            q = n['rotation']; v.ok(len(q) == 4 and abs(math.sqrt(sum(x * x for x in q)) - 1) < 1e-5, f'node[{i}] quaternion no unitario')
        if 'translation' in n: v.ok(len(n['translation']) == 3, f'node[{i}] translation invalida')
        v.ok('matrix' not in n or not any(k in n for k in ('translation', 'rotation', 'scale')), f'node[{i}] matrix + TRS')
    roots = js['scenes'][0]['nodes']
    seen = set()
    def walk(i, depth=0):
        v.ok(i not in seen, f'ciclo/duplicado en nodo {i}'); seen.add(i)
        for c in nodes[i].get('children', []): walk(c, depth + 1)
    for r in roots: walk(r)
    v.ok(len(seen) == len(nodes), f'{len(nodes) - len(seen)} nodos no alcanzables desde la escena')
    names = [n.get('name') for n in nodes]
    if strict_names: v.ok(len(set(names)) == len(names), 'nombres de nodo duplicados')
    # ---------------- animaciones
    anim_info = []
    for ai, an in enumerate(js.get('animations', [])):
        tag = f'anim[{ai}] "{an.get("name")}"'
        samp = an['samplers']; tmin = tmax = None
        for s in samp:
            ti = accs[s['input']]; used_acc.add(s['input']); used_acc.add(s['output'])
            v.ok(s.get('interpolation', 'LINEAR') in ('LINEAR', 'STEP', 'CUBICSPLINE'), f'{tag} interpolation invalida')
            t = read(s['input']).reshape(-1).astype(np.float64)
            v.ok(ti['type'] == 'SCALAR' and ti['componentType'] == 5126 and 'min' in ti and 'max' in ti, f'{tag} input debe ser SCALAR float con min/max')
            v.ok(bool((np.diff(t) > 0).all()), f'{tag} tiempos no estrictamente crecientes')
            v.ok(t[0] >= 0, f'{tag} tiempo negativo')
            out = read(s['output'])
            v.ok(len(out) == len(t), f'{tag} output count {len(out)} != input count {len(t)} (LINEAR)')
            tmin = t[0] if tmin is None else min(tmin, t[0]); tmax = t[-1] if tmax is None else max(tmax, t[-1])
        for ch in an['channels']:
            tgt = ch['target']; v.ok(tgt['node'] < len(nodes), f'{tag} node invalido')
            v.ok(tgt['path'] in ('translation', 'rotation', 'scale', 'weights'), f'{tag} path invalido')
            s = samp[ch['sampler']]; out = read(s['output']).astype(np.float64)
            if tgt['path'] == 'rotation':
                v.ok(accs[s['output']]['type'] == 'VEC4', f'{tag} rotation debe ser VEC4')
                v.ok(np.abs(np.linalg.norm(out, axis=1) - 1).max() < 1e-5, f'{tag} quaternions de animacion no unitarios')
                # bucle sin salto: primer y ultimo frame representan la misma rotacion (q == +/-q)
                dot = abs(float(np.dot(out[0], out[-1])))
                v.ok(abs(dot - 1) < 1e-6, f'{tag} "{nodes[tgt["node"]]["name"]}" salto en bucle (|dot| = {dot:.6f})')
                # ninguna pareja consecutiva a >=180 deg (slerp ambiguo)
                dots = np.abs((out[:-1] * out[1:]).sum(1)); v.ok(dots.min() > 1e-3, f'{tag} paso de rotacion >= 180 deg (slerp ambiguo)')
        anim_info.append((an.get('name'), tmin, tmax, len(an['channels']), [nodes[c['target']['node']]['name'] for c in an['channels']]))
    # ---------------- objetos sin usar (advertencia)
    for i in range(len(accs)):
        if i not in used_acc: v.w(f'accessor[{i}] sin usar')
    for i in range(len(mats)):
        if i not in used_mat: v.w(f'material[{i}] sin usar')
    for i in range(len(js.get('meshes', []))):
        if i not in used_mesh: v.w(f'mesh[{i}] sin usar')
    v.info.append(f'nodos={len(nodes)} meshes={len(js.get("meshes", []))} materiales={len(mats)} accessors={len(accs)} vertices={vert_total} triangulos={tri_total}')
    for a in anim_info: v.info.append(f'animacion "{a[0]}": {a[1]:.2f}s -> {a[2]:.2f}s, {a[3]} canales: {", ".join(a[4])}')
    # ---------------- reglas del proyecto
    glass = [m for m in mats if m.get('name') == 'vidrio_templado']
    if v.ok(len(glass) == 1, 'falta material vidrio_templado'):
        g = glass[0]; v.ok(g.get('alphaMode') == 'BLEND', 'vidrio_templado debe ser alphaMode BLEND')
        v.ok(abs(g['pbrMetallicRoughness']['baseColorFactor'][3] - 0.22) < 1e-9, 'vidrio_templado debe tener alpha 0.22')
    for nm in ('front_fan_1', 'front_fan_2', 'front_fan_3', 'rear_fan', 'glass_panel'):
        v.ok(nm in names, f'falta nodo {nm}')
    v.ok(any(a[0] == 'ciclo_4s' and abs(a[2] - 4.0) < 1e-6 and abs(a[1]) < 1e-9 for a in anim_info), 'falta clip ciclo_4s de 4.0 s')
    # unidades/orientacion: bounding box en metros
    allp = []
    def world(i, M):
        n = nodes[i]; T = np.eye(4)
        if 'translation' in n: T[:3, 3] = n['translation']
        if 'rotation' in n:
            x, y, z, w = n['rotation']
            T[:3, :3] = [[1-2*(y*y+z*z), 2*(x*y-z*w), 2*(x*z+y*w)], [2*(x*y+z*w), 1-2*(x*x+z*z), 2*(y*z-x*w)], [2*(x*z-y*w), 2*(y*z+x*w), 1-2*(x*x+y*y)]]
        M = M @ T
        if 'mesh' in n:
            for pr in js['meshes'][n['mesh']]['primitives']:
                p = read(pr['attributes']['POSITION']).astype(np.float64)
                allp.append((M @ np.hstack([p, np.ones((len(p), 1))]).T).T[:, :3])
        for c in n.get('children', []): world(c, M)
    for r in roots: world(r, np.eye(4))
    P = np.vstack(allp); lo, hi = P.min(0), P.max(0)
    v.info.append(f'bbox m: x[{lo[0]:.4f},{hi[0]:.4f}] y[{lo[1]:.4f},{hi[1]:.4f}] z[{lo[2]:.4f},{hi[2]:.4f}]  (ref: x+-0.15 y 0.008..0.44 z+-0.12)')
    v.ok(abs(hi[0] - 0.15) < 0.002 and abs(lo[0] + 0.15) < 0.002 and hi[1] < 0.445 and lo[1] > -0.001 and abs(hi[2] - 0.12) < 0.003 and abs(lo[2] + 0.12) < 0.003,
         'la caja envolvente se sale de la escala del gabinete de referencia')
    # ---------------- anclas vs referencia
    if ref:
        rj = json.loads(open(ref, 'rb').read()[20:20 + struct.unpack('<I', open(ref, 'rb').read()[12:16])[0]])
        rslots = [(n['name'], n['translation']) for n in rj['nodes'] if n['name'].startswith('slot_')]
        root = nodes[roots[0]]; root_children = [nodes[c] for c in root.get('children', [])]
        v.ok('translation' not in root and 'rotation' not in root and 'scale' not in root, 'el nodo raiz debe estar en el origen sin escala (igual que la referencia)')
        for nm, tr in rslots:
            hit = [c for c in root_children if c.get('name') == nm]
            if v.ok(len(hit) == 1, f'ancla {nm} ausente o duplicada como hija de la raiz'):
                v.ok(hit[0].get('translation') == tr and 'rotation' not in hit[0] and 'scale' not in hit[0], f'ancla {nm} difiere de la referencia: {hit[0].get("translation")} vs {tr}')
        extra = [c['name'] for c in root_children if c.get('name', '').startswith('slot_') and c['name'] not in dict(rslots)]
        v.ok(not extra, f'anclas extra no presentes en la referencia: {extra}')
        v.info.append(f'anclas verificadas contra la referencia: {len(rslots)} ({", ".join(n for n, _ in rslots)})')
    return v

if __name__ == '__main__':
    ap = argparse.ArgumentParser(); ap.add_argument('glb'); ap.add_argument('--ref'); ap.add_argument('--max-kb', type=float, default=150)
    a = ap.parse_args()
    r = validate(a.glb, a.ref, a.max_kb)
    for m in r.info: print('  info  ', m)
    for m in r.warn: print('  AVISO ', m)
    for m in r.err: print('  ERROR ', m)
    print(f'\nRESULTADO: {len(r.err)} errores, {len(r.warn)} avisos')
    sys.exit(1 if r.err else 0)
