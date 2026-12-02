"""anim_scenes.py - 5 escenas hero animadas (bucle perfecto de 3.0 s) para el tema Ice Liquid Glass.
Cada escena devuelve dict(root, update(t), cam(t)->(az, el), ground_y, fit).
Todo movimiento es periódico en T=3 s: giros enteros, senos de período T, o fases fraccionarias (t/T mod 1).
"""
import math
import numpy as np
from tacna_glbkit import *
from studio_kit import lathe, bezier, tube
import build_nuevos as bn

T = 3.0; PI = math.pi; D = math.radians
def ph(t): return 2 * PI * t / T            # fase 0..2π en el bucle
def EM(name, hx, base, s, alpha=1.0): return mat(name, base, 0.0, 0.4, alpha=alpha, emis=hx, strength=s)

# ---------------- paleta Ice studio (metales claros, cristal tintado, emisivos de marca)
def ice_materials(tag):
    M = {}
    M['ti'] = mat(tag + '_ti', '#B8C3D3', .85, .26)          # titanio claro
    M['ti2'] = mat(tag + '_ti2', '#7D8DA6', .82, .30)        # titanio medio
    M['ti3'] = mat(tag + '_ti3', '#3A4A63', .75, .32)        # titanio oscuro (contraste)
    M['pearl'] = mat(tag + '_pearl', '#F3F6FB', .05, .35)
    M['matte'] = mat(tag + '_matte', '#2A3446', .45, .45)
    M['gl'] = mat(tag + '_glass', '#8DB8EC', .10, .05, alpha=.34)
    M['gl2'] = mat(tag + '_glass2', '#8DB8EC', .10, .05, alpha=.18)
    M['scr'] = mat(tag + '_screen', '#0E2148', .2, .15)
    M['blue'] = EM(tag + '_blue', '#1D63FF', '#0B2A80', 2.2); M['blueh'] = EM(tag + '_blue_hot', '#1D63FF', '#0B2A80', 3.0)
    M['blued'] = EM(tag + '_blue_dim', '#1D63FF', '#0B2A80', 1.2)
    M['cyan'] = EM(tag + '_cyan', '#0EA5E9', '#025E8C', 2.2); M['cyand'] = EM(tag + '_cyan_dim', '#0284C7', '#024A70', 1.3)
    M['em'] = EM(tag + '_emerald', '#059669', '#03462F', 2.2); M['emh'] = EM(tag + '_emerald_hot', '#10B981', '#03462F', 3.0)
    M['emd'] = EM(tag + '_emerald_dim', '#059669', '#03462F', 1.2)
    M['white'] = EM(tag + '_spark', '#DCEBFF', '#C9DBF5', 2.0)
    return M

def nodes(root): return {n.name: n for n, _, _ in walk(root)}
def remember(root):
    for n, _, _ in walk(root): n._R0, n._t0 = n.R.copy(), n.t.copy()
def S(s): return np.eye(3) * s

# =========================================================== 1. welcome_hero
def scene_welcome():
    M = ice_materials('wh')
    bn.TI, bn.TI2, bn.TI3, bn.MATT = M['ti2'], M['ti'], M['ti2'], M['matte']
    bn.PCB = mat('wh_pcb', '#16305E', .3, .4)
    bn.CY, bn.CYd, bn.CYs = M['cyan'], M['cyand'], EM('wh_screen', '#2B7BFF', '#0B2A80', 1.5)
    bn.BL, bn.BLd = M['blue'], M['blued']
    r = bn.build_flota(); r.children = [c for c in r.children if c.name != 'layers']
    normalize(r, 0.40)
    # aro de luz extra bajo el diorama + "respiración"
    halo = Node('halo_base', t=(0, -0.105, 0)); halo.part(torus(.235, .0016, 64, 4), M['cyand']); r.add(halo)
    remember(r); N = nodes(r)
    pulse_mats = [M['cyan'], M['blue']]; base_s = {id(m): m['estr'] for m in pulse_mats}
    def update(t):
        p = ph(t)
        N['floating_items'].t = N['floating_items']._t0 + [0, .010 * math.sin(p), 0]
        N['gpu_group'].R = N['gpu_group']._R0 @ ry(D(5) * math.sin(p + .6))
        N['ram_group'].t = N['ram_group']._t0 + [0, .006 * math.sin(p + 1.8), 0]
        N['microchip'].R = N['microchip']._R0 @ ry(2 * PI * t / T)
        N['particles'].R = ry(D(8) * math.sin(p))
        for f in ('fan_left', 'fan_right'): N[f].R = N[f]._R0 @ ry(-2 * PI * 3 * t / T)
        N['ring_tilt_spin'].R = ry(2 * PI * t / T)
        N['orbit_rings'].R = S(1 + .035 * math.sin(p)) @ ry(-2 * PI * t / T * 0.0)
        N['halo_base'].R = S(1 + .05 * math.sin(p + PI))
        for m in pulse_mats: m['estr'] = base_s[id(m)] * (1 + .25 * math.sin(p))
    return dict(root=r, update=update, cam=lambda t: (34, 22), fit=0.80)

