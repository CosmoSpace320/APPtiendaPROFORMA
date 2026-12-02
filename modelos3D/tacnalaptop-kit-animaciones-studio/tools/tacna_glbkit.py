"""tacna_glbkit.py - mini-kit autocontenido (numpy + Pillow) para TacnaLaptop.
Geometría procedural -> .glb glTF 2.0 (PBR, KHR_materials_emissive_strength) -> render PNG RGBA.
Convenciones: metros, +Y arriba, frente +Z.
"""
import json, struct, math
import numpy as np
from PIL import Image

# ------------------------------------------------------------------ color
def srgb2lin(c):
    c = np.asarray(c, float)
    return np.where(c <= 0.04045, c / 12.92, ((c + 0.055) / 1.055) ** 2.4)

def lin2srgb(c):
    c = np.clip(c, 0, None)
    return np.where(c <= 0.0031308, c * 12.92, 1.055 * np.power(c, 1 / 2.4) - 0.055)

def hexl(h):
    h = h.lstrip('#')
    return srgb2lin([int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)])

def mat(name, base, metal=0.0, rough=0.5, alpha=1.0, emis=None, strength=1.0):
    return dict(name=name, base=tuple(float(x) for x in hexl(base)) + (float(alpha),),
                metal=float(metal), rough=float(rough),
                emis=tuple(float(x) for x in hexl(emis)) if emis else (0.0, 0.0, 0.0),
                estr=float(strength), blend=alpha < 0.999)

# ------------------------------------------------------------------ rotaciones
def rx(a):
    c, s = math.cos(a), math.sin(a); return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])
def ry(a):
    c, s = math.cos(a), math.sin(a); return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])
def rz(a):
    c, s = math.cos(a), math.sin(a); return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])

def mat2quat(R):
    t = np.trace(R)
    if t > 0:
        s = math.sqrt(t + 1) * 2; w = s / 4; x = (R[2, 1] - R[1, 2]) / s; y = (R[0, 2] - R[2, 0]) / s; z = (R[1, 0] - R[0, 1]) / s
    elif R[0, 0] > R[1, 1] and R[0, 0] > R[2, 2]:
        s = math.sqrt(1 + R[0, 0] - R[1, 1] - R[2, 2]) * 2; w = (R[2, 1] - R[1, 2]) / s; x = s / 4; y = (R[0, 1] + R[1, 0]) / s; z = (R[0, 2] + R[2, 0]) / s
    elif R[1, 1] > R[2, 2]:
        s = math.sqrt(1 + R[1, 1] - R[0, 0] - R[2, 2]) * 2; w = (R[0, 2] - R[2, 0]) / s; x = (R[0, 1] + R[1, 0]) / s; y = s / 4; z = (R[1, 2] + R[2, 1]) / s
    else:
        s = math.sqrt(1 + R[2, 2] - R[0, 0] - R[1, 1]) * 2; w = (R[1, 0] - R[0, 1]) / s; x = (R[0, 2] + R[2, 0]) / s; y = (R[1, 2] + R[2, 1]) / s; z = s / 4
    q = np.array([x, y, z, w]); return q / np.linalg.norm(q)

def quat2mat(q):
    x, y, z, w = q
    return np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
                     [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                     [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])

# ------------------------------------------------------------------ geometría
class Geom:
    def __init__(s, v, n, i, fix=True):
        s.v = np.asarray(v, float).reshape(-1, 3)
        s.n = np.asarray(n, float).reshape(-1, 3)
        s.i = np.asarray(i, np.int64).reshape(-1, 3)
        s.n = s.n / np.maximum(np.linalg.norm(s.n, axis=1, keepdims=True), 1e-12)
        if fix: s._fix()

    def _fix(s):
        a, b, c = s.v[s.i[:, 0]], s.v[s.i[:, 1]], s.v[s.i[:, 2]]
        gn = np.cross(b - a, c - a)
        keep = np.linalg.norm(gn, axis=1) > 1e-12          # quita triángulos degenerados
        s.i, gn = s.i[keep], gn[keep]
        vn = s.n[s.i[:, 0]] + s.n[s.i[:, 1]] + s.n[s.i[:, 2]]
        flip = (gn * vn).sum(1) < 0                          # orienta CCW según la normal
        s.i[flip] = s.i[flip][:, [0, 2, 1]]

    def xf(s, R=None, t=(0, 0, 0)):
        v, n = s.v, s.n
        if R is not None: v, n = v @ R.T, n @ R.T
        return Geom(v + np.asarray(t, float), n, s.i.copy(), fix=False)

