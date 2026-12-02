"""build_ilustraciones.py - 3 ilustraciones 3D (320x320 PNG transparente + sombra suave) para estados vacíos/confirmación.
Uso: python build_ilustraciones.py <carpeta_app_src_main>
"""
import os, sys, math
import numpy as np
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, HERE)
_argv = sys.argv[:]; sys.argv = sys.argv[:1]
from studio_kit import *
import anim_scenes as A
import build_nuevos as bn
sys.argv = _argv
PI = math.pi; D = math.radians

def illus_sin_pedidos():
    M = A.ice_materials('ip'); r = Node('illus_sin_pedidos')
    S_, H = .20, .15; y0 = 0.0
    r.part(cyl(.16, .16, .008, 64), M['pearl'], t=(0, .004, 0)); r.part(torus(.156, .0022, 64, 4), M['blued'], t=(0, .0082, 0))
    b = Node('box', t=(0, .008, 0)); r.add(b); h = S_ / 2; e = .009
    b.part(box(S_, .004, S_), M['ti2'], t=(0, .002, 0))
    for sx in (-1, 1):
        for sz in (-1, 1): b.part(rbox(e, H, e, .003, 1), M['ti'], t=(sx * (h - e / 2), H / 2, sz * (h - e / 2)))
    for sz in (-1, 1): b.part(rbox(S_, e, e, .003, 1), M['ti'], t=(0, H - e / 2, sz * (h - e / 2)))
    for sx in (-1, 1): b.part(rbox(e, e, S_ - 2 * e, .003, 1), M['ti'], t=(sx * (h - e / 2), H - e / 2, 0))
    for ax, sg in ((0, 1), (0, -1), (2, 1), (2, -1)):
        d = [S_ - .01] * 3; d[1] = H - .01; d[ax] = .003; t = [0, H / 2, 0]; t[ax] = sg * (h - .004)
        b.part(box(*d), M['gl'], t=tuple(t))
    # solapas abiertas (cristal con marco de titanio)
    for k, (ax, sg) in enumerate(((2, 1), (2, -1), (0, 1), (0, -1))):
        ang = D(128 if k < 2 else 112)
        if ax == 2: fl = Node('flap_%d' % k, t=(0, H, sg * h), R=rx(sg * ang))
        else: fl = Node('flap_%d' % k, t=(sg * h, H, 0), R=rz(-sg * ang))
        b.add(fl); L = .09
        if ax == 2:
            fl.part(box(S_ - .012, .003, L), M['gl'], t=(0, 0, -sg * L / 2))
            fl.part(box(S_ - .012, .006, .006), M['ti'], t=(0, 0, -sg * (L - .003)))
        else:
            fl.part(box(L, .003, S_ - .012), M['gl'], t=(-sg * L / 2, 0, 0))
            fl.part(box(.006, .006, S_ - .012), M['ti'], t=(-sg * (L - .003), 0, 0))
    # destello azul flotando sobre la caja vacía
    sp = Node('sparkle', t=(0, H + .075, 0)); b.add(sp)
    sp.part(octa(.022, .042, .022), M['blueh'])
    sp.part(torus(.045, .0022, 48, 5), M['cyan'], R=rx(D(14)))
    for (x, y, z, s) in ((.06, .03, .02, .007), (-.055, -.01, .03, .006), (.02, .06, -.04, .005), (-.03, .05, -.03, .005)):
        sp.part(octa(s, s * 1.6, s), M['white'], t=(x, y, z))
    b.part(cyl(.01, .055, .07, 32), A.EM('ip_beam', '#1D63FF', '#8FB1FF', 1.0, alpha=.14), t=(0, H + .02, 0))
    return r, (32, 24)

