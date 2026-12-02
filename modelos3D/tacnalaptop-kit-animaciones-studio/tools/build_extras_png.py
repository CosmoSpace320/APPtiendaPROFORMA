"""build_extras_png.py - regenera los 5 .glb animados de extras/ (mismo pipeline de build_menus_anim.py)
y sus PNG de respaldo 512x512 transparentes, renderizados DESDE el .glb, con luz de estudio y sombra de contacto.
Uso: python build_extras_png.py <carpeta_app_src_main>
"""
import os, sys, json, struct
import numpy as np
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, HERE)
out = os.path.abspath(sys.argv[1]); sys.argv = sys.argv[:1] + [out]
import build_menus_anim as bma          # aplica materiales aclarados para fondo claro
import build_nuevos as bn
from studio_kit import *

CAMS = dict(nucleo_carga=(30, 22), flota_hardware=(34, 24), caja_pedido=(36, 22), consola_admin=(38, 26), router_senal=(34, 22))
BUILD = dict(nucleo_carga=bn.build_nucleo, flota_hardware=bn.build_flota, caja_pedido=bn.build_caja,
             consola_admin=bn.build_consola, router_senal=bn.build_router)

def main():
    ex = os.path.join(out, 'assets/3d/extras'); dr = os.path.join(out, 'res/drawable-nodpi')
    os.makedirs(ex, exist_ok=True); os.makedirs(dr, exist_ok=True); rep = []
    for name, fn in BUILD.items():
        root = fn(); normalize(root, 0.40)
        p = os.path.join(ex, name + '.glb'); write_glb(p, root, anims=bma.anim_for(name, root))
        e1, st = bn.validate_glb(p); e2, dur = bma.validate_anim(p)
        r2, _ = load_glb(p); az, el = CAMS[name]
        P = world_points(r2); lo, hi = P.min(0), P.max(0); tgt = (lo + hi) / 2; tgt[1] -= (hi[1] - lo[1]) * .035
        im = frame(r2, 512, 2, az, el, 'studio', tgt, span_of(P, az, el, tgt), lo[1], fit=0.82)
        im.save(os.path.join(dr, 'model_%s.png' % name))
        print('%-15s tris=%5d %6.1f KB anim=%.1fs errores=%s' % (name, st['tris'], st['kb'], dur, (e1 + e2) or 'OK'))
        rep.append((name, e1 + e2, st))
    return rep

if __name__ == '__main__':
    main()
