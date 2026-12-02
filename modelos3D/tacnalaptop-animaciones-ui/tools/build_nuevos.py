"""build_nuevos.py - genera los 6 .glb + PNG 512x512 + preview + zip para TacnaLaptop.
Uso:  python build_nuevos.py [carpeta_salida]
"""
import os, sys, json, math, shutil, zipfile, struct
import numpy as np
from PIL import Image, ImageDraw, ImageFont
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from tacna_glbkit import *

PI = math.pi
D = math.radians
OUT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
OUT = os.path.abspath(OUT)

# ===================================================== materiales High-Tech Dark Glass
TI   = mat('ti_dark',  '#141923', .75, .25)
TI2  = mat('ti_slate', '#1E293B', .75, .25)
TI3  = mat('ti_edge',  '#334766', .80, .30)
MATT = mat('matte_dark', '#0F141D', .55, .50)
GL   = mat('glass_dark', '#0E1A2E', .10, .06, alpha=.30)
GL2  = mat('glass_dark_light', '#0E1A2E', .10, .06, alpha=.14)
PCB  = mat('pcb_navy', '#0A1626', .30, .45)
GOLD = mat('gold_pins', '#C9A227', 1.0, .30)
def EM(name, hx, dark, s, alpha=1.0): return mat(name, dark, 0.0, 0.4, alpha=alpha, emis=hx, strength=s)
CY  = EM('em_cyan', '#38BDF8', '#06202B', 3.0);  CYd = EM('em_cyan_dim', '#38BDF8', '#06202B', 1.4);  CYs = EM('em_cyan_screen', '#38BDF8', '#06202B', 1.7)
BL  = EM('em_blue', '#1D63FF', '#061233', 3.2);  BLd = EM('em_blue_dim', '#1D63FF', '#061233', 1.6)
GR  = EM('em_green', '#10B981', '#042A1F', 1.9); GRd = EM('em_green_dim', '#10B981', '#042A1F', 1.0); GRh = EM('em_green_hot', '#10B981', '#042A1F', 2.8)
GRg = EM('em_green_glass', '#10B981', '#042A1F', 1.4, alpha=.20)
AM  = EM('em_amber', '#F59E0B', '#2A1A02', 2.0); AMd = EM('em_amber_dim', '#F59E0B', '#2A1A02', 1.2); AMf = EM('em_amber_faint', '#F59E0B', '#2A1A02', 0.8)

def segs(parent, R, r, n, arc_deg, mats_, offset=0, M=5, m=6):
    for k in range(n):
        a0 = D(offset + k * 360 / n)
        parent.part(torus(R, r, M, m, a0, a0 + D(arc_deg)), mats_[k % len(mats_)])

# ===================================================== 1. nucleo_carga
def build_nucleo():
    root = Node('nucleo_carga'); core = Node('core'); root.add(core)
    ph = PI / 8
    core.part(cyl(.075, .075, .030, 8, phase=ph, smooth=False), TI2)
    core.part(cyl(.066, .066, .004, 8, phase=ph, smooth=False), TI, t=(0, .017, 0))
    core.part(cyl(.036, .036, .006, 8, phase=ph, smooth=False), BLd, t=(0, .022, 0))
    core.part(cyl(.026, .026, .006, 8, phase=ph, smooth=False), CY, t=(0, .0235, 0))
    for k in range(8):
        a = D(k * 45); rm = .05
        core.part(box(.024, .0016, .0042, skip=('-y',)), CYd, R=ry(-a), t=(rm * math.cos(a), .0198, rm * math.sin(a)))
        for off in (-.022, 0, .022):
            rad = .0693 + .006
            pos = (rad * math.cos(a) - off * math.sin(a), 0, rad * math.sin(a) + off * math.cos(a))
            core.part(box(.014, .004, .006), GOLD, R=ry(-a), t=pos)
    root.add(Node('shell').part(sphere(.108, 20, 12), GL2))
    # anillo exterior (inclinado) - gira sobre su eje local Y
    to = Node('ring_outer_tilt', R=rx(D(58)) @ rz(D(12))); ro = Node('ring_outer'); to.add(ro)
    ro.part(torus(.165, .0055, 40, 6), TI3)
    segs(ro, .165, .0085, 8, 28, [CY, BL], offset=8)
    ro.part(sphere(.0115, 12, 8), CY, t=(.165, 0, 0)); ro.part(sphere(.0115, 12, 8), BL, t=(-.165, 0, 0))
    # anillo interior (otra inclinación)
    ti_ = Node('ring_inner_tilt', R=rz(D(-62)) @ rx(D(-20))); ri = Node('ring_inner'); ti_.add(ri)
    ri.part(torus(.12, .0045, 36, 6), TI3)
    segs(ri, .12, .0072, 6, 36, [BL, CY], offset=0, M=6)
    ri.part(sphere(.0095, 12, 8), BL, t=(0, 0, .12)); ri.part(sphere(.0095, 12, 8), CY, t=(0, 0, -.12))
    root.add(to, ti_)
    return root