# =========================================================== 2. login_acceso
def laptop_minimal(M, lid_deg=-108):
    lap = Node('laptop')
    W, Dp = .30, .21
    lap.part(rbox(W, .014, Dp, .005, 2), M['ti'], t=(0, .007, 0))
    lap.part(box(W - .03, .0012, .09, skip=('-y',)), M['gl'], t=(0, .0146, -.025))
    for rr in range(5):
        for c in range(12):
            lap.part(box(.018, .0016, .012, skip=('-y',)), M['ti2'], t=(-.112 + c * .0204, .0152, -.062 + rr * .018))
    lap.part(rbox(.09, .0012, .055, .004, 2), M['ti2'], t=(0, .0146, .065))
    lap.part(box(.24, .0012, .0018), M['blued'], t=(0, .0143, Dp / 2 - .002))
    lap.part(cyl(.005, .005, .26, 14), M['ti2'], R=rz(PI / 2), t=(0, .014, -Dp / 2 + .004))
    lid = Node('lid', t=(0, .014, -Dp / 2 + .004), R=rx(D(lid_deg))); lap.add(lid)
    lid.part(rbox(W, .007, Dp - .01, .003, 2), M['ti'], t=(0, .0035, (Dp - .01) / 2))
    lid.part(box(W - .022, .0012, Dp - .03, skip=('+y',)), M['scr'], t=(0, -.0006, (Dp - .01) / 2))
    lid.part(box(W - .022, .0014, Dp - .03, skip=('+y',)), M['gl2'], t=(0, -.0016, (Dp - .01) / 2))
    return lap

def scene_login():
    M = ice_materials('lg'); r = Node('login_acceso')
    pad = Node('pad'); r.add(pad)
    pad.part(cyl(.25, .25, .012, 64), M['pearl'], t=(0, .006, 0))
    pad.part(torus(.245, .0028, 72, 5), M['blued'], t=(0, .0125, 0))
    pad.part(cyl(.23, .23, .002, 64), M['ti'], t=(0, .0125, 0))
    lap = laptop_minimal(M); lap.t = np.array([0, .0135, -.02]); r.add(lap)
    # UI de pantalla: candado/anillo azul
    lid = [c for c in lap.children if c.name == 'lid'][0]
    lid.part(torus(.03, .0028, 40, 6), M['blue'], t=(0, -.003, .1))
    lid.part(box(.08, .0012, .006, skip=('+y',)), M['blued'], t=(0, -.0028, .15))
    lid.part(box(.06, .0012, .006, skip=('+y',)), M['blued'], t=(0, -.0028, .165))
    # escudo de acceso flotante
    sg = Node('shield_group', t=(0, .245, .085)); r.add(sg)
    sh = Node('shield'); sg.add(sh); sc = .19
    sh.part(extrude([(x * sc * 1.08, y * sc * 1.08) for x, y in bn.SHIELD], .016), M['ti'])
    sh.part(extrude([(x * sc, y * sc) for x, y in bn.SHIELD], .026), M['blue'])
    sh.part(extrude([(x * sc * .78, y * sc * .78) for x, y in bn.SHIELD], .030), M['pearl'])
    for sgn in (1, -1):
        sh.part(torus(.019, .0055, 28, 8), M['blueh'], R=rx(PI / 2), t=(0, .025, sgn * .016))
        sh.part(extrude([(-.012, -.005), (.012, -.005), (.007, -.05), (-.007, -.05)], .006), M['blueh'], t=(0, 0, sgn * .0165))
    halo = Node('halo', R=rx(D(90))); sg.add(halo)
    halo.part(torus(.135, .0022, 72, 5), M['cyand'])
    tilt = Node('orbit_tilt', R=rx(D(72)) @ rz(D(-14))); sg.add(tilt)
    orb = Node('orbit'); tilt.add(orb)
    orb.part(torus(.165, .0012, 80, 4), M['gl'])
    for k in range(6):
        a = 2 * PI * k / 6; sp = Node('spark_%d' % k, t=(.165 * math.cos(a), 0, .165 * math.sin(a))); orb.add(sp)
        sp.part(octa(.009, .014, .009), M['white'] if k % 2 else M['cyan'])
    beam = Node('beam', t=(0, .145, .085)); r.add(beam)
    beam.part(cyl(.012, .07, .11, 32), EM('lg_beam', '#1D63FF', '#7FA8FF', 1.0, alpha=.13))
    remember(r); N = nodes(r); bm = M['blue']; b0 = bm['estr']
    def update(t):
        p = ph(t)
        N['shield_group'].t = N['shield_group']._t0 + [0, .008 * math.sin(p), 0]
        N['shield'].R = ry(D(26) * math.sin(p))
        N['orbit'].R = ry(2 * PI * t / T)
        N['halo'].R = N['halo']._R0 @ S(1 + .06 * math.sin(p))
        for k in range(6):
            s = 0.55 + 0.55 * (0.5 + 0.5 * math.sin(p * 2 + k * PI / 3))
            N['spark_%d' % k].R = ry(4 * PI * t / T) @ S(s)
        bm['estr'] = b0 * (1 + .3 * math.sin(p))
    return dict(root=r, update=update, cam=lambda t: (30, 20), fit=0.80)

