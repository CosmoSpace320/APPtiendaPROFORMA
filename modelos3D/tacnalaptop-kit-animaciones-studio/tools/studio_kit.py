"""studio_kit.py - extensiones de tacna_glbkit para el kit "studio" (tema Ice Liquid Glass).
- render_view(): mismo render por software que tacna_glbkit.render, pero con encuadre FIJO (sin "zoom que respira"
  entre frames) y estilo 'studio' (iluminación de estudio luminosa para fondo #F1F5FB).
- ground_shadow(): sombra de suelo suave (luz cenital tipo softbox), se atenúa con la altura de cada pieza.
- load_glb(): lee un .glb (de este kit) y devuelve el árbol Node -> renderiza directamente desde el archivo.
- lathe(), tube(): geometría extra (sólidos de revolución, mangueras por curva Bézier).
- save_webp_gif(): exporta bucles Animated WebP (alpha) + GIF de respaldo (sobre #F1F5FB).
"""
import json, struct, math
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from tacna_glbkit import *
from tacna_glbkit import _shade, _blur, _tonemap, _env
import tacna_glbkit as K

BG_ICE = (0xF1, 0xF5, 0xFB)

# ------------------------------------------------------------------ estilo 'studio'
_env_orig, _shade_orig = K._env, K._shade
def _env_studio(rc, style):
    if style != 'studio': return _env_orig(rc, style)
    y = rc[:, 1:2]
    k1 = rc @ (np.array([-0.4, 0.85, 0.5]) / np.linalg.norm([-0.4, 0.85, 0.5]))
    k2 = rc @ (np.array([0.85, 0.35, 0.3]) / np.linalg.norm([0.85, 0.35, 0.3]))
    base = np.array([0.80, 0.86, 0.95]) * (0.55 + 0.45 * (y * 0.5 + 0.5))
    return base + np.clip(k1, 0, 1)[:, None] ** 8 * 1.1 + np.clip(k2, 0, 1)[:, None] ** 12 * np.array([0.6, 0.75, 1.0]) * 0.6

def _shade_studio(n, mt, basis, style):
    if style != 'studio': return _shade_orig(n, mt, basis, style)
    cam, right, up = basis
    L = lambda x, y, z: (lambda v: v / np.linalg.norm(v))(x * right + y * up + z * cam)
    lights = [(L(-0.45, 0.85, 0.6), np.array([1.0, 0.98, 0.94]) * 0.95),     # key softbox
              (L(0.85, 0.25, 0.45), np.array([0.82, 0.88, 1.0]) * 0.40),     # fill frío
              (L(0.1, 0.3, -0.95), np.array([0.85, 0.92, 1.0]) * 0.55)]      # rim
    amb = 0.50 + 0.18 * (n @ up)[:, None]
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
    col = col + _env_studio(rc, style) * Fr * (1 - 0.6 * rough) * 0.95
    col = col + np.array(mt['emis']) * mt['estr']
    a = mt['base'][3] + (1 - mt['base'][3]) * 0.55 * (1 - nv[:, 0]) ** 3
    return col, a

K._env, K._shade = _env_studio, _shade_studio
_shade = _shade_studio

def _tonemap2(c, style):
    if style in ('clay', 'ice', 'studio'): return 1 - np.exp(-c * (1.25 if style == 'studio' else 1.35))
    return _tonemap(c, style)

# ------------------------------------------------------------------ cámara / encuadre fijo
def cam_basis(az, el):
    a, e = math.radians(az), math.radians(el)
    cam = np.array([math.sin(a) * math.cos(e), math.sin(e), math.cos(a) * math.cos(e)])
    right = np.cross(-cam, [0, 1, 0]); right /= np.linalg.norm(right)
    up = np.cross(right, -cam)
    return cam, right, up

def world_points(root):
    return np.vstack([g.v @ R.T + t for n, R, t in walk(root) for g, _ in n.parts])

def span_of(P, az, el, target):
    cam, right, up = cam_basis(az, el)
    d = P - target
    return 2 * max(np.abs(d @ right).max(), np.abs(d @ up).max())

