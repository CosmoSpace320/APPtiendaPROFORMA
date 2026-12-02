"""build_anim_ui.py - 4 animaciones ligeras Animated WebP (RGBA transparente) para TacnaLaptop.
Render 3D por software (NumPy + Pillow) a 2x y reducción con LANCZOS. Bucles perfectos (todo es periódico en T).
Uso: python build_anim_ui.py <carpeta_salida>
"""
import os, sys, math, zipfile, json
import numpy as np
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, HERE)
_argv = sys.argv[:]; sys.argv = sys.argv[:1]
from studio_kit import *
import build_nuevos as bn
sys.argv = _argv
from PIL import Image, ImageSequence, ImageDraw, ImageFont
PI = math.pi; D = math.radians

# ------------------------------------------------ paleta TacnaLaptop (UI)
def EM(name, hx, base, s, alpha=1.0): return mat(name, base, 0.0, 0.45, alpha=alpha, emis=hx, strength=s)
PEARL = mat('u_pearl', '#F1F5FB', 0.0, .55)
SLATE = mat('u_slate', '#E2E8F0', 0.0, .60)
SLATE2 = mat('u_slate2', '#CBD5E1', 0.0, .60)
DARK = mat('u_chasis', '#1E293B', 0.15, .55)
DARK2 = mat('u_chasis2', '#334155', 0.15, .55)
GLASS = mat('u_glass', '#C7D2FE', .05, .08, alpha=.26)
GLASS2 = mat('u_glass2', '#BAE6FD', .05, .08, alpha=.30)
GOLD = mat('u_gold', '#E5C46B', .6, .4)
OAK = mat('u_roble', '#D9B98C', 0.0, .62); OAK2 = mat('u_roble_canto', '#C49A68', 0.0, .62)
VIO = EM('u_violeta', '#8B5CF6', '#5B3BB0', 1.8); IND = EM('u_indigo', '#6366F1', '#3F42B8', 1.8); CYA = EM('u_cian', '#38BDF8', '#1C7FB0', 1.8)
SPARK = EM('u_spark', '#E0F2FE', '#CFE6F7', 1.6)
Y_MOR = mat('y_morado', '#742284', 0.05, .45); Y_MORe = EM('y_morado_luz', '#742284', '#5A1A67', 0.6)
Y_TUR = EM('y_turquesa', '#00D2B8', '#00A891', 1.9)
Y_SP = mat('y_brillo', '#FFFFFF', 0.0, .3); Y_SP2 = mat('y_brillo_tur', '#7FF5E4', 0.0, .3)
WHITE = mat('u_blanco', '#FFFFFF', 0.0, .35, emis='#FFFFFF', strength=.7)

def walkmap(r): return {n.name: n for n, _, _ in walk(r)}
def remember(r):
    for n, _, _ in walk(r): n._R0, n._t0 = n.R.copy(), n.t.copy()
def S(s): return np.eye(3) * s
def ease_out(t, T, k):              # 1 = pieza afuera, 0 = encajada; periódica y suave
    c = 0.5 + 0.5 * math.cos(2 * PI * (t / T - k))
    return c ** 3

def fan(name, R_, mblade, mring, mhub, blades=7):
    f = Node(name)
    f.part(torus(R_, R_ * .09, 36, 6), mring, R=rx(PI / 2))
    for b in range(blades):
        a = 2 * PI * b / blades
        f.part(box(R_ * .8, R_ * .30, R_ * .05), mblade, R=rz(a) @ rx(D(22)), t=(R_ * .45 * math.cos(a), R_ * .45 * math.sin(a), 0))
    f.part(cyl(R_ * .22, R_ * .22, R_ * .12, 18), mhub, R=rx(PI / 2))
    return f

