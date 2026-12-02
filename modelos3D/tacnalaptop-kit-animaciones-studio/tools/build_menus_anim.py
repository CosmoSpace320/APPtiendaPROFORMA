"""build_menus_anim.py - animaciones glTF (bucle 4 s) para los 5 .glb extras + 5 íconos 3D (tema Ice).
Uso: python build_menus_anim.py [carpeta_salida]   (requiere build_nuevos.py y tacna_glbkit.py al lado)
"""
import os, sys, json, math, struct
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
OUT = os.path.abspath(sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, '..'))
sys.argv = sys.argv[:1] + [OUT]
import build_nuevos as bn
from tacna_glbkit import *
D = math.radians; PI = math.pi

# ---- contraste para fondo claro #F1F5FB: metales menos "agujero negro", cristal más tintado/opaco
bn.TI2 = mat('ti_slate', '#26364D', .75, .25)
bn.TI3 = mat('ti_edge', '#4A648C', .80, .30)
bn.GL = mat('glass_dark', '#16294A', .10, .06, alpha=.40)
bn.GL2 = mat('glass_dark_light', '#16294A', .10, .06, alpha=.22)

# ===================================================== animaciones
def find(root, name):
    for n, _, _ in walk(root):
        if n.name == name: return n
    raise KeyError(name)

def spin(root, name, turns=1):
    """Giro completo(s) alrededor del eje Y local (compuesto con la rotación base del nodo)."""
    nd = find(root, name); k = 8 * abs(turns) + 1; ts = np.linspace(0, 4, k); qs = []; prev = None
    for t in ts:
        q = mat2quat(nd.R @ ry(2 * PI * turns * t / 4))
        if prev is not None and q @ prev < 0: q = -q
        qs.append(q); prev = q
    return (name, 'rotation', ts, qs)

def pulse(root, name, amp, phase=0.0, n=17):
    ts = np.linspace(0, 4, n); s = 1 + amp * np.sin(2 * PI * (ts / 4 - phase))
    return (name, 'scale', ts, [[x, x, x] for x in s])

def bob(root, name, amp, n=17):
    nd = find(root, name); ts = np.linspace(0, 4, n)
    return (name, 'translation', ts, [nd.t + np.array([0, amp * math.sin(2 * PI * t / 4), 0]) for t in ts])

def clip(chs): return [dict(name='ciclo_4s', channels=chs)]

def anim_for(name, r):
    if name == 'nucleo_carga': return clip([spin(r, 'ring_outer', 1), spin(r, 'ring_inner', -1), pulse(r, 'core', .05)])
    if name == 'flota_hardware': return clip([bob(r, 'floating_items', .012), spin(r, 'fan_left', 2), spin(r, 'fan_right', 2), spin(r, 'ring_tilt_spin', 1)])
    if name == 'caja_pedido': return clip([bob(r, 'beacon', .010), spin(r, 'beacon_ring', 1)])
    if name == 'consola_admin': return clip([spin(r, 'shield', 1), pulse(r, 'halo_ring', .12)])
    if name == 'router_senal': return clip([pulse(r, 'wave_%d' % k, .14, phase=k / 3.0) for k in (1, 2, 3)])

def validate_anim(path):
    err = []; raw = open(path, 'rb').read(); jl = struct.unpack_from('<I', raw, 12)[0]
    js = json.loads(raw[20:20 + jl]); bo = 20 + jl; bl = struct.unpack_from('<I', raw, bo)[0]; binb = raw[bo + 8:bo + 8 + bl]
    if not js.get('animations'): return ['sin animaciones'], 0
    comp = {'SCALAR': 1, 'VEC3': 3, 'VEC4': 4}
    def acc(i):
        a = js['accessors'][i]; v = js['bufferViews'][a['bufferView']]; c = comp[a['type']]
        arr = np.frombuffer(binb, '<f4', a['count'] * c, v['byteOffset'])
        return a, (arr if c == 1 else arr.reshape(-1, c))
    dur = 0
    for an in js['animations']:
        for ch in an['channels']:
            sm = an['samplers'][ch['sampler']]; tg = ch['target']
            if tg['node'] >= len(js['nodes']): err.append('nodo destino inválido'); continue
            if tg['path'] not in ('translation', 'rotation', 'scale'): err.append('path inválido')
            ai, t = acc(sm['input']); ao, v = acc(sm['output'])
            if sm['interpolation'] != 'LINEAR': err.append('interpolación no soportada por el validador')
            if len(t) != len(v): err.append('input/output con distinto count')
            if np.any(np.diff(t) <= 0) or t[0] != 0: err.append('tiempos no crecientes o no inician en 0')
            if not (np.float32(ai['min'][0]) == t.min() and np.float32(ai['max'][0]) == t.max()): err.append('min/max de tiempos no exactos')
            if tg['path'] == 'rotation':
                if abs(np.linalg.norm(v, axis=1) - 1).max() > 1e-4: err.append('cuaterniones no unitarios')
                same = np.allclose(v[0], v[-1], atol=1e-5) or np.allclose(v[0], -v[-1], atol=1e-5)   # q y -q = misma rotación
            else: same = np.allclose(v[0], v[-1], atol=1e-5)
            if not same: err.append('el último frame no coincide con el primero (salto en el bucle)')
            if np.abs(np.diff(v, axis=0)).max() > 1.0: err.append('salto brusco entre keyframes')
            dur = max(dur, float(t[-1]))
    if abs(dur - 4.0) > 1e-6: err.append('duración %.3f != 4.0' % dur)
    return err, dur