def merge(gs):
    V, N, I, off = [], [], [], 0
    for g in gs:
        V.append(g.v); N.append(g.n); I.append(g.i + off); off += len(g.v)
    return Geom(np.vstack(V), np.vstack(N), np.vstack(I), fix=False)

def weld(g):
    key = np.hstack([np.round(g.v * 1e6), np.round(g.n * 1e3)])
    _, idx, inv = np.unique(key, axis=0, return_index=True, return_inverse=True)
    inv = np.asarray(inv).reshape(-1)
    return Geom(g.v[idx], g.n[idx], inv[g.i], fix=False)

def box(sx, sy, sz, skip=()):
    h = np.array([sx, sy, sz]) / 2.0
    V, N, I, off = [], [], [], 0
    for a in range(3):
        for sg in (1, -1):
            if (('+' if sg > 0 else '-') + 'xyz'[a]) in skip: continue
            b, c = (a + 1) % 3, (a + 2) % 3
            e = np.zeros(3); e[a] = sg
            u = np.zeros(3); u[b] = 1
            w = np.zeros(3); w[c] = 1
            cen = e * h[a]
            V += [cen - u * h[b] - w * h[c], cen + u * h[b] - w * h[c], cen + u * h[b] + w * h[c], cen - u * h[b] + w * h[c]]
            N += [e] * 4
            I += [(off, off + 1, off + 2), (off, off + 2, off + 3)]; off += 4
    return Geom(V, N, I)

def cyl(r0, r1, h, seg=16, caps=(True, True), smooth=True, phase=0.0):
    """Cilindro/cono sobre eje Y, centrado. r0 abajo, r1 arriba."""
    V, N, I, off = [], [], [], 0
    th = phase + np.arange(seg) * 2 * np.pi / seg
    sl = (r0 - r1) / h
    if smooth:
        for t in th:
            V.append([r0 * math.cos(t), -h / 2, r0 * math.sin(t)]); N.append([math.cos(t), sl, math.sin(t)])
        for t in th:
            V.append([r1 * math.cos(t), h / 2, r1 * math.sin(t)]); N.append([math.cos(t), sl, math.sin(t)])
        for i in range(seg):
            j = (i + 1) % seg
            I += [(i, j, seg + j), (i, seg + j, seg + i)]
        off = 2 * seg
    else:
        for i in range(seg):
            j = (i + 1) % seg; m = (th[i] + (th[j] if j else th[i] + 2 * np.pi / seg)) / 2
            nn = [math.cos(m), sl, math.sin(m)]
            tj = th[i] + 2 * np.pi / seg
            V += [[r0 * math.cos(th[i]), -h / 2, r0 * math.sin(th[i])], [r0 * math.cos(tj), -h / 2, r0 * math.sin(tj)],
                  [r1 * math.cos(tj), h / 2, r1 * math.sin(tj)], [r1 * math.cos(th[i]), h / 2, r1 * math.sin(th[i])]]
            N += [nn] * 4
            I += [(off, off + 1, off + 2), (off, off + 2, off + 3)]; off += 4
    for (yy, rr, ny, on) in ((-h / 2, r0, -1, caps[0]), (h / 2, r1, 1, caps[1])):
        if not on or rr <= 0: continue
        V.append([0, yy, 0]); N.append([0, ny, 0]); c0 = off; off += 1
        for t in th:
            V.append([rr * math.cos(t), yy, rr * math.sin(t)]); N.append([0, ny, 0])
        for i in range(seg):
            I.append((c0, c0 + 1 + i, c0 + 1 + (i + 1) % seg))
        off += seg
    return Geom(V, N, I)