# ================================================= 1. cargando_armador
def scene_armador(T):
    r = Node('armador'); W, H, Dp = .26, .30, .20
    r.part(rbox(W + .03, .018, Dp + .03, .008, 2), SLATE, t=(0, .009, 0))
    cs = Node('case', t=(0, .018, 0)); r.add(cs)
    for sx in (-1, 1):
        for sz in (-1, 1): cs.part(rbox(.012, H, .012, .004, 1), SLATE2, t=(sx * W / 2, H / 2, sz * Dp / 2))
    for sz in (-1, 1): cs.part(rbox(W + .012, .012, .012, .004, 1), SLATE2, t=(0, H, sz * Dp / 2))
    for sx in (-1, 1): cs.part(rbox(.012, .012, Dp, .004, 1), SLATE2, t=(sx * W / 2, H, 0))
    cs.part(box(W - .01, H - .01, .006), DARK, t=(0, H / 2, -Dp / 2 + .006))                      # placa base
    cs.part(box(.004, H - .012, Dp - .012), GLASS, t=(W / 2, H / 2, 0))                        # vidrio lateral
    cs.part(box(W - .012, H - .012, .003), GLASS, t=(0, H / 2, Dp / 2))                        # vidrio frontal
    cs.part(box(W - .03, .003, .003), VIO, t=(0, H - .012, Dp / 2 + .003))
    # zócalos (dónde encaja cada pieza)
    sock = [('cpu', (-.05, .20, -Dp / 2 + .012)), ('ram', (.055, .20, -Dp / 2 + .012)), ('fan', (0, .085, -Dp / 2 + .012))]
    cs.part(box(.06, .06, .004), DARK2, t=(-.05, .20, -Dp / 2 + .010)); cs.part(box(.03, .13, .004), DARK2, t=(.055, .20, -Dp / 2 + .010))
    cs.part(box(.12, .12, .004), DARK2, t=(0, .085, -Dp / 2 + .010))
    cpu = Node('cpu'); cpu.part(rbox(.052, .052, .010, .004, 1), DARK2, t=(0, 0, .005)); cpu.part(box(.034, .034, .004), GOLD, t=(0, 0, .012))
    cpu.part(box(.016, .016, .003), CYA, t=(0, 0, .0145))
    ram = Node('ram'); ram.part(rbox(.022, .125, .026, .004, 1), DARK2, t=(0, 0, .013)); ram.part(box(.024, .12, .006), VIO, t=(0, 0, .029))
    for k in range(6): ram.part(box(.0246, .012, .002), IND, t=(0, -.05 + k * .02, .0315))
    fn = Node('fan_case'); fn.part(rbox(.11, .11, .016, .006, 1), SLATE2, t=(0, 0, .008))
    fb = fan('fan_rot', .046, PEARL, CYA, DARK2, 7); fb.t = np.array([0, 0, .018]); fn.add(fb)
    out = dict(cpu=(np.array([-.13, .17, .15]), 0.0), ram=(np.array([.12, .16, .17]), 1 / 3), fan=(np.array([0, -.03, .22]), 2 / 3))
    for nd, (nm, pos) in zip((cpu, ram, fn), sock): nd.t = np.array(pos); cs.add(nd)
    remember(r); N = walkmap(r); v0 = VIO['estr']
    def update(t):
        for nm in ('cpu', 'ram', 'fan_case'):
            key = 'fan' if nm == 'fan_case' else nm; off, k = out[key]; e = ease_out(t, T, k)
            N[nm].t = N[nm]._t0 + off * e + np.array([0, .006 * math.sin(2 * PI * (t / T - k)), 0]) * e
            N[nm].R = ry(D(25) * e) @ rx(D(-15) * e)
        N['fan_rot'].R = rz(-2 * PI * 2 * t / T)
    return dict(root=r, update=update, cam=(38, 26), size=(360, 360), frames=60, fit=.84)