# ===================================================== íconos 3D (tema Ice)
IGL = mat('ice_glass', '#8FC1F2', .10, .05, alpha=.38); IGL2 = mat('ice_glass_soft', '#8FC1F2', .10, .05, alpha=.22)
IBL = bn.EM('i_blue', '#1D63FF', '#0A1F5C', 1.9); ICY = bn.EM('i_cyan', '#38BDF8', '#0B3550', 1.6); IEM = bn.EM('i_emerald', '#059669', '#03261C', 1.8)
IEMh = bn.EM('i_emerald_hot', '#059669', '#03261C', 2.6); IBLh = bn.EM('i_blue_hot', '#1D63FF', '#0A1F5C', 2.6)
PEARL = mat('i_pearl', '#F1F5FB', .10, .35); TIm = mat('i_ti', '#1B2638', .75, .25); TIm2 = mat('i_ti2', '#2C3E5A', .75, .28)
CRE, GRA, MEN = bn.CREMA, bn.GRAF, bn.MENTA

def icon_catalogo():
    r = Node('icon_catalogo'); y0 = .022
    r.part(rbox(.32, .022, .24, .009, 3), TIm, t=(0, .011, 0))
    W, H, Dp = .26, .20, .18; cy = y0 + H / 2
    for sx in (-1, 1):
        for sz in (-1, 1): r.part(box(.012, H, .012), TIm2, t=(sx * (W / 2 - .006), cy, sz * (Dp / 2 - .006)))
    for sz in (-1, 1): r.part(box(W, .012, .012), TIm2, t=(0, y0 + H - .006, sz * (Dp / 2 - .006)))
    for sx in (-1, 1): r.part(box(.012, .012, Dp - .024), TIm2, t=(sx * (W / 2 - .006), y0 + H - .006, 0))
    r.part(box(W - .012, H - .012, .003), IGL2, t=(0, cy, -Dp / 2 + .006)); r.part(box(.003, H - .012, Dp - .012), IGL2, t=(-W / 2 + .006, cy, 0))
    r.part(box(.003, H - .012, Dp - .012), IGL2, t=(W / 2 - .006, cy, 0)); r.part(box(W - .012, .003, Dp - .012), IGL2, t=(0, y0 + H - .006, 0))
    r.part(box(W - .02, .004, Dp - .02), IGL, t=(0, y0 + .095, 0))
    r.part(rbox(.10, .026, .06, .008, 2), TIm, t=(-.06, y0 + .013, .02))
    for x in (-.078, -.042): r.part(cyl(.018, .018, .002, 20), ICY, t=(x, y0 + .0265, .02))
    r.part(box(.09, .003, .002), IBLh, t=(-.06, y0 + .006, .0505))
    for z in (0.0, -.035): r.part(box(.07, .03, .005), TIm2, t=(.07, y0 + .015, z)); r.part(box(.06, .004, .0052), ICY, t=(.07, y0 + .029, z))
    r.part(rbox(.05, .010, .05, .003, 2), TIm, t=(-.06, y0 + .102 + .005, 0)); r.part(cyl(.012, .012, .002, 8, smooth=False), IBLh, t=(-.06, y0 + .102 + .0105, 0))
    r.part(rbox(.07, .008, .05, .003, 2), TIm2, t=(.06, y0 + .102 + .004, 0)); r.part(box(.05, .0018, .008), IEMh, t=(.06, y0 + .102 + .0085, .012))
    r.part(octa(.016, .026, .016), IBLh, t=(0, y0 + .165, 0))
    return r

