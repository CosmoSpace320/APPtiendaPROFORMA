"""render_anim.py - renderiza una escena hero a Animated WebP + GIF (540x540, 30 fps, 90 frames, 3.0 s).
Uso: python render_anim.py <nombre_escena> <carpeta_salida> [--preview]
"""
import os, sys, math, pickle
import numpy as np
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, HERE)
_argv = sys.argv[:]; sys.argv = sys.argv[:1]
from studio_kit import *
import anim_scenes as A
sys.argv = _argv

SIZE, FPS, SECS = 540, 30, 3.0
NF = int(FPS * SECS)

def setup(name):
    sc = A.SCENES[name]()
    root, upd, camf = sc['root'], sc['update'], sc['cam']
    # encuadre fijo: punto objetivo y tamaño = envolvente de todos los frames muestreados
    pts = []
    for k in range(0, NF, 6):
        upd(k / FPS); pts.append(world_points(root))
    P = np.vstack(pts); lo, hi = P.min(0), P.max(0)
    target = (lo + hi) / 2; target[1] -= (hi[1] - lo[1]) * 0.04          # deja aire para la sombra
    span = max(span_of(P, *camf(k / FPS), target) for k in range(0, NF, 6))
    return sc, target, span, lo[1]

def render_frames(name, idx=None, ss=2):
    sc, target, span, gy = setup(name)
    out = []
    for k in (range(NF) if idx is None else idx):
        t = k / FPS; sc['update'](t); az, el = sc['cam'](t)
        out.append(frame(sc['root'], SIZE, ss, az, el, 'studio', target, span, gy, fit=sc['fit']))
    return out

if __name__ == '__main__':
    name, outdir = sys.argv[1], sys.argv[2]; os.makedirs(outdir, exist_ok=True)
    if '--preview' in sys.argv:
        fr = render_frames(name, [0, 22, 45, 67])
        for i, f in zip([0, 22, 45, 67], fr): f.save(os.path.join(outdir, '%s_f%02d.png' % (name, i)))
    else:
        fr = render_frames(name)
        with open(os.path.join(outdir, name + '.frames.pkl'), 'wb') as fh:
            pickle.dump([(f.size, f.tobytes()) for f in (fr[0], fr[15], fr[30], fr[45], fr[60], fr[75])], fh)
        save_webp_gif(fr, os.path.join(outdir, name + '.webp'), os.path.join(outdir, name + '.gif'), int(SECS * 1000))
        print(name, 'OK', os.path.getsize(os.path.join(outdir, name + '.webp')) // 1024, 'KB webp',
              os.path.getsize(os.path.join(outdir, name + '.gif')) // 1024, 'KB gif')