# ===================================================== 2. flota_hardware
def build_flota():
    root = Node('flota_hardware')
    # --- laptop (ancla del diorama)
    lap = Node('laptop', t=(0, -.07, -.02)); root.add(lap)
    lap.part(rbox(.22, .012, .15, .004, 2), TI2, t=(0, .006, 0))
    lap.part(box(.19, .002, .075, skip=('-y',)), MATT, t=(0, .0131, -.012))
    for r in range(4):
        lap.part(box(.17, .0012, .007, skip=('-y',)), BLd, t=(0, .0143, -.038 + r * .0125))
    lap.part(box(.05, .0012, .03, skip=('-y',)), TI3, t=(0, .0126, .05))
    lap.part(cyl(.0045, .0045, .2, 12), TI3, R=rz(PI / 2), t=(0, .013, -.075))
    lid = Node('lid', t=(0, .013, -.075), R=rx(D(-100))); lap.add(lid)
    lid.part(rbox(.22, .006, .145, .003, 2), TI2, t=(0, .003, .0725))
    lid.part(box(.205, .001, .128, skip=('+y',)), CYs, t=(0, -.0005, .0725))
    lid.part(box(.205, .0008, .012, skip=('+y',)), PCB, t=(0, -.0013, .128))
    lid.part(box(.03, .0008, .08, skip=('+y',)), PCB, t=(-.082, -.0013, .07))
    for i, h in enumerate([.03, .05, .04, .07, .055]):
        lid.part(box(.014, .0008, h, skip=('+y',)), BL, t=(-.04 + i * .024, -.0013, .03 + h / 2))
    for z in (.105, .095, .085):
        lid.part(box(.05, .0008, .004, skip=('+y',)), PCB, t=(.065, -.0013, z))
    # --- items flotantes
    fl = Node('floating_items'); root.add(fl)
    gpu = Node('gpu_group', t=(-.095, .035, .105), R=ry(D(-22)) @ rx(D(12))); fl.add(gpu)
    gpu.part(rbox(.20, .032, .085, .005, 2), TI)
    gpu.part(box(.20, .002, .085, skip=('+y',)), TI3, t=(0, -.0165, 0))
    gpu.part(box(.003, .036, .092), TI3, t=(-.1015, 0, 0))
    gpu.part(box(.07, .006, .002), GOLD, t=(.02, -.011, -.0445))
    gpu.part(box(.17, .0025, .0016), BL, t=(0, .0, .0432))
    gpu.part(box(.012, .0012, .02, skip=('-y',)), CY, t=(0, .0166, 0))
    for nm, x in (('fan_left', -.048), ('fan_right', .048)):
        gpu.part(cyl(.036, .036, .0016, 24), MATT, t=(x, .0162, 0))
        gpu.part(torus(.0385, .0016, 28, 5), CY, t=(x, .0166, 0))
        fan = Node(nm, t=(x, .0172, 0)); gpu.add(fan)
        for k in range(9):
            a = D(k * 40)
            fan.part(box(.027, .0012, .010), TI3, R=ry(-a) @ rx(D(18)), t=(.0175 * math.cos(a), 0, .0175 * math.sin(a)))
        fan.part(cyl(.0075, .0075, .003, 16), CY)
    ram = Node('ram_group', t=(.115, .01, .075), R=ry(D(20))); fl.add(ram)
    ram.part(box(.13, .032, .0055), TI2)
    for i in range(8): ram.part(box(.0145, .004, .0046), CY if i < 4 else BL, t=(-.0575 + i * .0165, .018, 0))
    for y in (-.004, -.010, .003): ram.part(box(.10, .0015, .0062), MATT, t=(.005, y, 0))
    ram.part(box(.002, .028, .0058), BL, t=(-.064, 0, 0))
    ram.part(box(.07, .005, .0016), GOLD, t=(-.027, -.0185, 0)); ram.part(box(.045, .005, .0016), GOLD, t=(.035, -.0185, 0))
    chip = Node('microchip', t=(-.12, .14, -.04), R=ry(D(25)) @ rx(D(15))); fl.add(chip)
    chip.part(rbox(.05, .008, .05, .002, 2), TI2)
    chip.part(cyl(.012, .012, .002, 8, smooth=False), CY, t=(0, .0045, 0))
    for side in range(4):
        a = side * PI / 2
        for off in (-.015, 0, .015):
            p = (.0305 * math.cos(a) - off * math.sin(a), 0, .0305 * math.sin(a) + off * math.cos(a))
            chip.part(box(.008, .002, .005), GOLD, R=ry(-a), t=p)
    pts = Node('particles'); fl.add(pts)
    for (x, y, z, r, m) in [(.15, .13, .05, .008, CY), (-.17, .02, -.07, .006, BL), (.06, .17, .02, .006, CY), (-.04, .12, .12, .007, BL),
                            (.17, .0, -.06, .005, CY), (-.2, .14, .08, .005, CY), (.1, .06, .16, .005, BL), (-.08, .2, -.02, .005, BL), (.0, .05, .17, .005, CY)]:
        pts.part(octa(r, r * 1.4, r), m, t=(x, y, z))
    # --- anillos y capas de cristal (profundidad Z)
    orb = Node('orbit_rings'); root.add(orb)
    orb.part(torus(.20, .0022, 56, 4), BL, t=(0, -.10, 0)); orb.part(torus(.17, .0018, 48, 4), CYd, t=(0, -.10, 0))
    rt = Node('ring_tilt', R=rz(D(25)) @ rx(D(70)), t=(0, .03, 0)); rt.add(Node('ring_tilt_spin').part(torus(.185, .0020, 56, 4), CYd)); orb.add(rt)
    lay = Node('layers'); root.add(lay)
    lay.part(box(.36, .24, .002), GL, t=(0, .03, -.15))
    lay.part(box(.28, .18, .002), GL, t=(.04, .05, -.125))
    for (w, h, cx, cy, z, m) in ((.36, .24, 0, .03, -.15, BLd), (.28, .18, .04, .05, -.125, CYd)):
        for sy in (-1, 1): lay.part(box(w, .002, .003, skip=('-z',)), m, t=(cx, cy + sy * h / 2, z))
        for sx in (-1, 1): lay.part(box(.002, h, .003, skip=('-z',)), m, t=(cx + sx * w / 2, cy, z))
    return root