# =========================================================== 3. bienvenida_cliente
def scene_cliente():
    M = ice_materials('cl'); r = Node('setup_cliente')
    slab = Node('slab'); r.add(slab)
    slab.part(rbox(.62, .022, .34, .010, 3), M['pearl'], t=(0, .011, 0))
    slab.part(box(.60, .002, .0025), M['cyand'], t=(0, .016, .1705))
    # monitor curvo
    mon = Node('monitor', t=(-.05, .022, -.07)); r.add(mon)
    mon.part(rbox(.14, .006, .09, .003, 2), M['ti'], t=(0, .003, 0))
    mon.part(box(.022, .14, .012), M['ti'], R=rx(D(-6)), t=(0, .075, -.012))
    Rc, nseg, ang = .55, 16, D(52); H = .17; yc = .175
    for k in range(nseg):
        a0 = -ang / 2 + ang * (k + .5) / nseg; w = 2 * Rc * math.sin(ang / nseg / 2) * 1.004
        Rr = ry(-a0); cpos = np.array([Rc * math.sin(a0), yc, Rc - Rc * math.cos(a0) + .002])
        mon.part(box(w, H + .012, .010), M['ti'], R=Rr, t=cpos - Rr @ [0, 0, .006])
        mon.part(box(w, H, .002, skip=('-z',)), M['scr'], R=Rr, t=cpos)
        # contenido: gradiente azul->cian + "tarjetas"
        c = M['blue'] if k < nseg / 2 else M['cyan']
        if 2 <= k <= nseg - 3:
            mon.part(box(w * .8, .05 + .03 * math.sin(k * 1.3) ** 2, .0008, skip=('-z',)), c, R=Rr, t=cpos + Rr @ [0, -.04, .0015])
        mon.part(box(w, .004, .0008, skip=('-z',)), M['cyand'], R=Rr, t=cpos + Rr @ [0, .07, .0015])
    # torre PC con luz cian
    tw = Node('tower', t=(.22, .022, -.03)); r.add(tw)
    tw.part(rbox(.12, .26, .24, .008, 2), M['ti'], t=(0, .13, 0))
    tw.part(box(.002, .23, .21), M['gl'], t=(-.0605, .13, 0))
    tw.part(box(.1, .22, .2), M['matte'], t=(.008, .13, 0))
    tw.part(box(.004, .22, .003), M['cyan'], t=(-.056, .13, .105)); tw.part(box(.004, .003, .2), M['cyan'], t=(-.056, .242, 0))
    for k, y in enumerate((.06, .13, .2)):
        f = Node('fan_%d' % k, t=(0, y, .121)); tw.add(f)
        f.part(torus(.032, .0035, 36, 6), M['cyan'], R=rx(PI / 2))
        for b in range(7):
            a = 2 * PI * b / 7
            f.part(box(.026, .010, .0015), M['ti2'], R=rz(a) @ rx(D(20)), t=(.015 * math.cos(a), .015 * math.sin(a), 0))
        f.part(cyl(.007, .007, .004, 16), M['pearl'], R=rx(PI / 2))
    tw.part(box(.1, .22, .002), M['gl2'], t=(0, .13, .124))
    # teclado y mouse
    kb = Node('keyboard', t=(-.05, .022, .1), R=ry(D(4))); r.add(kb)
    kb.part(rbox(.27, .012, .085, .004, 2), M['ti'], t=(0, .006, 0))
    for rr in range(4):
        for c in range(14):
            kb.part(rbox(.0155, .006, .0155, .002, 1), M['pearl'], t=(-.122 + c * .0188, .014, -.028 + rr * .0188))
    kb.part(box(.26, .0015, .0025), M['cyan'], t=(0, .002, .0435))
    ms = Node('mouse', t=(.15, .022, .11), R=ry(D(-10))); r.add(ms)
    ms.part(sphere(.03, 20, 12).xf(np.diag([.7, .45, 1.0])), M['ti'], t=(0, .009, 0))
    ms.part(box(.0025, .006, .03), M['cyan'], t=(0, .021, -.012))
    remember(r); N = nodes(r); cm = M['cyan']; c0 = cm['estr']
    def update(t):
        p = ph(t)
        for k in range(3): N['fan_%d' % k].R = rz(2 * PI * 2 * t / T)
        cm['estr'] = c0 * (1 + .22 * math.sin(p))
    return dict(root=r, update=update, cam=lambda t: (24 + 16 * math.sin(ph(t)), 21 + 3 * math.sin(ph(t) + PI / 2)), fit=0.82)

