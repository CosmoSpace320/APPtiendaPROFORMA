"""build_clay_variantes.py - 3 variantes clay para el Armador de PC: cooler_liquida, ram_rgb, gabinete_negro.
Uso: python build_clay_variantes.py <carpeta_app_src_main> [--ref <carpeta_con_gabinete.glb_ram.glb>]

IMPORTANTE (calce exacto con tu kit clay):
  Si encuentra tus gabinete.glb / ram.glb originales (por --ref, o en <salida>/assets/3d/parts, o en
  ../assets/3d/parts junto a este script), el script:
    - copia EXACTAMENTE la posición/rotación de cada nodo slot_* de gabinete.glb a gabinete_negro.glb
      y ajusta la carcasa negra a la misma caja envolvente;
    - ajusta ram_rgb a la misma caja envolvente, orientación y lado de conector (pines dorados) que ram.glb;
    - coloca el radiador del cooler líquido bajo el techo del gabinete, relativo a slot_cooler.
  Sin referencias usa los valores por defecto de abajo (estimados desde camara_presets del manifest).
"""
import os, sys, json, math
import numpy as np
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, HERE)
_argv = sys.argv[:]; sys.argv = sys.argv[:1]
import build_nuevos as bn
from tacna_glbkit import *
from studio_kit import load_glb, glb_node_world, tube, bezier, frame, world_points, span_of
sys.argv = _argv
PI = math.pi; D = math.radians

CREMA, GRAF, MENTA, DORA = bn.CREMA, bn.GRAF, bn.MENTA, bn.DORA
GRAF2 = mat('clay_grafito_profundo', '#15181E', 0, .80)
GRAF3 = mat('clay_grafito_claro', '#3A404C', 0, .72)
RGB_CY = mat('clay_rgb_cian', '#7FDBF5', 0, .55, emis='#0284C7', strength=1.4)
RGB_MN = mat('clay_rgb_menta', '#8FF0C4', 0, .55, emis='#2ED18B', strength=1.3)
MENTA_GLOW = mat('clay_menta_glow', '#2ED18B', 0, .6, emis='#2ED18B', strength=0.9)

# ---------------- valores por defecto (sin gabinete.glb de referencia)
CASE_BOX = (np.array([-0.150, 0.0, -0.120]), np.array([0.150, 0.440, 0.120]))
DEFAULT_SLOTS = {
    'slot_mobo':   (-0.020, 0.250, -0.104), 'slot_cpu':   (-0.060, 0.320, -0.096),
    'slot_cooler': (-0.060, 0.320, -0.090), 'slot_ram_1': (0.010, 0.320, -0.096),
    'slot_ram_2':  (0.020, 0.320, -0.096),  'slot_ram_3': (0.030, 0.320, -0.096),
    'slot_ram_4':  (0.040, 0.320, -0.096),  'slot_gpu':   (0.000, 0.220, -0.096),
    'slot_psu':    (-0.030, 0.045, -0.020), 'slot_ssd':   (-0.070, 0.240, -0.100),
}
SLOT_ORDER = ['slot_mobo', 'slot_cpu', 'slot_cooler', 'slot_ram_1', 'slot_ram_2', 'slot_ram_3', 'slot_ram_4', 'slot_gpu', 'slot_psu', 'slot_ssd']

def find_ref(out):
    cands = []
    if '--ref' in sys.argv: cands.append(sys.argv[sys.argv.index('--ref') + 1])
    cands += [os.path.join(out, 'assets/3d/parts'), os.path.join(HERE, '../assets/3d/parts'), os.path.join(HERE, '../app/src/main/assets/3d/parts')]
    for c in cands:
        if os.path.isfile(os.path.join(c, 'gabinete.glb')): return os.path.abspath(c)
    return None

def bbox_glb(path):
    r, js = load_glb(path); return world_bounds(r), r, js