# ===================================================== 3. caja_pedido
def build_caja():
    root = Node('caja_pedido')
    pl = Node('plinth'); root.add(pl)
    pl.part(cyl(.17, .17, .016, 8, phase=PI / 8, smooth=False), TI)
    pl.part(torus(.158, .0024, 48, 4), GR, t=(0, .0085, 0))
    pl.part(cyl(.13, .13, .004, 8, phase=PI / 8, smooth=False), TI2, t=(0, .010, 0))
    b = Node('box_frame', t=(0, .126, 0)); root.add(b)
    S, hb, q = .20, .1, .093
    for sx in (-1, 1):
        for sz in (-1, 1):
            b.part(box(.014, S, .014), TI2, t=(sx * q, 0, sz * q))
            for sy in (-1, 1): b.part(box(.02, .02, .02), TI3, t=(sx * q, sy * (hb - .005), sz * q))
    for sy in (-1, 1):
        for s2 in (-1, 1):
            b.part(box(S - .02, .014, .014), TI2, t=(0, sy * (hb - .007), s2 * q))
            b.part(box(.014, .014, S - .02), TI2, t=(s2 * q, sy * (hb - .007), 0))
    for ax, sg in ((0, 1), (0, -1), (2, 1), (2, -1), (1, 1)):
        d = [.186, .186, .186]; d[ax] = .002; t = [0, 0, 0]; t[ax] = sg * .098
        b.part(box(*d), GL, t=tuple(t))
    prod = Node('contents'); b.add(prod)
    prod.part(rbox(.10, .05, .10, .01, 2), TI2, t=(0, -.07, 0))
    prod.part(box(.07, .002, .07), GRd, t=(0, -.0445, 0))
    prod.part(octa(.04, .06, .04), GR, t=(0, .0, 0))
    prod.part(torus(.065, .0022, 36, 4), TI3, R=rx(D(18)))
    b.part(box(.036, .002, .214), GR, t=(0, hb + .001, 0))
    for sg in (1, -1): b.part(box(.036, S, .002), GR, t=(0, 0, sg * .1015))
    seal = Node('seal', t=(0, 0, .122)); b.add(seal)
    seal.part(torus(.048, .0028, 40, 6), GR, R=rx(PI / 2))
    seal.part(cyl(.045, .045, .0012, 28), GRg, R=rx(PI / 2))
    seal.part(box(.0255, .006, .003), GRh, R=rz(D(-45)), t=(-.017, -.009, 0))
    seal.part(box(.0517, .006, .003), GRh, R=rz(D(47.4)), t=(.0095, .001, 0))
    seal.part(torus(.036, .0012, 32, 4), GRd, R=rx(PI / 2))
    bc = Node('beacon', t=(0, .126 + hb + .085, 0)); root.add(bc)
    bc.part(octa(.026, .042, .026), GRh)
    br = Node('beacon_ring', R=rx(D(18))); bc.add(br)
    br.part(torus(.05, .0022, 40, 5), TI3); segs(br, .05, .0032, 3, 70, [GR], offset=10, M=6, m=5)
    br.part(sphere(.006, 10, 6), GRh, t=(.05, 0, 0))
    root.add(Node('beam', t=(0, .126 + hb + .038, 0)).part(cyl(.006, .028, .07, 20), EM('em_green_beam', '#10B981', '#042A1F', 1.6, alpha=.20)))
    return root