# =========================================================== 4. bienvenida_admin
def scene_admin():
    M = ice_materials('ad')
    bn.TI, bn.TI2, bn.TI3 = M['ti2'], M['ti'], M['ti2']
    bn.GR, bn.GRd, bn.GRh = M['em'], M['emd'], M['emh']
    r = bn.build_consola(); normalize(r, 0.40); remember(r); N = nodes(r)
    beam = N['hologram_beam']; beam.parts = [(g, EM('ad_beam', '#10B981', '#8EE6C3', 1.0, alpha=.16)) for g, _ in beam.parts]
    pul = [M['em'], M['emh']]; b0 = {id(m): m['estr'] for m in pul}
    def update(t):
        p = ph(t)
        N['shield'].R = ry(2 * PI * t / T)
        N['halo_ring'].R = S(1 + .14 * math.sin(p))
        N['shield_group'].t = N['shield_group']._t0 + [0, .006 * math.sin(p), 0]
        for m in pul: m['estr'] = b0[id(m)] * (1 + .35 * math.sin(p))
    return dict(root=r, update=update, cam=lambda t: (36, 24), fit=0.80)

# =========================================================== 5. pedido_yape
def scene_pedido():
    M = ice_materials('pd')
    bn.TI, bn.TI2, bn.TI3, bn.GL = M['ti2'], M['ti'], M['ti2'], mat('pd_glass', '#9BD3C0', .10, .05, alpha=.28)
    bn.GR, bn.GRd, bn.GRh = M['em'], M['emd'], M['emh']
    bn.GRg = EM('pd_seal_glass', '#10B981', '#6FD3AE', 1.2, alpha=.30)
    r = bn.build_caja(); normalize(r, 0.40)
    lo, hi = world_bounds(r); gy = lo[1] - r.t[1]
    waves = Node('waves', t=(0, gy + .004, 0)); r.add(waves)
    wm = []
    for k in range(3):
        m = EM('pd_wave_%d' % k, '#10B981', '#7DE3BC', 1.8, alpha=.8); wm.append(m)
        w = Node('wave_%d' % k); waves.add(w); w.part(torus(.2, .0024, 72, 4), m)
    remember(r); N = nodes(r); pul = [M['emh']]; b0 = M['emh']['estr']
    def update(t):
        p = ph(t)
        N['beacon'].t = N['beacon']._t0 + [0, .008 * math.sin(p), 0]
        N['beacon_ring'].R = N['beacon_ring']._R0 @ ry(2 * PI * t / T)
        N['seal'].R = N['seal']._R0 @ S(1 + .06 * max(0, math.sin(p)) ** 2)
        for k in range(3):
            f = (t / T + k / 3) % 1.0
            N['wave_%d' % k].R = S(.55 + .75 * f)
            a = .85 * math.sin(PI * f) ** 1.5
            wm[k]['base'] = wm[k]['base'][:3] + (max(a, .001),); wm[k]['estr'] = 1.8 * a + .01
        M['emh']['estr'] = b0 * (1 + .3 * math.sin(p))
    return dict(root=r, update=update, cam=lambda t: (36, 22), fit=0.78)

SCENES = dict(anim_welcome_hero=scene_welcome, anim_login_acceso=scene_login, anim_bienvenida_cliente=scene_cliente,
              anim_bienvenida_admin=scene_admin, anim_pedido_yape=scene_pedido)