# ================================================= 2. yape_exito
def scene_yape(T):
    """Medalla fija; las 2 ondas expansivas y las partículas viven en el suelo (rectángulo animado pequeño -> WebP ligero)."""
    r = Node('yape_exito')
    med = Node('medal', t=(0, .185, 0)); r.add(med)
    med.part(cyl(.13, .13, .02, 64), GLASS2, R=rx(PI / 2))
    med.part(torus(.13, .009, 72, 10), Y_TUR, R=rx(PI / 2))
    med.part(cyl(.095, .095, .026, 56), Y_MOR, R=rx(PI / 2))
    med.part(torus(.097, .003, 64, 6), Y_MORe, R=rx(PI / 2), t=(0, 0, .013))
    for sg in (1, -1):
        med.part(rbox(.036, .016, .012, .006, 2), WHITE, R=rz(D(-45 * sg)), t=(-.022 * sg, -.008, .016 * sg))
        med.part(rbox(.078, .016, .012, .006, 2), WHITE, R=rz(D(47 * sg)), t=(.016 * sg, .012, .016 * sg))
    med.part(cyl(.006, .006, .03, 12), SLATE2, t=(0, -.148, 0))
    r.part(cyl(.07, .075, .012, 48), SLATE, t=(0, .006, 0)); r.part(torus(.072, .0025, 48, 4), Y_TUR, t=(0, .0125, 0))
    waves = Node('waves', t=(0, .004, 0)); r.add(waves); wm = []
    for k in range(2):
        m = mat('y_onda_%d' % k, '#3FE6D0', 0.0, .35, alpha=.6); wm.append(m)
        w = Node('wave_%d' % k); waves.add(w); w.part(torus(.1, .0035, 72, 5), m)
    sp = Node('sparks'); r.add(sp)
    for k in range(8):
        a = 2 * PI * k / 8 + .2; rr = .10 + .02 * (k % 3)
        s = Node('spark_%d' % k, t=(rr * math.cos(a), .008, rr * math.sin(a))); sp.add(s)
        s.part(octa(.007, .012, .007), Y_SP if k % 2 else Y_SP2)
    remember(r); N = walkmap(r)
    def update(t):
        p = 2 * PI * t / T
        for k in range(2):
            f = (t / T + k / 2) % 1.0
            N['wave_%d' % k].R = S(.8 + .75 * f)
            a = .75 * math.sin(PI * f) ** 1.6
            wm[k]['base'] = wm[k]['base'][:3] + (max(a, .001),)
        for k in range(8):
            f = (t / T + k / 8) % 1.0                                   # partículas que suben y se desvanecen
            N['spark_%d' % k].t = N['spark_%d' % k]._t0 + [0, .024 * f, 0]
            N['spark_%d' % k].R = ry(p) @ S(max(math.sin(PI * f), .02))
    return dict(root=r, update=update, cam=(18, 16), size=(360, 360), frames=60, fit=.82, static_shadow=True, shadow_k=0.0, bloom=(0.28, 0.08))