# ===================================================== 4. consola_admin
SHIELD = [(-.5, .5), (.5, .5), (.5, .1), (.35, -.2), (0, -.55), (-.35, -.2), (-.5, .1)]
def build_consola():
    root = Node('consola_admin')
    plat = Node('platform'); root.add(plat)
    plat.part(rbox(.40, .026, .40, .008, 3), TI)
    for s in (-1, 1):
        plat.part(box(.35, .0016, .0024), GR, t=(0, .0138, s * .17)); plat.part(box(.0024, .0016, .34), GR, t=(s * .17, .0138, 0))
    y = .013
    ped = Node('pedestal'); root.add(ped)
    ped.part(cyl(.115, .115, .03, 8, phase=PI / 8, smooth=False), TI2, t=(0, y + .015, 0)); y += .03
    ped.part(torus(.1, .0024, 40, 4), GR, t=(0, y + .0005, 0))
    ped.part(cyl(.085, .085, .045, 8, phase=PI / 8, smooth=False), TI, t=(0, y + .0225, 0)); y += .045
    ped.part(cyl(.07, .07, .008, 8, phase=PI / 8, smooth=False), TI3, t=(0, y + .004, 0)); y += .008
    ped.part(torus(.055, .002, 32, 4), GRd, t=(0, y + .0005, 0))
    ped_top = y
    cn = Node('console_desk', t=(0, .013, .125)); root.add(cn)
    cn.part(rbox(.20, .032, .09, .006, 2), TI2, t=(0, .016, 0))
    tp = Node('console_panel', t=(0, .033, .0), R=rx(D(-15))); cn.add(tp)
    tp.part(box(.18, .004, .07, skip=('-y',)), TI3)
    tp.part(box(.10, .0014, .03, skip=('-y',)), GRd, t=(0, .0027, -.012))
    for i in range(6): tp.part(box(.022, .0014, .006, skip=('-y',)), GR, t=(-.055 + i * .022, .0027, .02))
    cols = Node('data_columns'); root.add(cols)
    nodes_ = Node('nodes'); root.add(nodes_)
    for (sx, sz, h) in ((1, 1, .14), (-1, 1, .10), (1, -1, .12), (-1, -1, .16)):
        x, z = sx * .14, sz * .14
        cols.part(box(.04, h, .04), TI2, t=(x, .013 + h / 2, z))
        cols.part(box(.05, .008, .05), TI3, t=(x, .013 + h + .004, z))
        cols.part(box(.006, h * .7, .002, skip=('-z',)), GR, t=(x, .013 + h * .45, z + .021))
        cols.part(box(.002, h * .7, .006, skip=('-x',)), GR, t=(x + .021, .013 + h * .45, z))
        nodes_.part(sphere(.011, 12, 8), GRh, t=(x, .013 + h + .021, z))
    for k in range(8):
        a = D(k * 45); rm = .15
        nodes_.part(box(.05, .0016, .004, skip=('-y',)), GRd, R=ry(-a), t=(rm * math.cos(a), .0138, rm * math.sin(a)))
        if k % 2 == 0: nodes_.part(cyl(.009, .009, .003, 14), GR, t=(.178 * math.cos(a), .0145, .178 * math.sin(a)))
    sg_ = Node('shield_group', t=(0, ped_top + .125, 0)); root.add(sg_)
    sh = Node('shield'); sg_.add(sh)
    sc = .17
    sh.part(extrude([(x * sc, y_ * sc) for x, y_ in SHIELD], .012), GR)
    sh.part(extrude([(x * sc * .82, y_ * sc * .82) for x, y_ in SHIELD], .018), TI)
    for sgn in (1, -1):
        key = Node('key_front' if sgn > 0 else 'key_back', t=(0, 0, sgn * .0105)); sh.add(key)
        key.part(torus(.019, .0042, 24, 6), GRh, R=rx(PI / 2), t=(0, .03, 0))
        key.part(box(.008, .062, .006), GRh, t=(0, -.012, 0))
        key.part(box(.016, .007, .006), GRh, t=(.012, -.04, 0)); key.part(box(.012, .007, .006), GRh, t=(.010, -.026, 0))
    halo = Node('halo_ring'); halo.t = np.array([0, -.105, 0]); sg_.add(halo)
    halo.part(torus(.07, .0020, 40, 4), GRd)
    root.add(Node('hologram_beam', t=(0, ped_top + .045, 0)).part(cyl(.03, .055, .09, 24), EM('em_green_beam2', '#10B981', '#042A1F', 1.2, alpha=.14)))
    return root