def icon_armar():
    r = Node('icon_armar_pc'); b = .014
    r.part(rbox(.22, b, .18, .006, 2), CRE, t=(0, b / 2, 0))
    for sx in (-1, 1):
        for sz in (-1, 1): r.part(box(.012, .26, .012), CRE, t=(sx * .1, b + .13, sz * .075))
    for sz in (-1, 1): r.part(box(.212, .012, .012), CRE, t=(0, b + .26, sz * .075))
    r.part(box(.2, .25, .008), GRA, t=(0, b + .125, -.07))
    r.part(rbox(.15, .18, .006, .003, 2), TIm2, t=(0, b + .14, -.0615))
    r.part(rbox(.04, .04, .008, .004, 2), CRE, t=(-.03, b + .18, -.056)); r.part(cyl(.022, .022, .012, 24), CRE, R=rx(PI / 2), t=(-.03, b + .18, -.047))
    r.part(cyl(.008, .008, .014, 14), MEN, R=rx(PI / 2), t=(-.03, b + .18, -.043))
    for x in (.035, .05): r.part(box(.008, .07, .008), MEN, t=(x, b + .17, -.056))
    r.part(box(.008, .07, .008), MEN, t=(.065, b + .17 + .06, -.056)); r.part(cyl(0, .008, .016, 14), IBLh, t=(.065, b + .17 + .006, -.056))
    r.part(rbox(.14, .028, .07, .008, 2), GRA, t=(0, b + .075, -.025))
    for x in (-.035, .035): r.part(cyl(.02, .02, .002, 22), CRE, t=(x, b + .075 + .015, -.025)); r.part(cyl(.006, .006, .003, 12), IBLh, t=(x, b + .075 + .016, -.025))
    r.part(rbox(.16, .045, .09, .01, 2), GRA, t=(0, b + .0225, -.01)); r.part(torus(.024, .003, 28, 5), MEN, R=rx(PI / 2), t=(0, b + .0225, .0355))
    dr = Node('door', t=(.1, b, -.075), R=ry(D(58))); r.add(dr)
    dr.part(box(.003, .24, .15), IGL2, t=(0, .125, .075)); dr.part(box(.006, .008, .15), TIm2, t=(0, .004, .075)); dr.part(box(.006, .008, .15), TIm2, t=(0, .246, .075))
    return r

def icon_pedidos():
    r = Node('icon_pedidos')
    r.part(cyl(.15, .15, .012, 8, phase=PI / 8, smooth=False), TIm, t=(0, .006, 0)); r.part(torus(.14, .003, 44, 4), IEM, t=(0, .0125, 0))
    r.part(rbox(.2, .17, .2, .02, 3), TIm2, t=(0, .101, 0))
    r.part(box(.04, .0025, .206), IEM, t=(0, .1863, 0)); r.part(box(.04, .17, .0025), IEM, t=(0, .101, -.1013))
    r.part(box(.0025, .0025, .205), TIm, t=(0, .1875, 0))
    s = Node('seal', t=(0, .104, .104)); r.add(s)
    s.part(torus(.052, .0032, 40, 6), IEM, R=rx(PI / 2)); s.part(cyl(.05, .05, .0014, 30), mat('i_emerald_glass', '#34D399', .1, .1, alpha=.35, emis='#059669', strength=1.2), R=rx(PI / 2))
    s.part(box(.0285, .007, .004), IEMh, R=rz(D(-45)), t=(-.019, -.010, .002)); s.part(box(.058, .007, .004), IEMh, R=rz(D(47.4)), t=(.0106, .001, .002))
    r.part(octa(.018, .03, .018), IEMh, t=(0, .255, 0)); r.part(torus(.04, .002, 32, 4), ICY, R=rx(D(15)), t=(0, .255, 0))
    return r

def icon_admin():
    r = Node('icon_admin')
    r.part(cyl(.13, .13, .014, 8, phase=PI / 8, smooth=False), TIm, t=(0, .007, 0)); r.part(torus(.12, .003, 40, 4), IEM, t=(0, .0145, 0))
    r.part(cyl(.05, .068, .05, 8, phase=PI / 8, smooth=False), TIm2, t=(0, .039, 0)); r.part(torus(.052, .003, 32, 4), IEMh, t=(0, .0645, 0))
    sh = Node('shield', t=(0, .175, 0), R=ry(D(-18))); r.add(sh)
    sc = .2
    sh.part(extrude([(x * sc, y * sc) for x, y in bn.SHIELD], .022), IEM); sh.part(extrude([(x * sc * .82, y * sc * .82) for x, y in bn.SHIELD], .03), TIm)
    sh.part(torus(.024, .005, 24, 6), IEMh, R=rx(PI / 2), t=(0, .036, .0155)); sh.part(box(.009, .07, .007), IEMh, t=(0, -.016, .0155))
    sh.part(box(.018, .008, .007), IEMh, t=(.013, -.046, .0155)); sh.part(box(.013, .008, .007), IEMh, t=(.011, -.03, .0155))
    r.part(cyl(.012, .06, .09, 24), mat('i_beam', '#34D399', .1, .1, alpha=.18, emis='#059669', strength=1.0), t=(0, .11, 0))
    return r