# ================================================= 3. carrito_vacio
def scene_carrito(T):
    r = Node('carrito_vacio')
    bx = Node('box', t=(0, .075, 0)); r.add(bx); Sb, Hb = .17, .12; h = Sb / 2
    bx.part(box(Sb, .005, Sb), SLATE2, t=(0, .0025, 0))
    for sx in (-1, 1):
        for sz in (-1, 1): bx.part(rbox(.009, Hb, .009, .003, 1), SLATE, t=(sx * (h - .0045), Hb / 2, sz * (h - .0045)))
    for ax, sg in ((0, 1), (0, -1), (2, 1), (2, -1)):
        d = [Sb - .008] * 3; d[1] = Hb - .006; d[ax] = .004; tt = [0, Hb / 2, 0]; tt[ax] = sg * (h - .003)
        bx.part(box(*d), GLASS, t=tuple(tt))
    for sz in (-1, 1): bx.part(rbox(Sb, .009, .009, .003, 1), SLATE, t=(0, Hb, sz * (h - .0045)))
    for sx in (-1, 1): bx.part(rbox(.009, .009, Sb, .003, 1), SLATE, t=(sx * (h - .0045), Hb, 0))
    for k, (ax, sg, ang) in enumerate(((2, 1, 125), (0, 1, 115))):      # dos solapas abiertas (semiabierta)
        fl = Node('flap_%d' % k, t=(0, Hb, sg * h) if ax == 2 else (sg * h, Hb, 0), R=rx(sg * D(ang)) if ax == 2 else rz(-sg * D(ang))); bx.add(fl)
        if ax == 2: fl.part(box(Sb - .01, .004, .075), GLASS, t=(0, 0, -sg * .0375)); fl.part(box(Sb - .01, .007, .007), SLATE, t=(0, 0, -sg * .072))
        else: fl.part(box(.075, .004, Sb - .01), GLASS, t=(-sg * .0375, 0, 0)); fl.part(box(.007, .007, Sb - .01), SLATE, t=(-sg * .072, 0, 0))
    orb = Node('orbit', t=(0, .15, 0)); r.add(orb)
    mg = Node('magnifier', t=(.17, 0, 0)); orb.add(mg)
    lens = Node('lens'); mg.add(lens)
    lens.part(torus(.035, .006, 40, 8), DARK2, R=rx(PI / 2)); lens.part(cyl(.033, .033, .003, 36), GLASS2, R=rx(PI / 2))
    lens.part(torus(.03, .0018, 36, 4), CYA, R=rx(PI / 2), t=(0, 0, .004))
    lens.part(rbox(.012, .05, .012, .005, 2), DARK2, R=rz(D(40)), t=(.032, -.043, 0))
    lens.part(octa(.007, .012, .007), SPARK, t=(-.012, .012, .006))
    for k in range(3):
        s = Node('spark_%d' % k, t=(.04 * math.cos(2 * PI * k / 3), .03 + .02 * k, .04 * math.sin(2 * PI * k / 3))); bx.add(s)
        s.part(octa(.006, .011, .006), CYA if k else SPARK)
    remember(r); N = walkmap(r); az = 36
    def update(t):
        p = 2 * PI * t / T
        pass                                                      # caja suspendida fija (peso): flota sobre su sombra
        N['orbit'].R = ry(p)
        N['lens'].R = ry(-p) @ ry(D(az))                       # la lupa siempre mira a cámara
        N['magnifier'].t = N['magnifier']._t0 + [0, .015 * math.sin(2 * p), 0]
        for k in range(3):
            N['spark_%d' % k].t = N['spark_%d' % k]._t0 + [0, Hb + .02 + .01 * math.sin(p + k), 0]
            N['spark_%d' % k].R = ry(p) @ S(.4 + .8 * (0.5 + 0.5 * math.sin(p + 2 * PI * k / 3)))
    return dict(root=r, update=update, cam=(az, 22), size=(360, 360), frames=72, fit=.84, static_shadow=True)

# ================================================= 4. hero_tienda
def scene_hero(T):
    r = Node('hero_tienda')
    r.part(rbox(.62, .022, .30, .008, 2), OAK, t=(0, -.011, 0))
    r.part(box(.616, .004, .296), OAK2, t=(0, -.024, 0))
    for sx in (-1, 1):
        for sz in (-1, 1): r.part(rbox(.022, .06, .022, .006, 1), OAK2, t=(sx * .28, -.055, sz * .12))
    lap = Node('laptop', t=(-.14, 0, .01), R=ry(D(18))); r.add(lap)
    lap.part(rbox(.22, .012, .15, .004, 2), SLATE, t=(0, .006, 0))
    for rr in range(4):
        for c in range(11): lap.part(box(.015, .0015, .011, skip=('-y',)), SLATE2, t=(-.085 + c * .017, .0125, -.045 + rr * .015))
    lap.part(rbox(.06, .0012, .035, .003, 1), SLATE2, t=(0, .0122, .045))
    lid = Node('lid', t=(0, .012, -.072), R=rx(D(-105))); lap.add(lid)
    lid.part(rbox(.22, .007, .145, .003, 2), SLATE, t=(0, .0035, .0725))
    lid.part(box(.205, .0012, .128, skip=('+y',)), DARK, t=(0, -.0006, .0725))
    for i, (hgt, m) in enumerate(((.04, VIO), (.06, IND), (.05, CYA), (.075, VIO), (.055, IND))):
        lid.part(box(.018, .0012, hgt, skip=('+y',)), m, t=(-.05 + i * .025, -.0016, .025 + hgt / 2))
    tw = Node('tower', t=(.17, 0, -.02)); r.add(tw); TW, TH, TD = .13, .27, .23
    tw.part(rbox(TW, TH, TD, .008, 2), DARK, t=(0, TH / 2, 0))
    tw.part(box(.003, TH - .02, TD - .02), mat('u_vidrio_oscuro', '#64748B', .05, .08, alpha=.35), t=(TW / 2 + .001, TH / 2, 0))
    tw.part(box(.0012, TH - .03, .003), CYA, t=(TW / 2 + .0002, TH / 2, TD / 2 - .015))
    tw.part(box(TW - .015, TH - .02, .004), DARK2, t=(0, TH / 2, TD / 2 + .001))
    for k, (y, m) in enumerate(((.205, VIO), (.135, IND), (.065, CYA))):
        f = fan('fan_%d' % k, .03, SLATE2, m, DARK2, 7); f.t = np.array([0, y, TD / 2 + .006]); tw.add(f)
    for k, (y, m) in enumerate(((.20, VIO), (.135, IND), (.07, CYA))):   # brillo interior a través del vidrio
        tw.part(box(.0012, .016, .14), m, t=(TW / 2 + .0002, y, -.005))
    remember(r); N = walkmap(r)
    def update(t):
        for k in range(3): N['fan_%d' % k].R = rz(-2 * PI * (k + 2) * t / T)
    return dict(root=r, update=update, cam=(32, 24), size=(512, 320), frames=72, fit=.92)