# ===================================================== 5. router_senal
def build_router():
    root = Node('router_senal')
    dock = Node('dock'); root.add(dock)
    dock.part(cyl(.17, .17, .012, 40), TI)
    dock.part(torus(.158, .0024, 48, 4), AM, t=(0, .0066, 0)); dock.part(torus(.14, .0016, 40, 4), AMd, t=(0, .0066, 0))
    body = Node('body', t=(0, .027, 0)); root.add(body)
    body.part(rbox(.22, .034, .14, .012, 4), MATT)
    body.part(rbox(.20, .004, .12, .004, 2), TI2, t=(0, .0178, 0))
    for i in range(6): body.part(box(.12, .0012, .004, skip=('-y',)), PCB, t=(0, .0206, -.04 + i * .012))
    body.part(box(.10, .010, .002), PCB, t=(0, 0, .0705))
    for i in range(5): body.part(box(.010, .006, .003), AM if i < 3 else TI3, t=(-.03 + i * .015, 0, .0715))
    for nm, x, tilt in (('antenna_left', -.085, D(6)), ('antenna_right', .085, D(-6))):
        body.part(cyl(.0095, .0095, .012, 16), TI3, t=(x, .021, -.055))
        an = Node(nm, t=(x, .027, -.055), R=rz(tilt)); body.add(an)
        an.part(cyl(.0065, .0065, .17, 14), MATT, t=(0, .085, 0))
        an.part(cyl(.0069, .0069, .014, 14), AM, t=(0, .15, 0))
        an.part(sphere(.0075, 12, 8), AM, t=(0, .17, 0))
    wv = Node('waves', t=(0, .036, .035)); body.add(wv)
    wv.part(sphere(.0085, 12, 8), AM)
    for k, (R_, r_, m_) in enumerate(((.055, .0042, AM), (.09, .0046, AMd), (.125, .005, AMf)), 1):
        w = Node('wave_%d' % k); wv.add(w)
        w.part(arc_xy(R_, r_, D(40), D(140), 18, 6), m_)
    return root