# =========================================================== gabinete_negro
def build_gabinete_negro(lo=CASE_BOX[0], hi=CASE_BOX[1], slots=None):
    root = Node('gabinete_negro'); body = Node('gabinete_negro_body'); root.add(body)
    W, H, Dp = hi - lo; cx, cz = (lo[0] + hi[0]) / 2, (lo[2] + hi[2]) / 2; y0 = lo[1] + .008; H = H - .008   # patas dentro de la caja envolvente
    b, p = 0.026, 0.014                                       # base, grosor de poste
    body.part(rbox(W, b, Dp, .008, 3), GRAF, t=(cx, y0 + b / 2, cz))
    body.part(rbox(W - .03, .004, Dp - .03, .002, 2), GRAF3, t=(cx, y0 + b + .001, cz))
    for sx in (-1, 1):
        for sz in (-1, 1):
            body.part(rbox(p, H - b, p, .004, 1), GRAF, t=(cx + sx * (W / 2 - p / 2 - .006), y0 + b + (H - b) / 2, cz + sz * (Dp / 2 - p / 2 - .006)))
            body.part(cyl(.012, .014, .008, 18), MENTA, t=(cx + sx * (W / 2 - .03), y0 - .004, cz + sz * (Dp / 2 - .03)))
    yt = y0 + H - p / 2
    for sz in (-1, 1): body.part(rbox(W - .012, p, p, .004, 1), GRAF, t=(cx, yt, cz + sz * (Dp / 2 - p / 2 - .006)))
    for sx in (-1, 1): body.part(rbox(p, p, Dp - .012, .004, 1), GRAF, t=(cx + sx * (W / 2 - p / 2 - .006), yt, cz))
    # detalles menta: tira LED frontal superior + franja de base + placa de marca
    body.part(box(W - .05, .003, .003), MENTA_GLOW, t=(cx, yt - p / 2 - .0015, cz + Dp / 2 - .006))
    body.part(box(W - .03, .004, .002), MENTA, t=(cx, y0 + b * .55, cz + Dp / 2 + .0005))
    body.part(rbox(.035, .008, .004, .002, 1), MENTA, t=(cx, y0 + b * .5, cz + Dp / 2 + .002))
    # panel trasero perforado (placa base)
    zb_ = lo[2] + .014
    body.part(box(W - .05, H - b - .03, .006), GRAF, t=(cx, y0 + b + (H - b) / 2, zb_))
    nx, ny = 11, 15
    for i in range(nx):
        for j in range(ny):
            x = cx - (W - .09) / 2 + i * (W - .09) / (nx - 1); y = y0 + b + .03 + j * (H - b - .09) / (ny - 1)
            body.part(box(.006, .006, .0014, skip=('-z', '+x', '-x', '+y', '-y')), GRAF2, t=(x, y, zb_ + .0034))
    # panel derecho entreabierto (como gabinete.glb) + bisagras menta
    door = Node('door', t=(cx + W / 2 - .006, y0 + b, cz - Dp / 2 + .02), R=ry(D(-12))); body.add(door)
    door.part(rbox(.004, H - b - .02, Dp - .05, .002, 1), GRAF3, t=(0, (H - b - .02) / 2, (Dp - .05) / 2))
    for y in (.04, H - b - .06): door.part(cyl(.004, .004, .02, 12), MENTA, t=(0, y, 0))
    for k in range(3): door.part(box(.0016, .004, Dp - .09), MENTA, t=(.0028, (H - b) * (.35 + .12 * k), (Dp - .05) / 2))
    # nodos vacíos de anclaje
    for nm in SLOT_ORDER:
        R, t = slots[nm] if slots else (np.eye(3), np.array(DEFAULT_SLOTS[nm]))
        root.add(Node(nm, t=t, R=R))
    return root

# =========================================================== ram_rgb  (convención por defecto: largo en Y, alto hacia +Z, conector en z=0)
def build_ram_rgb():
    root = Node('ram_rgb'); m = Node('ram_rgb_body'); root.add(m)
    L, Hh, Th = .133, .040, .0075
    m.part(box(.0012, L - .004, .028), mat('clay_pcb_grafito', '#1B1F27', 0, .8), t=(0, 0, .016))
    for sx in (-1, 1):                                          # disipadores grafito (dos caras)
        m.part(rbox(.0028, L, .032, .0012, 2), GRAF, t=(sx * .0024, 0, .020))
        for k in range(5): m.part(box(.0008, .010, .022), GRAF3, t=(sx * .0038, -.05 + k * .025, .018))
        m.part(box(.0006, .09, .003), MENTA, t=(sx * .0040, 0, .030))
    m.part(rbox(Th, L, .006, .0018, 2), GRAF, t=(0, 0, .036))
    bar = Node('rgb_bar', t=(0, 0, .0395)); root.add(bar)          # barra luminosa cian/menta
    n = 8
    for k in range(n):
        bar.part(rbox(Th * .82, L / n - .0008, .0042, .0014, 1), RGB_CY if k % 2 == 0 else RGB_MN, t=(0, -L / 2 + (k + .5) * L / n, 0))
    p = .00127                                                   # pines dorados
    for k in range(40):
        y = -L / 2 + .008 + k * (L - .016) / 39
        if abs(y + .012) < .0025: continue                       # muesca
        m.part(box(.0016, .0022, .0035), DORA, t=(0, y, .0018))
    return root

