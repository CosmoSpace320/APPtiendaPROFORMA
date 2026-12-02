#!/usr/bin/env python3
"""Render de comprobacion (numpy + PIL) leyendo los .glb reales. Sombreado suave, luz calida de mesa.
Uso: python3 render_glb.py archivo.glb salida.png [yaw] [pitch] [tam] [transparente 0/1]"""
import json, struct, sys, math
import numpy as np
from PIL import Image

def load(path):
    d = open(path, "rb").read()
    assert struct.unpack_from("<III", d, 0)[0] == 0x46546C67
    jl, _ = struct.unpack_from("<II", d, 12); g = json.loads(d[20:20 + jl])
    bl, _ = struct.unpack_from("<II", d, 20 + jl); blob = d[28 + jl: 28 + jl + bl]
    def rd(i):
        a = g["accessors"][i]; v = g["bufferViews"][a["bufferView"]]
        dt = {5126: "<f4", 5123: "<u2", 5125: "<u4"}[a["componentType"]]; n = {"SCALAR": 1, "VEC3": 3}[a["type"]]
        x = np.frombuffer(blob, dt, a["count"] * n, v["byteOffset"]); return x.reshape(-1, n) if n > 1 else x
    out = []
    for p in g["meshes"][0]["primitives"]:
        m = g["materials"][p["material"]]["pbrMetallicRoughness"]["baseColorFactor"][:3]
        col = np.where(np.array(m) <= 0.0031308, np.array(m) * 12.92, 1.055 * np.array(m) ** (1 / 2.4) - 0.055)
        out.append((rd(p["attributes"]["POSITION"]).astype(float), rd(p["attributes"]["NORMAL"]).astype(float),
                    rd(p["indices"]).astype(int).reshape(-1, 3), col))
    return out

def render(meshes, yaw=-32, pitch=18, size=900, ss=2, transparent=False, bg=(24, 20, 18), table=False):
    allp = np.vstack([m[0] for m in meshes]); lo, hi = allp.min(0), allp.max(0)
    c = (lo + hi) / 2; R = np.linalg.norm(hi - lo) / 2
    ya, pa = math.radians(yaw), math.radians(pitch)
    cam_dir = np.array([math.sin(ya) * math.cos(pa), math.sin(pa), math.cos(ya) * math.cos(pa)])
    fwd = -cam_dir; right = np.cross(fwd, [0, 1, 0]); right /= np.linalg.norm(right); up = np.cross(right, fwd)
    dist = R * 3.2; eye = c + cam_dir * dist; f = 1.0 / math.tan(math.radians(14))
    W = H = size * ss
    zb = np.full((H, W), np.inf); img = np.zeros((H, W, 3)); alpha = np.zeros((H, W))
    L1 = np.array([0.5, 0.8, 0.55]); L1 /= np.linalg.norm(L1)      # luz principal (arriba-derecha-frente)
    L2 = np.array([-0.7, 0.25, 0.3]); L2 /= np.linalg.norm(L2)     # relleno
    def proj(p):
        q = p - eye; x, y, z = q @ right, q @ up, q @ fwd
        return np.stack([W / 2 + f * x / z * W / 2 * 0.62, H / 2 - f * y / z * W / 2 * 0.62, z], 1)
    for pos, nrm, tri, col in meshes:
        s = proj(pos)
        for t in tri:
            a, b, d = s[t[0]], s[t[1]], s[t[2]]
            x0, x1 = int(max(min(a[0], b[0], d[0]), 0)), int(min(max(a[0], b[0], d[0]) + 1, W - 1))
            y0, y1 = int(max(min(a[1], b[1], d[1]), 0)), int(min(max(a[1], b[1], d[1]) + 1, H - 1))
            if x1 <= x0 or y1 <= y0: continue
            den = (b[1] - d[1]) * (a[0] - d[0]) + (d[0] - b[0]) * (a[1] - d[1])
            if abs(den) < 1e-12: continue
            xs, ys = np.meshgrid(np.arange(x0, x1) + 0.5, np.arange(y0, y1) + 0.5)
            l1 = ((b[1] - d[1]) * (xs - d[0]) + (d[0] - b[0]) * (ys - d[1])) / den
            l2 = ((d[1] - a[1]) * (xs - d[0]) + (a[0] - d[0]) * (ys - d[1])) / den
            l3 = 1 - l1 - l2; m = (l1 >= 0) & (l2 >= 0) & (l3 >= 0)
            if not m.any(): continue
            z = l1 * a[2] + l2 * b[2] + l3 * d[2]
            sub = zb[y0:y1, x0:x1]; vis = m & (z < sub)
            if not vis.any(): continue
            n = (l1[..., None] * nrm[t[0]] + l2[..., None] * nrm[t[1]] + l3[..., None] * nrm[t[2]])
            n /= np.linalg.norm(n, axis=2, keepdims=True) + 1e-9
            diff = np.clip(n @ L1, 0, 1) * 0.62 + np.clip(n @ L2, 0, 1) * 0.16
            hemi = 0.30 + 0.16 * n[..., 1]                       # cielo/suelo
            rim = (1 - np.clip(n @ cam_dir, 0, 1)) ** 3 * 0.10   # borde suave tipo clay
            shade = (diff + hemi + rim)[..., None]
            px = np.clip(col * shade * np.array([1.02, 1.0, 0.97]), 0, 1)
            sub[vis] = z[vis]; img[y0:y1, x0:x1][vis] = px[vis]; alpha[y0:y1, x0:x1][vis] = 1
    if transparent:
        rgba = np.dstack([img, alpha]); im = Image.fromarray((rgba * 255).astype(np.uint8), "RGBA")
    else:
        bgc = np.array(bg) / 255.0; rgb = img * alpha[..., None] + bgc * (1 - alpha[..., None])
        im = Image.fromarray((rgb * 255).astype(np.uint8), "RGB")
    return im.resize((size, size), Image.LANCZOS)

if __name__ == "__main__":
    a = sys.argv
    render(load(a[1]), float(a[3]) if len(a) > 3 else -32, float(a[4]) if len(a) > 4 else 18,
           int(a[5]) if len(a) > 5 else 900, 2, bool(int(a[6])) if len(a) > 6 else False).save(a[2])