# ===================================================== 6. ssd_sata (CLAY)
CREMA = mat('clay_crema', '#EAE5DC', 0, .85); GRAF = mat('clay_grafito', '#232730', 0, .75)
MENTA = mat('clay_menta', '#2ED18B', 0, .70); DORA = mat('clay_dorado', '#D4AF37', .25, .50)
# --- Ajuste de escala/pivote: si tu ssd.glb usa otra escala, cambia SSD_K (multiplicador global).
SSD_K = 1.0
def build_ssd():
    root = Node('ssd_sata')
    s = Node('ssd_sata_body'); root.add(s)
    L, W = .100, .0698
    s.part(rbox(L, .0046, W, .0016, 3), GRAF, t=(0, -.00115, 0))
    s.part(rbox(.0985, .0026, .0685, .0011, 3), CREMA, t=(0, .00225, 0))
    s.part(rbox(.060, .0010, .022, .0007, 2), MENTA, t=(-.010, .0037, -.006))
    for z in (.014, .020): s.part(box(.040, .0005, .0025), GRAF, t=(-.020, .00375, z))
    s.part(box(.012, .0005, .0025), GRAF, t=(.015, .00375, -.0095))
    for sx in (-1, 1):
        for sz in (-1, 1): s.part(cyl(.0024, .0024, .0008, 14), GRAF, t=(sx * .041, .0037, sz * .0285))
    s.part(rbox(.0055, .0046, .046, .0009, 2), GRAF, t=(.0525, -.00115, 0))
    p, z0 = .00127, -.0151
    zs = [z0 + i * p for i in range(7)] + [z0 + 6 * p + .0023 + p + j * p for j in range(15)]
    for z in zs: s.part(box(.0012, .0022, .0007), DORA, t=(.0558, -.00115, z))
    if SSD_K != 1.0:
        for n, _, _ in walk(root): n.t = n.t * SSD_K; n.parts = [(Geom(g.v * SSD_K, g.n, g.i, fix=False), m) for g, m in n.parts]
    return root