# ------------------------------------------------------------------ render con vista fija
def render_view(root, size, ss, az, el, style, target, span, fit=0.84, bloom=None):
    """target: punto mundial al centro de la imagen; span: tamaño mundial que ocupa fit*size."""
    prims = [(g.v @ R.T + t, g.n @ R.T, g.i, m) for n, R, t in walk(root) for g, m in n.parts]
    cam, right, up = cam_basis(az, el); basis = (cam, right, up)
    N = size * ss; scale = fit * N / span
    cxm, cym = target @ right, target @ up
    mlist = []; pr = []; names = []
    for v, nn, idx, m in prims:
        if m['name'] not in names: names.append(m['name']); mlist.append(m)
        mi = names.index(m['name'])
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
        C[m] = _shade_studio(n, mt, basis, style)[0]; A[m] = 1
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
        col, al = _shade_studio(n, mt, basis, style); al = np.clip(al, 0, 1)
        sc, sa, se = C[mny:mxy + 1, mnx:mxx + 1], A[mny:mxy + 1, mnx:mxx + 1], E[mny:mxy + 1, mnx:mxx + 1]
        sc[m] = col * al[:, None] + sc[m] * (1 - al[:, None]); sa[m] = al + sa[m] * (1 - al)
        se[m] += (np.array(mt['emis']) * mt['estr']) * al[:, None]
    if style != 'clay':
        bk, ak = bloom or ((0.9, 1.3) if style == 'tech' else (0.40, 0.45))
        Ec = np.clip(E, 0, 8)
        bl_ = 0.55 * _blur(Ec, 3 * ss) + 0.45 * _blur(Ec, 10 * ss) + 0.35 * _blur(Ec, 26 * ss)
        C = C + bl_ * bk
        A = np.clip(A + (bl_ @ np.array([0.2126, 0.7152, 0.0722], np.float32)) * ak, 0, 1)
    S = C / np.maximum(A[..., None], 1e-4)
    S = lin2srgb(_tonemap2(S, style))
    Pm = (S * A[..., None]).reshape(size, ss, size, ss, 3).mean((1, 3)); Aa = A.reshape(size, ss, size, ss).mean((1, 3))
    out = np.clip(Pm / np.maximum(Aa[..., None], 1e-4), 0, 1)
    return Image.fromarray((np.dstack([out, Aa]) * 255 + 0.5).astype(np.uint8), 'RGBA')

# ------------------------------------------------------------------ sombra de suelo
def _hull(p):
    p = np.unique(np.round(p, 2), axis=0)
    if len(p) < 3: return p
    p = p[np.lexsort((p[:, 1], p[:, 0]))]
    def half(pts):
        h = []
        for q in pts:
            while len(h) >= 2 and (h[-1][0] - h[-2][0]) * (q[1] - h[-2][1]) - (h[-1][1] - h[-2][1]) * (q[0] - h[-2][0]) <= 0: h.pop()
            h.append(tuple(q))
        return h
    lo, up_ = half(p), half(p[::-1])
    return np.array(lo[:-1] + up_[:-1])

def ground_shadow(root, size, az, el, target, span, ground_y, fit=0.84, strength=0.42, falloff=0.10,
                  color=(22, 46, 98), soft=1.0, ambient=0.18):
    """Sombra cenital: cada pieza proyecta su huella sobre y=ground_y; se aclara con la altura (falloff en m)."""
    cam, right, up = cam_basis(az, el); scale = fit * size / span
    cxm, cym = target @ right, target @ up
    levels = {}
    allg = []
    for n, R, t in walk(root):
        for g, m in n.parts:
            a_m = m['base'][3]
            if a_m < 0.3 or (any(m['emis']) and m['estr'] > 0.5 and m['blend']) or (any(m['emis']) and len(g.v) > 0 and np.ptp(g.v @ R.T, 0).min() < 0.012): continue
            v = g.v @ R.T + t
            h = max(0.0, v[:, 1].min() - ground_y)
            a = strength * math.exp(-h / falloff) * (0.45 if m['blend'] else 1.0)
            if a < 0.01: continue
            q = v.copy(); q[:, 1] = ground_y
            P = np.stack([size / 2 + ((q @ right) - cxm) * scale, size / 2 - ((q @ up) - cym) * scale], 1)
            hp = _hull(P)
            if len(hp) < 3: continue
            levels.setdefault(int(a * 40), []).append(hp); allg.append(P)
    acc = np.zeros((size, size), np.float32)
    for lv, polys in levels.items():
        im = Image.new('L', (size, size), 0); d = ImageDraw.Draw(im)
        for hp in polys: d.polygon([tuple(x) for x in hp], fill=255)
        acc = np.maximum(acc, np.asarray(im, np.float32) / 255 * lv / 40)
    sz = size / 512.0
    hard = Image.fromarray((np.clip(acc, 0, 1) * 255).astype(np.uint8))
    c1 = np.asarray(hard.filter(ImageFilter.GaussianBlur(3 * sz * soft)), np.float32) / 255
    c2 = np.asarray(hard.filter(ImageFilter.GaussianBlur(16 * sz * soft)), np.float32) / 255
    sh = 0.55 * c1 + 0.75 * c2
    if allg and ambient > 0:                                        # oclusión ambiental amplia (elipse)
        P = np.vstack(allg); x0, y0 = P.min(0); x1, y1 = P.max(0)
        im = Image.new('L', (size, size), 0); d = ImageDraw.Draw(im)
        cx, cy, w, h = (x0 + x1) / 2, (y0 + y1) / 2, (x1 - x0) / 2 * 1.05, max((y1 - y0) / 2 * 1.1, 6 * sz)
        d.ellipse([cx - w, cy - h, cx + w, cy + h], fill=int(255 * ambient))
        sh = sh + np.asarray(im.filter(ImageFilter.GaussianBlur(26 * sz)), np.float32) / 255
    sh = np.clip(sh, 0, 0.6)
    out = np.zeros((size, size, 4), np.uint8); out[..., :3] = color; out[..., 3] = (sh * 255).astype(np.uint8)
    return Image.fromarray(out, 'RGBA')