def torus(R, r, M=32, m=8, a0=0.0, a1=2 * np.pi):
    """Toro en el plano XZ (eje Y). Arco parcial con tapas."""
    full = abs((a1 - a0) - 2 * np.pi) < 1e-9
    nM = M if full else M + 1
    th = a0 + (a1 - a0) * np.arange(nM) / M
    ph = 2 * np.pi * np.arange(m) / m
    T, P = np.meshgrid(th, ph, indexing='ij')
    cx, sz = np.cos(T), np.sin(T)
    pos = np.stack([(R + r * np.cos(P)) * cx, r * np.sin(P), (R + r * np.cos(P)) * sz], -1).reshape(-1, 3)
    nor = np.stack([np.cos(P) * cx, np.sin(P), np.cos(P) * sz], -1).reshape(-1, 3)
    I = []
    for i in range(M):
        i2 = (i + 1) % nM if full else i + 1
        for j in range(m):
            j2 = (j + 1) % m
            a, b, c, d = i * m + j, i2 * m + j, i2 * m + j2, i * m + j2
            I += [(a, b, c), (a, c, d)]
    V, N, off = [pos], [nor], len(pos)
    if not full:
        for t, sgn in ((a0, -1), (a1, 1)):
            tang = np.array([-math.sin(t), 0, math.cos(t)]) * sgn
            cen = np.array([R * math.cos(t), 0, R * math.sin(t)])
            ring = np.array([[(R + r * math.cos(p)) * math.cos(t), r * math.sin(p), (R + r * math.cos(p)) * math.sin(t)] for p in ph])
            V += [cen[None], ring]; N += [tang[None], np.tile(tang, (m, 1))]
            for j in range(m): I.append((off, off + 1 + j, off + 1 + (j + 1) % m))
            off += m + 1
    return Geom(np.vstack(V), np.vstack(N), I)

def arc_xy(R, r, ang0, ang1, M=16, m=6):
    """Arco de tubo en el plano XY (ángulos en radianes, 0=+X, antihorario visto desde +Z)."""
    return torus(R, r, M, m, -ang1, -ang0).xf(rx(math.pi / 2))

def sphere(r, seg=16, rings=10):
    V, N, I = [], [], []
    for i in range(rings + 1):
        ph = math.pi * i / rings
        for j in range(seg):
            t = 2 * math.pi * j / seg
            n = [math.sin(ph) * math.cos(t), math.cos(ph), math.sin(ph) * math.sin(t)]
            V.append([r * x for x in n]); N.append(n)
    for i in range(rings):
        for j in range(seg):
            a, b = i * seg + j, i * seg + (j + 1) % seg
            I += [(a, b, a + seg), (b, b + seg, a + seg)]
    return Geom(V, N, I)

def octa(rx_, ry_, rz_):
    P = np.array([[rx_, 0, 0], [-rx_, 0, 0], [0, ry_, 0], [0, -ry_, 0], [0, 0, rz_], [0, 0, -rz_]])
    V, N, I, off = [], [], [], 0
    for sx in (0, 1):
        for sy in (2, 3):
            for sz in (4, 5):
                tri = [P[sx], P[sy], P[sz]]
                n = np.cross(tri[1] - tri[0], tri[2] - tri[0]); n /= np.linalg.norm(n)
                if n @ (sum(tri) / 3) < 0: n = -n
                V += tri; N += [n] * 3; I.append((off, off + 1, off + 2)); off += 3
    return Geom(V, N, I)