def fit_ram_to_ref(root, ref_path):
    (rlo, rhi), rr, rjs = bbox_glb(ref_path)
    ext = rhi - rlo; order = np.argsort(ext)                       # ejes ref: [delgado, medio(alto), largo]
    gold = [g.v @ R.T + t for n, R, t in walk(rr) for g, m in n.parts if 'dora' in m['name'].lower() or 'gold' in m['name'].lower()]
    gsign = 1
    if gold:
        gc = np.vstack(gold).mean(0); gsign = -1 if gc[order[1]] > (rlo + rhi)[order[1]] / 2 else 1   # pines del lado bajo -> +1
    # mi modelo: delgado=X, largo=Y, alto=Z con pines en z bajo
    M = np.zeros((3, 3)); M[order[0], 0] = 1; M[order[2], 1] = 1; M[order[1], 2] = gsign
    if np.linalg.det(M) < 0: M[order[0], 0] = -1
    root.R = M @ root.R
    lo, hi = world_bounds(root); s = ext / np.maximum(hi - lo, 1e-9)
    # escala por eje en espacio mundial: hornear la transformación en la geometría
    for n, R, t in walk(root):
        n.parts = [(Geom((g.v @ R.T + t) * s, g.n @ R.T / np.maximum(s, 1e-9), g.i, fix=False), mm) for g, mm in n.parts]
    for n, _, _ in walk(root): n.R = np.eye(3); n.t = np.zeros(3)
    lo, hi = world_bounds(root); root.t = rlo - lo
    return dict(ref_ext=ext.tolist(), escala=s.tolist())

# =========================================================== cooler_liquida  (origen = slot_cooler; bomba apoyada sobre la CPU hacia +Z)
def build_cooler_liquida(rad_offset=np.array([0.075, 0.085, 0.100])):
    """rad_offset: centro del radiador relativo al origen (slot_cooler)."""
    root = Node('cooler_liquida')
    pump = Node('pump'); root.add(pump)
    pump.part(rbox(.056, .056, .010, .006, 1), GRAF, t=(0, 0, .005))
    pump.part(cyl(.030, .030, .022, 28), CREMA, R=rx(PI / 2), t=(0, 0, .021))
    pump.part(torus(.030, .0035, 24, 5), CREMA, R=rx(PI / 2), t=(0, 0, .032))
    pump.part(cyl(.022, .022, .004, 28), GRAF, R=rx(PI / 2), t=(0, 0, .0335))
    pump.part(torus(.019, .0028, 28, 5), MENTA_GLOW, R=rx(PI / 2), t=(0, 0, .036))
    pump.part(cyl(.009, .009, .004, 24), MENTA, R=rx(PI / 2), t=(0, 0, .0365))
    for sx in (-1, 1):                                           # tornillos de retención
        for sy in (-1, 1): pump.part(cyl(.004, .004, .003, 12), GRAF3, R=rx(PI / 2), t=(sx * .022, sy * .022, .0115))
    fit_pts = []
    for sx in (-1, 1):                                           # racores
        f = np.array([sx * .012, .030, .022]); fit_pts.append(f)
        pump.part(cyl(.0062, .0062, .012, 16), GRAF, t=f + [0, .002, 0])
        pump.part(torus(.0062, .0016, 18, 6), MENTA, t=f + [0, .007, 0])
    rad = Node('radiator', t=tuple(rad_offset)); root.add(rad)
    L, Wd, Th = .245, .118, .026
    rad.part(rbox(L, Th, Wd, .004, 1), GRAF, t=(0, 0, 0))
    for sz in (-1, 1):
        for k in range(22): rad.part(box(.0018, Th - .008, .0012, skip=('-z' if sz > 0 else '+z',)), GRAF3, t=(-L / 2 + .02 + k * (L - .04) / 21, 0, sz * (Wd / 2 + .0006)))
    for sx in (-1, 1): rad.part(rbox(.018, Th + .006, Wd + .004, .004, 1), CREMA, t=(sx * (L / 2 - .008), 0, 0))
    rad.part(box(L - .04, .002, .003), MENTA, t=(0, Th / 2 + .001, Wd / 2 - .006))
    for k, x in enumerate((-.058, .058)):                          # ventiladores hacia abajo (-Y)
        fan = Node('fan_%d' % (k + 1), t=(x, -Th / 2 - .009, 0)); rad.add(fan)
        fan.part(rbox(.112, .016, .112, .006, 1), GRAF, t=(0, 0, 0))
        fan.part(cyl(.052, .052, .017, 28), GRAF2, t=(0, 0, 0))
        fan.part(torus(.052, .004, 24, 5), CREMA, t=(0, -.0075, 0))
        for b in range(9):
            a = 2 * PI * b / 9
            fan.part(box(.036, .0014, .013), CREMA, R=ry(-a) @ rx(D(20)), t=(.027 * math.cos(a), -.004, .027 * math.sin(a)))
        fan.part(cyl(.012, .012, .006, 20), MENTA, t=(0, -.006, 0))
        for sx in (-1, 1):
            for sz in (-1, 1): fan.part(box(.016, .018, .016), CREMA, t=(sx * .048, 0, sz * .048))
    hoses = Node('hoses'); root.add(hoses)
    ends = [rad_offset + np.array([-L / 2 - .0018, 0, sz * .03]) for sz in (1, -1)]
    for k, f in enumerate(fit_pts):
        a0 = f + [0, .012, 0]; e = ends[k] + [-.010, 0, 0]
        c1 = a0 + [0, .04, .025 - .02 * k]; c2 = e + [-.045, 0, 0]
        path = bezier(a0, c1, c2, e, 22)
        hoses.part(tube(path, .0055, 8), GRAF)
        for q in (path[5], path[-5]): hoses.part(torus(.0058, .0016, 12, 4).xf(R=None), MENTA, t=q)
        hoses.part(cyl(.0075, .0075, .012, 12), CREMA, R=rz(PI / 2), t=ends[k] + [-.004, 0, 0])
    return root