SCENES = [('anim_cargando_armador', scene_armador, 2.5), ('anim_yape_exito', scene_yape, 2.5),
          ('anim_carrito_vacio', scene_carrito, 3.0), ('anim_hero_tienda', scene_hero, 3.0)]

# ------------------------------------------------ render + export
def render_scene(sc, T, ss=2, idx=None):
    root, upd = sc['root'], sc['update']; az, el = sc['cam']; W, H = sc['size']; nf = sc['frames']
    pts = []
    for k in range(0, nf, 4): upd(k / nf * T); pts.append(world_points(root))
    P = np.vstack(pts); lo, hi = P.min(0), P.max(0); tgt = (lo + hi) / 2
    big = max(W, H) * ss
    cam, right, up = cam_basis(az, el); d = P - tgt
    sx, sy = 2 * np.abs(d @ right).max(), 2 * np.abs(d @ up).max()
    span = max(sx, sy * max(W, H) / H) * 1.06            # que quepa en el recorte W x H
    tgt = tgt - up * (sy * 0.03)
    frames = []; sh = None
    for k in (range(nf) if idx is None else idx):
        t = k / nf * T; upd(t)
        if sc.get('static_shadow'):                              # sombra calculada una vez (zonas quietas idénticas)
            if k == 0 or sh is None:
                upd(0); sh = ground_shadow(root, big, az, el, tgt, span, lo[1], sc['fit'], strength=.36 * sc.get('shadow_k', 1), ambient=.14 * sc.get('shadow_k', 1), soft=2.2); upd(t)
            im = Image.alpha_composite(sh, render_view(root, big, 1, az, el, 'studio', tgt, span, sc['fit'], sc.get('bloom', (0.30, 0.35))))
        else:
            im = frame(root, big, 1, az, el, 'studio', tgt, span, lo[1], fit=sc['fit'], bloom=sc.get('bloom', (0.30, 0.35)), strength=.36, ambient=.14, soft=2.2)
        if H != W:
            y0 = (big - H * ss) // 2; im = im.crop((0, y0, big, y0 + H * ss)) if W > H else im
        im = im.resize((W, H), Image.Resampling.LANCZOS)
        a = np.array(im); a[a[..., 3] < 3] = 0                  # RGB a cero bajo alpha 0 -> comprime mejor
        frames.append(Image.fromarray(a, 'RGBA'))
    return frames

def stabilize(frames, tol=3):
    """Píxeles que casi no cambian se copian EXACTOS del frame anterior -> el WebP solo guarda lo que se mueve."""
    A = [np.array(f).astype(np.int16) for f in frames]; out = [A[0]]
    for a in A[1:]:
        b = a.copy(); same = np.abs(a - out[-1]).max(-1) <= tol; b[same] = out[-1][same]; out.append(b)
    return [Image.fromarray(x.astype(np.uint8), 'RGBA') for x in out]