def rbox(sx, sy, sz, rad, k=3):
    """Caja redondeada (bordes con radio rad, k divisiones por bisel)."""
    h = np.array([sx, sy, sz]) / 2.0
    rad = min(rad, h.min() * 0.98)
    def samples(hh):
        return np.array([-hh + rad * i / k for i in range(k + 1)] + [hh - rad + rad * i / k for i in range(k + 1)])
    Ss = [samples(x) for x in h]
    inner = h - rad
    V, N, I, off = [], [], [], 0
    for a in range(3):
        for sg in (1, -1):
            b, c = (a + 1) % 3, (a + 2) % 3
            gb, gc = np.meshgrid(Ss[b], Ss[c], indexing='ij')
            g = np.zeros(gb.shape + (3,)); g[..., a] = sg * h[a]; g[..., b] = gb; g[..., c] = gc
            g = g.reshape(-1, 3)
            cl = np.clip(g, -inner, inner)
            d = g - cl; d = d / np.maximum(np.linalg.norm(d, axis=1, keepdims=True), 1e-12)
            nb, nc = len(Ss[b]), len(Ss[c])
            for i in range(nb - 1):
                for j in range(nc - 1):
                    p00, p10, p11, p01 = i * nc + j, (i + 1) * nc + j, (i + 1) * nc + j + 1, i * nc + j + 1
                    I += [(off + p00, off + p10, off + p11), (off + p00, off + p11, off + p01)]
            V.append(cl + d * rad); N.append(d); off += len(g)
    return Geom(np.vstack(V), np.vstack(N), I)

def extrude(pts, depth):
    """Polígono convexo extruido a lo largo de Z."""
    pts = np.asarray(pts, float); n = len(pts); c = pts.mean(0); hd = depth / 2
    V, N, I, off = [], [], [], 0
    for z, nz in ((hd, 1), (-hd, -1)):
        V.append([c[0], c[1], z]); V += [[p[0], p[1], z] for p in pts]; N += [[0, 0, nz]] * (n + 1)
        for i in range(n): I.append((off, off + 1 + i, off + 1 + (i + 1) % n))
        off += n + 1
    for i in range(n):
        p, q = pts[i], pts[(i + 1) % n]; e = q - p
        nr = np.array([e[1], -e[0], 0.0])
        if nr[:2] @ (((p + q) / 2) - c) < 0: nr = -nr
        V += [[p[0], p[1], hd], [q[0], q[1], hd], [q[0], q[1], -hd], [p[0], p[1], -hd]]; N += [nr] * 4
        I += [(off, off + 1, off + 2), (off, off + 2, off + 3)]; off += 4
    return Geom(V, N, I)

# ------------------------------------------------------------------ escena
class Node:
    def __init__(s, name, t=(0, 0, 0), R=None):
        s.name = name; s.t = np.array(t, float)
        s.R = np.eye(3) if R is None else np.array(R, float)
        s.children = []; s.parts = []
    def add(s, *c):
        s.children.extend(c); return s
    def part(s, g, m, R=None, t=(0, 0, 0)):
        s.parts.append((g.xf(R, t) if (R is not None or any(t)) else g, m)); return s

def walk(root):
    out = []
    def rec(n, Rp, tp):
        R = Rp @ n.R; t = Rp @ n.t + tp
        out.append((n, R, t))
        for c in n.children: rec(c, R, t)
    rec(root, np.eye(3), np.zeros(3)); return out

def world_bounds(root):
    pts = [g.v @ R.T + t for n, R, t in walk(root) for g, _ in n.parts]
    P = np.vstack(pts); return P.min(0), P.max(0)

def normalize(root, target=0.40):
    """Escala uniforme para que la dimensión mayor = target y centra la caja en el origen."""
    lo, hi = world_bounds(root); s = target / float((hi - lo).max())
    for n, _, _ in walk(root):
        n.t = n.t * s
        n.parts = [(Geom(g.v * s, g.n, g.i, fix=False), m) for g, m in n.parts]
    lo, hi = world_bounds(root); root.t = root.t - (lo + hi) / 2
    return s