# ===================================================== validador propio (sin red; NO es el validador oficial de Khronos)
def validate_glb(path):
    err = []; raw = open(path, 'rb').read()
    magic, ver, length = struct.unpack_from('<4sII', raw, 0)
    if magic != b'glTF' or ver != 2: err.append('cabecera inválida')
    if length != len(raw): err.append('longitud de cabecera != tamaño de archivo')
    jl, jt = struct.unpack_from('<II', raw, 12)
    if jt != 0x4E4F534A or jl % 4: err.append('chunk JSON inválido/no alineado')
    js = json.loads(raw[20:20 + jl].decode())
    bo = 20 + jl; bl, bt = struct.unpack_from('<II', raw, bo)
    if bt != 0x004E4942 or bl % 4: err.append('chunk BIN inválido/no alineado')
    binb = raw[bo + 8: bo + 8 + bl]
    if js['buffers'][0]['byteLength'] > len(binb) or len(binb) - js['buffers'][0]['byteLength'] > 3: err.append('buffer.byteLength incoherente')
    for i, v in enumerate(js['bufferViews']):
        if v['byteOffset'] % 4: err.append('bufferView %d no alineado a 4' % i)
        if v['byteOffset'] + v['byteLength'] > len(binb): err.append('bufferView %d fuera de rango' % i)
    ncomp = {'SCALAR': 1, 'VEC3': 3}; ct = {5126: '<f4', 5123: '<u2'}
    def acc(i):
        a = js['accessors'][i]; v = js['bufferViews'][a['bufferView']]
        arr = np.frombuffer(binb, ct[a['componentType']], a['count'] * ncomp[a['type']], v['byteOffset'] + a.get('byteOffset', 0))
        if a['type'] == 'VEC3': arr = arr.reshape(-1, 3)
        return a, arr
    tris = 0; verts = 0; bad = 0
    for me in js['meshes']:
        for p in me['primitives']:
            ap, pos = acc(p['attributes']['POSITION']); an, nor = acc(p['attributes']['NORMAL']); ai, ind = acc(p['indices'])
            if not (np.array_equal(pos.min(0), np.array(ap['min'], np.float32)) and np.array_equal(pos.max(0), np.array(ap['max'], np.float32))):
                err.append('min/max de POSITION no exactos')
            if abs(np.linalg.norm(nor, axis=1) - 1).max() > 0.005: err.append('normales no unitarias')
            if ind.max() >= len(pos) or len(ind) % 3: err.append('índices inválidos')
            t = ind.reshape(-1, 3); a, b, c = pos[t[:, 0]].astype(float), pos[t[:, 1]].astype(float), pos[t[:, 2]].astype(float)
            gn = np.cross(b - a, c - a); vn = nor[t[:, 0]] + nor[t[:, 1]] + nor[t[:, 2]]
            bad += int(((gn * vn).sum(1) < 0).sum()); tris += len(t); verts += len(pos)
            if np.linalg.norm(gn, axis=1).min() <= 0: err.append('triángulo degenerado')
    if bad: err.append('%d triángulos con winding contrario a la normal' % bad)
    N = js['nodes']; par = {}
    for i, n in enumerate(N):
        for c in n.get('children', []):
            if c in par: err.append('nodo con 2 padres')
            par[c] = i
        if 'rotation' in n and abs(np.linalg.norm(n['rotation']) - 1) > 1e-6: err.append('cuaternión no unitario')
        if 'mesh' in n and n['mesh'] >= len(js['meshes']): err.append('mesh inválido')
    names = [n['name'] for n in N]
    if len(set(names)) != len(names): err.append('nombres de nodo repetidos')
    usesext = False
    for m in js['materials']:
        if 'emissiveFactor' in m and (min(m['emissiveFactor']) < 0 or max(m['emissiveFactor']) > 1): err.append('emissiveFactor fuera de [0,1]')
        if 'extensions' in m: usesext = True
    if usesext and 'KHR_materials_emissive_strength' not in js.get('extensionsUsed', []): err.append('extensionsUsed incompleto')
    # bbox mundial desde el archivo
    P = []
    def rec(i, Rp, tp):
        n = N[i]; R = Rp @ (quat2mat(n['rotation']) if 'rotation' in n else np.eye(3)); t = Rp @ np.array(n.get('translation', [0, 0, 0])) + tp
        if 'mesh' in n:
            for p in js['meshes'][n['mesh']]['primitives']: P.append(acc(p['attributes']['POSITION'])[1].astype(float) @ R.T + t)
        for c in n.get('children', []): rec(c, R, t)
    rec(js['scenes'][0]['nodes'][0], np.eye(3), np.zeros(3))
    P = np.vstack(P); lo, hi = P.min(0), P.max(0)
    return err, dict(tris=tris, verts=verts, kb=len(raw) / 1024, ext=(hi - lo), center=(hi + lo) / 2, nodes=names, mats=len(js['materials']))