def icon_perfil():
    r = Node('icon_perfil')
    r.part(cyl(.05, .07, .016, 20), TIm, t=(0, .008, 0))
    c = Node('badge', t=(0, .16, 0), R=ry(D(-14))); r.add(c)
    c.part(cyl(.13, .13, .02, 40), TIm2, R=rx(PI / 2)); c.part(torus(.13, .011, 40, 8), TIm, R=rx(PI / 2))
    c.part(cyl(.098, .098, .024, 36), IGL, R=rx(PI / 2), t=(0, 0, .002))
    for k in range(6):
        a0 = D(k * 60 + 8); c.part(arc_xy(.115, .004, a0, a0 + D(44), 8, 6).xf(t=(0, 0, .0105)), ICY if k % 2 else IBL)
    c.part(cyl(.075, .075, .026, 36), IBLh, R=rx(PI / 2), t=(0, 0, .004))
    c.part(sphere(.02, 18, 12), PEARL, t=(0, .02, .02))
    sh = [(.04 * math.cos(a), .028 * math.sin(a) - .012) for a in np.linspace(0, PI, 12)]
    c.part(extrude(sh, .008), PEARL, t=(0, -.0, .019))
    c.part(rbox(.05, .02, .016, .006, 2), TIm, t=(0, .147, 0)); c.part(torus(.012, .0035, 16, 5), TIm2, R=rx(PI / 2), t=(0, .162, 0))
    return r

def with_shadow(im):
    a = np.array(im)[..., 3]; ys, xs = np.where(a > 20)
    x0, x1, y1 = xs.min(), xs.max(), ys.max()
    sh = Image.new('RGBA', im.size, (0, 0, 0, 0)); d = ImageDraw.Draw(sh); cx = (x0 + x1) / 2; w = (x1 - x0) * .40
    d.ellipse([cx - w, y1 - 7, cx + w, y1 + 9], fill=(20, 44, 96, 80))
    return Image.alpha_composite(sh.filter(ImageFilter.GaussianBlur(6)), im)

# ===================================================== main
def main():
    ex = os.path.join(OUT, 'app/src/main/assets/3d/extras'); dr = os.path.join(OUT, 'app/src/main/res/drawable-nodpi')
    os.makedirs(ex, exist_ok=True); os.makedirs(dr, exist_ok=True)
    builders = dict(nucleo_carga=bn.build_nucleo, flota_hardware=bn.build_flota, caja_pedido=bn.build_caja,
                    consola_admin=bn.build_consola, router_senal=bn.build_router)
    for name, fn in builders.items():
        root = fn(); normalize(root, 0.40)
        p = os.path.join(ex, name + '.glb'); write_glb(p, root, anims=anim_for(name, root))
        e1, st = bn.validate_glb(p); e2, dur = validate_anim(p)
        print('%-15s tris=%5d %6.1f KB  anim=%.1fs  canales=%d  errores=%s' % (name, st['tris'], st['kb'], dur,
              sum(len(a['channels']) for a in json.loads(open(p, 'rb').read()[20:20 + struct.unpack_from('<I', open(p, 'rb').read(), 12)[0]])['animations']), (e1 + e2) or 'OK'))
    icons = [('icon_3d_catalogo.png', icon_catalogo, (32, 22)), ('icon_3d_armar_pc.png', icon_armar, (30, 20)), ('icon_3d_pedidos.png', icon_pedidos, (32, 22)),
             ('icon_3d_admin.png', icon_admin, (28, 20)), ('icon_3d_perfil.png', icon_perfil, (24, 14))]
    ims = []
    for fn_, b, (az, el) in icons:
        im = with_shadow(render(b(), 256, 3, az, el, 'ice', fit=0.80)); im.save(os.path.join(dr, fn_)); ims.append(im)
    W = 5 * 256 + 6 * 16; canvas = Image.new('RGBA', (W, 256 + 32), (0xF1, 0xF5, 0xFB, 255))
    for i, im in enumerate(ims): canvas.alpha_composite(im, (16 + i * (256 + 16), 16))
    canvas.convert('RGB').save(os.path.join(OUT, 'preview_iconos_3d.png'))

if __name__ == '__main__':
    main()