# ------------------------------------------------------------------ escritor GLB
def write_glb(path, root, generator='tacnalaptop-glbkit', anims=None):
    nodes, meshes, accs, views, mats, matidx = [], [], [], [], [], {}
    nmap = {}
    binb = bytearray(); used = set()
    def addview(data, target=None):
        while len(binb) % 4: binb.append(0)
        v = dict(buffer=0, byteOffset=len(binb), byteLength=len(data))
        if target: v['target'] = target
        binb.extend(data); views.append(v); return len(views) - 1
    def addacc(**k):
        accs.append(k); return len(accs) - 1
    def addmat(m):
        if m['name'] in matidx: return matidx[m['name']]
        d = {'name': m['name'], 'pbrMetallicRoughness': {'baseColorFactor': [round(x, 5) for x in m['base']],
             'metallicFactor': m['metal'], 'roughnessFactor': m['rough']}}
        if any(m['emis']):
            d['emissiveFactor'] = [round(x, 5) for x in m['emis']]
            if abs(m['estr'] - 1) > 1e-9:
                d['extensions'] = {'KHR_materials_emissive_strength': {'emissiveStrength': m['estr']}}
                used.add('KHR_materials_emissive_strength')
        if m['blend']: d['alphaMode'] = 'BLEND'; d['doubleSided'] = True
        mats.append(d); matidx[m['name']] = len(mats) - 1; return matidx[m['name']]
    def addnode(n):
        idx = len(nodes); nodes.append(None); d = {'name': n.name}; nmap[n.name] = idx
        if n.parts:
            by = {}
            for g, m in n.parts: by.setdefault(m['name'], [m, []])[1].append(g)
            prims = []
            for mn, (m, gs) in by.items():
                g = weld(merge(gs)); assert len(g.v) < 65535
                pos = g.v.astype('<f4'); nor = g.n.astype('<f4')
                nor = (nor / np.linalg.norm(nor, axis=1, keepdims=True)).astype('<f4')
                ind = g.i.astype('<u2').reshape(-1)
                ap = addacc(bufferView=addview(pos.tobytes(), 34962), componentType=5126, count=len(pos), type='VEC3',
                            min=[float(x) for x in pos.min(0)], max=[float(x) for x in pos.max(0)])
                an = addacc(bufferView=addview(nor.tobytes(), 34962), componentType=5126, count=len(nor), type='VEC3')
                ai = addacc(bufferView=addview(ind.tobytes(), 34963), componentType=5123, count=len(ind), type='SCALAR',
                            min=[int(ind.min())], max=[int(ind.max())])
                prims.append({'attributes': {'POSITION': ap, 'NORMAL': an}, 'indices': ai, 'material': addmat(m), 'mode': 4})
            meshes.append({'name': n.name + '_mesh', 'primitives': prims}); d['mesh'] = len(meshes) - 1
        if np.any(n.t != 0): d['translation'] = [float(np.float32(x)) for x in n.t]
        if not np.allclose(n.R, np.eye(3)): d['rotation'] = [float(np.float32(x)) for x in mat2quat(n.R)]
        ch = [addnode(c) for c in n.children]
        if ch: d['children'] = ch
        nodes[idx] = d; return idx
    addnode(root)
    anim_json = []; tcache = {}
    for an in (anims or []):
        samplers, chans = [], []
        for nm, pth, ts, vals in an['channels']:
            k = tuple(np.round(ts, 6))
            if k not in tcache:
                t4 = np.asarray(ts, '<f4')
                tcache[k] = addacc(bufferView=addview(t4.tobytes()), componentType=5126, count=len(t4), type='SCALAR',
                                   min=[float(t4.min())], max=[float(t4.max())])
            v = np.asarray(vals, float)
            if pth == 'rotation': v = v / np.linalg.norm(v, axis=1, keepdims=True)
            out = addacc(bufferView=addview(v.astype('<f4').tobytes()), componentType=5126, count=len(v),
                         type='VEC4' if pth == 'rotation' else 'VEC3')
            samplers.append({'input': tcache[k], 'output': out, 'interpolation': 'LINEAR'})
            chans.append({'sampler': len(samplers) - 1, 'target': {'node': nmap[nm], 'path': pth}})
        anim_json.append({'name': an['name'], 'samplers': samplers, 'channels': chans})
    while len(binb) % 4: binb.append(0)
    js = {'asset': {'version': '2.0', 'generator': generator}, 'scene': 0, 'scenes': [{'nodes': [0]}],
          'nodes': nodes, 'meshes': meshes, 'materials': mats, 'accessors': accs, 'bufferViews': views,
          'buffers': [{'byteLength': len(binb)}]}
    if anim_json: js['animations'] = anim_json
    if used: js['extensionsUsed'] = sorted(used)
    jb = json.dumps(js, separators=(',', ':')).encode()
    jb += b' ' * ((4 - len(jb) % 4) % 4)
    total = 12 + 8 + len(jb) + 8 + len(binb)
    with open(path, 'wb') as f:
        f.write(struct.pack('<4sII', b'glTF', 2, total))
        f.write(struct.pack('<II', len(jb), 0x4E4F534A)); f.write(jb)
        f.write(struct.pack('<II', len(binb), 0x004E4942)); f.write(bytes(binb))
    return total