def frame(root, size, ss, az, el, style, target, span, ground_y, fit=0.80, shadow=True, **kw):
    im = render_view(root, size, ss, az, el, style, target, span, fit, kw.pop('bloom', None))
    if not shadow: return im
    sh = ground_shadow(root, size, az, el, target, span, ground_y, fit, **kw)
    return Image.alpha_composite(sh, im)

# ------------------------------------------------------------------ lector .glb -> Node
def load_glb(path):
    raw = open(path, 'rb').read(); jl = struct.unpack_from('<I', raw, 12)[0]
    js = json.loads(raw[20:20 + jl]); bo = 20 + jl; bl = struct.unpack_from('<I', raw, bo)[0]; binb = raw[bo + 8:bo + 8 + bl]
    comp = {'SCALAR': 1, 'VEC2': 2, 'VEC3': 3, 'VEC4': 4}; ct = {5126: '<f4', 5123: '<u2', 5125: '<u4'}
    def acc(i):
        a = js['accessors'][i]; v = js['bufferViews'][a['bufferView']]; c = comp[a['type']]
        arr = np.frombuffer(binb, ct[a['componentType']], a['count'] * c, v.get('byteOffset', 0) + a.get('byteOffset', 0))
        return arr if c == 1 else arr.reshape(-1, c)
    mats = []
    for m in js.get('materials', []):
        p = m.get('pbrMetallicRoughness', {}); b = p.get('baseColorFactor', [1, 1, 1, 1])
        mats.append(dict(name=m.get('name', 'm%d' % len(mats)), base=tuple(float(x) for x in b), metal=float(p.get('metallicFactor', 1)),
                         rough=float(p.get('roughnessFactor', 1)), emis=tuple(float(x) for x in m.get('emissiveFactor', [0, 0, 0])),
                         estr=float(m.get('extensions', {}).get('KHR_materials_emissive_strength', {}).get('emissiveStrength', 1.0)),
                         blend=m.get('alphaMode') == 'BLEND'))
    def mk(i):
        n = js['nodes'][i]
        R = quat2mat(n['rotation']) if 'rotation' in n else np.eye(3)
        if 'scale' in n: R = R @ np.diag(n['scale'])
        nd = Node(n.get('name', 'n%d' % i), t=n.get('translation', [0, 0, 0]), R=R)
        if 'mesh' in n:
            for p in js['meshes'][n['mesh']]['primitives']:
                g = Geom(acc(p['attributes']['POSITION']).astype(float), acc(p['attributes']['NORMAL']).astype(float),
                         acc(p['indices']).astype(np.int64), fix=False)
                nd.parts.append((g, mats[p['material']]))
        for c in n.get('children', []): nd.add(mk(c))
        return nd
    return mk(js['scenes'][js.get('scene', 0)]['nodes'][0]), js