def save_webp(frames, path, quality=85, method=6):
    n = len(frames)
    frames[0].save(path, save_all=True, append_images=frames[1:], duration=42, loop=0, quality=quality, method=method,
                   lossless=False, alpha_quality=60, kmin=n - 1, kmax=n)

def verify(path, expected):
    im = Image.open(path); ok = im.is_animated and im.n_frames >= 60 and im.n_frames == expected and im.mode == 'RGBA'
    fr = [np.asarray(f.convert('RGBA'), float) for f in ImageSequence.Iterator(im)]
    pm = [np.dstack([f[..., :3] * f[..., 3:] / 255, f[..., 3]]) for f in fr]
    d = [np.abs(pm[(i + 1) % len(pm)] - pm[i]).mean() for i in range(len(pm))]
    seam, med, mx = d[-1], float(np.mean(d[:-1])), float(max(d[:-1]))
    kb = os.path.getsize(path) / 1024
    return dict(archivo=os.path.basename(path), animado=bool(im.is_animated), frames=im.n_frames, size=im.size, kb=round(kb, 1),
                salto_ultimo_a_primero=round(seam, 3), cambio_medio=round(med, 3), cambio_max=round(mx, 3),
                ok=bool(ok and kb < 300 and seam <= mx * 1.15 + 0.05))

def main(out):
    os.makedirs(out, exist_ok=True); report = []; keyframes = []
    only = [a for a in sys.argv[2:] if a.startswith('anim_')]
    for name, fn, T in SCENES:
        if only and name not in only:
            if os.path.isfile(os.path.join(out, name + '.webp')):
                im = Image.open(os.path.join(out, name + '.webp')); fr_ = [f.convert('RGBA').copy() for f in ImageSequence.Iterator(im)]
                v = verify(os.path.join(out, name + '.webp'), len(fr_)); report.append(v); keyframes.append((name, fr_[len(fr_) // 3]))
            continue
        sc = fn(T); frames = render_scene(sc, T); p = os.path.join(out, name + '.webp')
        frames = stabilize(frames); q = 85
        save_webp(frames, p, q, method=4)                       # búsqueda rápida de calidad (method 4)
        while os.path.getsize(p) > 290 * 1024 and q > 60:
            q -= 3; save_webp(frames, p, q, method=4)
        save_webp(frames, p, q, method=6)                       # guardado final con method=6
        print(name, 'quality', q, flush=True)
        v = verify(p, sc['frames']); v['quality'] = q; report.append(v); print(v)
        keyframes.append((name, frames[len(frames) // 3]))
    # preview 2x2
    cw, ch, mg = 512, 360, 20
    pv = Image.new('RGBA', (2 * cw + 3 * mg, 2 * (ch + 30) + 3 * mg), (0xF1, 0xF5, 0xFB, 255)); d = ImageDraw.Draw(pv)
    try: F = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf', 13)
    except Exception: F = ImageFont.load_default()
    for i, (name, im) in enumerate(keyframes):
        x = mg + (i % 2) * (cw + mg); y = mg + (i // 2) * (ch + 30 + mg)
        d.rounded_rectangle([x, y, x + cw, y + ch], 18, fill=(255, 255, 255, 205), outline=(255, 255, 255, 255))
        pv.alpha_composite(im, (x + (cw - im.width) // 2, y + (ch - im.height) // 2))
        r_ = report[i]; d.text((x + 6, y + ch + 6), '%s.webp  ·  %dx%d  ·  %d frames  ·  %.0f KB' % (name, r_['size'][0], r_['size'][1], r_['frames'], r_['kb']), fill=(51, 65, 85), font=F)
    pv.convert('RGB').save(os.path.join(out, 'preview_animaciones.png'))
    json.dump(report, open(os.path.join(out, 'verificacion.json'), 'w'), indent=2, ensure_ascii=False)
    return report

if __name__ == '__main__':
    main(os.path.abspath(sys.argv[1] if len(sys.argv) > 1 else 'anim_ui'))