# ===================================================== main
def main():
    ex = os.path.join(OUT, 'assets/3d/extras'); pa = os.path.join(OUT, 'assets/3d/parts'); dr = os.path.join(OUT, 'res/drawable-nodpi')
    for d in (ex, pa, dr): os.makedirs(d, exist_ok=True)
    jobs = [  # nombre, builder, carpeta, png, estilo, cámara (az, el), normalizar
        ('ssd_sata', build_ssd, pa, 'clay_ssd_sata.png', 'clay', (34, 34), False),
        ('nucleo_carga', build_nucleo, ex, 'model_nucleo_carga.png', 'tech', (30, 22), True),
        ('flota_hardware', build_flota, ex, 'model_flota_hardware.png', 'tech', (34, 24), True),
        ('caja_pedido', build_caja, ex, 'model_caja_pedido.png', 'tech', (36, 22), True),
        ('consola_admin', build_consola, ex, 'model_consola_admin.png', 'tech', (38, 26), True),
        ('router_senal', build_router, ex, 'model_router_senal.png', 'tech', (34, 22), True),
    ]
    report = []; imgs = []
    for name, fn, folder, png, style, (az, el), norm in jobs:
        root = fn()
        if norm: normalize(root, 0.40)
        p = os.path.join(folder, name + '.glb'); write_glb(p, root)
        err, st = validate_glb(p)
        im = render(root, 512, 2, az, el, style); im.save(os.path.join(dr, png))
        imgs.append((name, style, im)); report.append((name, err, st))
        print('%-16s tris=%5d  %6.1f KB  ext=%s  centro=%s  errores=%s' % (name, st['tris'], st['kb'], np.round(st['ext'], 3), np.round(st['center'], 4), err or 'OK'))
    # preview
    tw, th_, mg = 512, 512, 20
    W, H = 3 * tw + 4 * mg, 2 * (th_ + 44) + 3 * mg
    bg = np.zeros((H, W, 3), np.float32); bg[:] = np.array([0x0B, 0x0E, 0x14]) / 255
    yy, xx = np.mgrid[0:H, 0:W]
    for k in range(6):
        cx = mg + (k % 3) * (tw + mg) + tw / 2; cy = mg + (k // 3) * (th_ + 44 + mg) + th_ / 2
        g = np.exp(-(((xx - cx) / 240) ** 2 + ((yy - cy) / 220) ** 2))[..., None]
        bg += g * np.array([0.03, 0.07, 0.13])
    canvas = Image.fromarray((np.clip(bg, 0, 1) * 255).astype(np.uint8), 'RGB').convert('RGBA')
    dr_ = ImageDraw.Draw(canvas)
    try: font = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf', 20)
    except Exception: font = ImageFont.load_default()
    for k, (name, style, im) in enumerate(imgs):
        x = mg + (k % 3) * (tw + mg); y = mg + (k // 3) * (th_ + 44 + mg)
        canvas.alpha_composite(im, (x, y))
        dr_.text((x + 8, y + th_ + 8), name + '.glb' + ('   [clay]' if style == 'clay' else ''), fill=(148, 163, 184, 255), font=font)
    canvas.convert('RGB').save(os.path.join(OUT, 'preview_nuevos_modelos.png'))
    return report

if __name__ == '__main__':
    main()