# =========================================================== main
def main(out):
    pa = os.path.join(out, 'assets/3d/parts'); dr = os.path.join(out, 'res/drawable-nodpi')
    os.makedirs(pa, exist_ok=True); os.makedirs(dr, exist_ok=True)
    ref = find_ref(out); info = dict(referencia=ref)
    slots = None; lo, hi = CASE_BOX
    if ref:
        (lo, hi), gr, gjs = bbox_glb(os.path.join(ref, 'gabinete.glb'))
        W = glb_node_world(gjs); slots = {k: W[k] for k in SLOT_ORDER if k in W}
        miss = [k for k in SLOT_ORDER if k not in slots]
        for k in miss: slots[k] = (np.eye(3), np.array(DEFAULT_SLOTS[k]))
        info['slots_faltantes_en_ref'] = miss
    gab = build_gabinete_negro(lo, hi, slots)
    sw = {n.name: (R, t) for n, R, t in walk(gab)}
    Rc, tc = sw['slot_cooler']
    cx, cz = (lo[0] + hi[0]) / 2, (lo[2] + hi[2]) / 2
    rad_world = np.array([cx, hi[1] - .014 - .006 - .013, cz + .01])       # bajo el techo, centrado
    rad_off = Rc.T @ (rad_world - tc)
    cool = build_cooler_liquida(rad_off)
    ram = build_ram_rgb()
    if ref and os.path.isfile(os.path.join(ref, 'ram.glb')): info['ram_fit'] = fit_ram_to_ref(ram, os.path.join(ref, 'ram.glb'))
    jobs = [('gabinete_negro', gab, 'clay_gabinete_negro.png', (32, 18)), ('cooler_liquida', cool, 'clay_cooler_liquida.png', (-58, 14)),
            ('ram_rgb', ram, 'clay_ram_rgb.png', (58, 24))]
    rep = []
    for name, root, png, (az, el) in jobs:
        p = os.path.join(pa, name + '.glb'); write_glb(p, root)
        err, st = bn.validate_glb(p)
        r2, _ = load_glb(p)                                                     # render DESDE el .glb escrito
        P = world_points(r2); lo_, hi_ = P.min(0), P.max(0); tgt = (lo_ + hi_) / 2; tgt[1] -= (hi_[1] - lo_[1]) * .03
        im = frame(r2, 512, 2, az, el, 'clay', tgt, span_of(P, az, el, tgt), lo_[1], fit=0.80, strength=.32, ambient=.14)
        im.save(os.path.join(dr, png))
        print('%-15s tris=%5d %6.1f KB ext=%s errores=%s' % (name, st['tris'], st['kb'], np.round(st['ext'], 3), err or 'OK'))
        rep.append((name, err, st))
    print(json.dumps(info, default=str))
    return rep, info

if __name__ == '__main__':
    main(os.path.abspath(sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, '..')))