def glb_node_world(js):
    """dict nombre -> (R, t) mundial para cada nodo del glb."""
    out = {}
    def rec(i, Rp, tp):
        n = js['nodes'][i]; R = Rp @ (quat2mat(n['rotation']) if 'rotation' in n else np.eye(3))
        t = Rp @ np.array(n.get('translation', [0, 0, 0]), float) + tp
        out[n.get('name', str(i))] = (R, t)
        for c in n.get('children', []): rec(c, R, t)
    rec(js['scenes'][js.get('scene', 0)]['nodes'][0], np.eye(3), np.zeros(3)); return out

# ------------------------------------------------------------------ geometría extra
def lathe(profile, seg=32, smooth=True):
    """Sólido de revolución sobre eje Y. profile: [(r, y), ...] de abajo hacia arriba."""
    pr = np.asarray(profile, float); n = len(pr)
    th = 2 * np.pi * np.arange(seg) / seg
    # normales 2D del perfil (perpendicular a la tangente, hacia afuera)
    tg = np.gradient(pr, axis=0); nr = np.stack([tg[:, 1], -tg[:, 0]], 1)
    nr /= np.maximum(np.linalg.norm(nr, axis=1, keepdims=True), 1e-12)
    V, N, I = [], [], []
    for j in range(n):
        for t in th:
            V.append([pr[j, 0] * math.cos(t), pr[j, 1], pr[j, 0] * math.sin(t)])
            N.append([nr[j, 0] * math.cos(t), nr[j, 1], nr[j, 0] * math.sin(t)])
    for j in range(n - 1):
        for i in range(seg):
            a, b = j * seg + i, j * seg + (i + 1) % seg
            I += [(a, b, b + seg), (a, b + seg, a + seg)]
    return Geom(V, N, I)

def bezier(p0, p1, p2, p3, n=24):
    s = np.linspace(0, 1, n)[:, None]; p0, p1, p2, p3 = map(np.asarray, (p0, p1, p2, p3))
    return (1 - s) ** 3 * p0 + 3 * (1 - s) ** 2 * s * p1 + 3 * (1 - s) * s ** 2 * p2 + s ** 3 * p3

def tube(path, r, m=10):
    """Tubo a lo largo de una polilínea (transporte paralelo del marco)."""
    P = np.asarray(path, float); n = len(P)
    T = np.gradient(P, axis=0); T /= np.linalg.norm(T, axis=1, keepdims=True)
    a = np.array([0, 1, 0]) if abs(T[0] @ [0, 1, 0]) < .9 else np.array([1, 0, 0])
    U = np.cross(T[0], a); U /= np.linalg.norm(U); frames = []
    for k in range(n):
        if k: U = U - (U @ T[k]) * T[k]; U /= np.linalg.norm(U)
        frames.append((U, np.cross(T[k], U)))
    V, N, I = [], [], []
    ph = 2 * np.pi * np.arange(m) / m
    for k in range(n):
        U, W = frames[k]
        for p in ph:
            d = math.cos(p) * U + math.sin(p) * W; V.append(P[k] + r * d); N.append(d)
    for k in range(n - 1):
        for j in range(m):
            a_, b_ = k * m + j, k * m + (j + 1) % m
            I += [(a_, b_, b_ + m), (a_, b_ + m, a_ + m)]
    return Geom(V, N, I)

# ------------------------------------------------------------------ export animado
def save_webp_gif(frames, webp_path, gif_path, total_ms=3000, bg=BG_ICE):
    n = len(frames)
    dur = [int(round((i + 1) * total_ms / n)) - int(round(i * total_ms / n)) for i in range(n)]   # suma exacta = total
    frames[0].save(webp_path, save_all=True, append_images=frames[1:], duration=dur, loop=0,
                   quality=80, method=6, lossless=False, alpha_quality=90)
    flat = []
    for f in frames:
        b = Image.new('RGBA', f.size, bg + (255,)); b.alpha_composite(f); flat.append(b.convert('RGB'))
    strip = Image.new('RGB', (flat[0].width, flat[0].height * 4))
    for k, i in enumerate((0, n // 4, n // 2, 3 * n // 4)): strip.paste(flat[i], (0, k * flat[0].height))
    pal = strip.quantize(255, method=Image.Quantize.MEDIANCUT)
    q = [f.quantize(palette=pal, dither=Image.Dither.NONE) for f in flat]
    gd = [int(round((i + 1) * total_ms / n / 10)) * 10 - int(round(i * total_ms / n / 10)) * 10 for i in range(n)]
    q[0].save(gif_path, save_all=True, append_images=q[1:], duration=gd, loop=0, optimize=False, disposal=1)