# ------------------------------------------------------------------ render por software
def _env(rc, style):
    y = rc[:, 1:2]
    if style == 'ice':
        k1 = rc @ (np.array([-0.5, 0.8, 0.6]) / np.linalg.norm([-0.5, 0.8, 0.6]))
        return np.array([0.72, 0.80, 0.92]) * (0.45 + 0.55 * (y * 0.5 + 0.5)) + np.clip(k1, 0, 1)[:, None] ** 10 * 0.9
    if style == 'clay':
        return np.array([0.62, 0.60, 0.57]) * (0.55 + 0.45 * (y * 0.5 + 0.5))
    up = np.clip(y, 0, 1); dn = np.clip(-y, 0, 1)
    col = np.array([0.07, 0.19, 0.34]) * (1 - up - dn) + np.array([0.02, 0.04, 0.10]) * up + np.array([0.01, 0.015, 0.03]) * dn
    k1 = rc @ (np.array([-0.5, 0.8, 0.6]) / np.linalg.norm([-0.5, 0.8, 0.6]))
    k2 = rc @ (np.array([0.9, 0.2, -0.4]) / np.linalg.norm([0.9, 0.2, -0.4]))
    col = col + np.clip(k1, 0, 1)[:, None] ** 14 * np.array([1.0, 1.0, 1.0]) * 1.4
    col = col + np.clip(k2, 0, 1)[:, None] ** 8 * np.array([0.15, 0.45, 1.0]) * 1.0
    return col

def _shade(n, mt, basis, style):
    cam, right, up = basis
    L = lambda x, y, z: (lambda v: v / np.linalg.norm(v))(x * right + y * up + z * cam)
    if style in ('clay', 'ice'):
        lights = [(L(-0.5, 0.8, 0.7), np.array([1.0, 0.97, 0.90]) * 0.85), (L(0.8, 0.2, 0.5), np.array([0.8, 0.85, 1.0]) * 0.30)]
        amb = 0.55 + 0.20 * (n @ up)[:, None]; envk = 0.35 if style == 'clay' else 0.9
    else:
        lights = [(L(-0.5, 0.8, 0.6), np.array([1.0, 0.97, 0.92]) * 2.0), (L(0.9, 0.1, 0.4), np.array([0.35, 0.5, 0.9]) * 0.9),
                  (L(0.2, 0.5, -0.9), np.array([0.2, 0.55, 1.0]) * 1.6)]
        amb = 0.10; envk = 1.7
    base = np.array(mt['base'][:3]); metal, rough = mt['metal'], mt['rough']
    nv = np.clip(n @ cam, 0, 1)[:, None]
    F0 = 0.04 * (1 - metal) + base * metal
    Fr = F0 + (1 - F0) * (1 - nv) ** 5
    diff = np.zeros_like(n) + amb; spec = np.zeros_like(n)
    shin = min(2.0 / max(rough ** 2, 1e-3), 200.0)
    for Ld, Lc in lights:
        diff = diff + Lc * np.clip(n @ Ld, 0, 1)[:, None]
        h = Ld + cam; h = h / np.linalg.norm(h)
        spec = spec + Lc * (np.clip(n @ h, 0, 1)[:, None] ** shin) * (shin + 8) / (8 * np.pi) * 0.25 * Fr
    col = base * (1 - metal) * diff + spec
    r = 2 * nv * n - cam
    rc = np.stack([r @ right, r @ up, r @ cam], -1)
    col = col + _env(rc, style) * Fr * (1 - 0.65 * rough) * envk
    emis = np.array(mt['emis']) * mt['estr']
    col = col + emis
    a = mt['base'][3] + (1 - mt['base'][3]) * 0.6 * (1 - nv[:, 0]) ** 3
    return col, a