def illus_sin_notificaciones():
    M = A.ice_materials('in'); r = Node('illus_sin_notificaciones')
    r.part(cyl(.12, .12, .008, 64), M['pearl'], t=(0, .004, 0)); r.part(torus(.116, .002, 64, 4), M['cyand'], t=(0, .0082, 0))
    bell = Node('bell', t=(0, .03, 0), R=rz(D(-10))); r.add(bell)
    prof = [(.112, 0.0), (.110, .006), (.098, .016), (.085, .03), (.076, .06), (.072, .10), (.066, .135), (.054, .16), (.034, .174), (.012, .18), (.001, .181)]
    bell.part(lathe(prof, 48), M['gl'])
    bell.part(lathe([(r_ * .9, y * .95 + .004) for r_, y in prof], 40), A.mat('in_inner', '#C8DCF6', .1, .2, alpha=.22))
    bell.part(torus(.111, .0055, 64, 8), M['ti'], t=(0, .001, 0))
    bell.part(torus(.074, .0025, 56, 5), M['ti'], t=(0, .07, 0))
    bell.part(torus(.016, .0045, 28, 6), M['ti'], R=rx(PI / 2), t=(0, .196, 0))
    bell.part(cyl(.003, .003, .05, 10), M['ti2'], t=(0, .02, 0))
    bell.part(sphere(.017, 20, 12), M['ti'], t=(0, -.008, 0))
    dot = Node('dot', t=(.085, .225, .02)); r.add(dot)
    dot.part(sphere(.026, 28, 16), A.EM('in_mint', '#2ED18B', '#1A9E66', 1.6))
    dot.part(torus(.034, .0022, 40, 5), A.EM('in_mint_ring', '#2ED18B', '#BFF2DB', 1.2, alpha=.5), R=rx(PI / 2))
    for (x, y, z, s) in ((-.11, .18, .02, .006), (-.08, .24, -.02, .005), (.13, .12, .0, .005)):
        r.part(octa(s, s * 1.6, s), M['white'], t=(x, y, z))
    return r, (24, 14)

def illus_pago_confirmado():
    M = A.ice_materials('pc'); r = Node('illus_pago_confirmado')
    r.part(cyl(.13, .14, .016, 64), M['ti'], t=(0, .008, 0)); r.part(torus(.128, .0025, 64, 4), M['em'], t=(0, .0165, 0))
    r.part(cyl(.012, .07, .07, 32), A.EM('pc_beam', '#10B981', '#8EE6C3', 1.0, alpha=.15), t=(0, .05, 0))
    med = Node('medallion', t=(0, .19, 0), R=ry(D(-16))); r.add(med)
    med.part(cyl(.14, .14, .016, 64), M['ti'], R=rx(PI / 2))
    med.part(torus(.14, .009, 64, 8), M['ti'], R=rx(PI / 2))
    med.part(torus(.122, .0028, 64, 5), M['emd'], R=rx(PI / 2), t=(0, 0, .009))
    sc = .21
    med.part(extrude([(x * sc, y * sc) for x, y in bn.SHIELD], .034), A.mat('pc_emerald_solid', '#059669', .15, .35))
    med.part(extrude([(x * sc * .84, y * sc * .84) for x, y in bn.SHIELD], .040), M['em'])
    ck = A.mat('pc_check', '#F4FFFA', .05, .3, emis='#D9FFF0', strength=0.6)
    med.part(rbox(.034, .014, .014, .005, 2), ck, R=rz(D(-45)), t=(-.022, -.006, .025))
    med.part(rbox(.072, .014, .014, .005, 2), ck, R=rz(D(48)), t=(.014, .014, .025))
    for sgn in (-1,):
        med.part(rbox(.034, .014, .012, .005, 2), ck, R=rz(D(45)), t=(-.022, -.006, -.024))
        med.part(rbox(.072, .014, .012, .005, 2), ck, R=rz(D(-48)), t=(.014, .014, -.024))
    orb = Node('orbit', R=rx(D(76)) @ rz(D(10)), t=(0, .19, 0)); r.add(orb)
    orb.part(torus(.185, .0018, 96, 4), M['emd'])
    for k in range(3):
        a = 2 * PI * k / 3 + .4; orb.part(octa(.008, .013, .008), M['white'] if k else M['emh'], t=(.185 * math.cos(a), 0, .185 * math.sin(a)))
    return r, (26, 14)

def main(out):
    dr = os.path.join(out, 'res/drawable-nodpi'); os.makedirs(dr, exist_ok=True); ims = []
    for fn in (illus_sin_pedidos, illus_sin_notificaciones, illus_pago_confirmado):
        root, (az, el) = fn()
        P = world_points(root); lo, hi = P.min(0), P.max(0); tgt = (lo + hi) / 2; tgt[1] -= (hi[1] - lo[1]) * .04
        im = frame(root, 320, 3, az, el, 'studio', tgt, span_of(P, az, el, tgt), lo[1], fit=0.80)
        im.save(os.path.join(dr, root.name + '.png')); ims.append((root.name, im)); print(root.name, 'OK')
    return ims

if __name__ == '__main__':
    main(os.path.abspath(sys.argv[1]))