def _blur1(x, r, axis):
    k = 2 * r + 1; x = np.moveaxis(x, axis, 0)
    xp = np.concatenate([np.zeros((r + 1,) + x.shape[1:], x.dtype), x, np.zeros((r,) + x.shape[1:], x.dtype)], 0)
    c = np.cumsum(xp, 0, dtype=np.float64)
    return np.moveaxis(((c[k:] - c[:-k]) / k).astype(np.float32), 0, axis)

def _blur(x, r):
    for ax in (0, 1):
        for _ in range(3): x = _blur1(x, r, ax)
    return x

def _tonemap(c, style):
    if style in ('clay', 'ice'): return 1 - np.exp(-c * 1.35)
    return np.clip((c * (2.51 * c + 0.03)) / (c * (2.43 * c + 0.59) + 0.14), 0, 1)

def render(root, size=512, ss=2, az=38, el=24, style='tech', fit=0.84):
    prims = [(g.v @ R.T + t, g.n @ R.T, g.i, m) for n, R, t in walk(root) for g, m in n.parts]
    a, e = math.radians(az), math.radians(el)
    cam = np.array([math.sin(a) * math.cos(e), math.sin(e), math.cos(a) * math.cos(e)])
    right = np.cross(-cam, [0, 1, 0]); right /= np.linalg.norm(right)
    up = np.cross(right, -cam); basis = (cam, right, up)
    allv = np.vstack([p[0] for p in prims])
    sx, sy = allv @ right, allv @ up
    scale = fit * size * ss / max(sx.max() - sx.min(), sy.max() - sy.min())
    cxm, cym = (sx.max() + sx.min()) / 2, (sy.max() + sy.min()) / 2
    N = size * ss
    mlist = []; pr = []
    for v, nn, idx, m in prims:
        if m['name'] not in [x['name'] for x in mlist]: mlist.append(m)
        mi = [x['name'] for x in mlist].index(m['name'])
        P = np.stack([N / 2 + ((v @ right) - cxm) * scale, N / 2 - ((v @ up) - cym) * scale], 1)
        pr.append((P, v @ cam, nn, idx, mi, m['blend']))
    zb = np.full((N, N), -1e9); mid = np.full((N, N), -1, np.int16); nb = np.zeros((N, N, 3), np.float32)

    def cover(P, z, i):
        x0, y0 = P[i[0]]; x1, y1 = P[i[1]]; x2, y2 = P[i[2]]
        area = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0)
        if abs(area) < 1e-9: return None
        mnx = max(int(math.floor(min(x0, x1, x2))), 0); mxx = min(int(math.ceil(max(x0, x1, x2))), N - 1)
        mny = max(int(math.floor(min(y0, y1, y2))), 0); mxy = min(int(math.ceil(max(y0, y1, y2))), N - 1)
        if mnx > mxx or mny > mxy: return None
        px, py = np.meshgrid(np.arange(mnx, mxx + 1) + 0.5, np.arange(mny, mxy + 1) + 0.5)
        w0 = ((x1 - px) * (y2 - py) - (x2 - px) * (y1 - py)) / area
        w1 = ((x2 - px) * (y0 - py) - (x0 - px) * (y2 - py)) / area
        w2 = 1 - w0 - w1
        m = (w0 >= -1e-9) & (w1 >= -1e-9) & (w2 >= -1e-9)
        if not m.any(): return None
        zz = w0 * z[i[0]] + w1 * z[i[1]] + w2 * z[i[2]]
        return mny, mxy, mnx, mxx, w0, w1, w2, m, zz

    glass = []
    for pi_, (P, z, nn, idx, mi, bl) in enumerate(pr):
        for ti, i in enumerate(idx):
            if bl: glass.append((z[i].mean(), pi_, ti)); continue
            c = cover(P, z, i)
            if c is None: continue
            mny, mxy, mnx, mxx, w0, w1, w2, m, zz = c
            m = m & (zz > zb[mny:mxy + 1, mnx:mxx + 1])
            if not m.any(): continue
            zb[mny:mxy + 1, mnx:mxx + 1][m] = zz[m]
            mid[mny:mxy + 1, mnx:mxx + 1][m] = mi
            nb[mny:mxy + 1, mnx:mxx + 1][m] = (w0[m, None] * nn[i[0]] + w1[m, None] * nn[i[1]] + w2[m, None] * nn[i[2]])
    C = np.zeros((N, N, 3), np.float32); A = np.zeros((N, N), np.float32); E = np.zeros((N, N, 3), np.float32)
    for mi, mt in enumerate(mlist):
        m = mid == mi
        if not m.any(): continue
        n = nb[m].astype(float); n /= np.maximum(np.linalg.norm(n, axis=1, keepdims=True), 1e-9)
        n[(n @ cam) < 0] *= -1
        C[m] = _shade(n, mt, basis, style)[0]; A[m] = 1
        E[m] = np.array(mt['emis']) * mt['estr']
    glass.sort(key=lambda g: g[0])
    for _, pi_, ti in glass:
        P, z, nn, idx, mi, _b = pr[pi_]; mt = mlist[mi]; i = idx[ti]
        c = cover(P, z, i)
        if c is None: continue
        mny, mxy, mnx, mxx, w0, w1, w2, m, zz = c
        m = m & (zz > zb[mny:mxy + 1, mnx:mxx + 1])
        if not m.any(): continue
        n = (w0[m, None] * nn[i[0]] + w1[m, None] * nn[i[1]] + w2[m, None] * nn[i[2]])
        n /= np.maximum(np.linalg.norm(n, axis=1, keepdims=True), 1e-9); n[(n @ cam) < 0] *= -1
        col, al = _shade(n, mt, basis, style); al = np.clip(al, 0, 1)
        sc, sa, se = C[mny:mxy + 1, mnx:mxx + 1], A[mny:mxy + 1, mnx:mxx + 1], E[mny:mxy + 1, mnx:mxx + 1]
        sc[m] = col * al[:, None] + sc[m] * (1 - al[:, None]); sa[m] = al + sa[m] * (1 - al)
        se[m] += (np.array(mt['emis']) * mt['estr']) * al[:, None]
    if style != 'clay':                                  # bloom de las zonas emisivas
        bk, ak = (0.9, 1.3) if style == 'tech' else (0.40, 0.55)
        Ec = np.clip(E, 0, 8)
        bloom = 0.55 * _blur(Ec, 3 * ss) + 0.45 * _blur(Ec, 10 * ss) + 0.35 * _blur(Ec, 26 * ss)
        C = C + bloom * bk
        A = np.clip(A + (bloom @ np.array([0.2126, 0.7152, 0.0722], np.float32)) * ak, 0, 1)
    S = C / np.maximum(A[..., None], 1e-4)
    S = lin2srgb(_tonemap(S, style))
    Pm = (S * A[..., None]).reshape(size, ss, size, ss, 3).mean((1, 3)); Aa = A.reshape(size, ss, size, ss).mean((1, 3))
    out = np.clip(Pm / np.maximum(Aa[..., None], 1e-4), 0, 1)
    rgba = np.dstack([out, Aa]); return Image.fromarray((rgba * 255 + 0.5).astype(np.uint8), 'RGBA')
