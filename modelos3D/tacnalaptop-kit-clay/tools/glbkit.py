"""Nucleo comun: geometria 'clay' (cajas y cilindros redondeados, normales suaves) y escritor GLB.
Solo requiere numpy. Convencion: metros, Y arriba, el frente mira a +Z."""
import json, math, struct
import numpy as np

def srgb_to_linear(c):
    c = np.asarray(c, dtype=np.float64)
    return np.where(c <= 0.04045, c / 12.92, ((c + 0.055) / 1.055) ** 2.4)

def hex_rgb(h):
    h = h.lstrip("#")
    return [int(h[i:i + 2], 16) / 255.0 for i in (0, 2, 4)]

def T(x, y, z):
    m = np.eye(4); m[:3, 3] = (x, y, z); return m

def _rot(axis, deg):
    a = math.radians(deg); c, s = math.cos(a), math.sin(a); m = np.eye(4)
    i, j = {"x": (1, 2), "y": (2, 0), "z": (0, 1)}[axis]
    m[i, i], m[i, j], m[j, i], m[j, j] = c, -s, s, c
    return m
def rotx(d): return _rot("x", d)
def roty(d): return _rot("y", d)
def rotz(d): return _rot("z", d)

FACES = [(0, 1), (0, -1), (1, 1), (1, -1), (2, 1), (2, -1)]

def _axis_samples(h, r, seg):
    if seg <= 0 or r <= 0: return [-h, h]
    k = seg
    left = [-h + r * i / k for i in range(k + 1)]
    right = [h - r + r * i / k for i in range(k + 1)]
    return left + right

class Builder:
    def __init__(self):
        self.materials, self.parts, self.anchors = {}, {}, []
        self.base = np.eye(4)

    def mat(self, name, hex_color, rough=0.88, metal=0.0):
        base = srgb_to_linear(hex_rgb(hex_color)).tolist() + [1.0]
        self.materials[name] = {"name": name, "pbrMetallicRoughness": {
            "baseColorFactor": [round(v, 5) for v in base],
            "metallicFactor": metal, "roughnessFactor": rough}}

    def anchor(self, name, pos): self.anchors.append((name, tuple(pos)))

    def _add(self, material, pos, nrm, idx, xf):
        xf = self.base @ xf
        pos = np.asarray(pos, float); nrm = np.asarray(nrm, float); tri = np.asarray(idx, np.int64).reshape(-1, 3).copy()
        pw = (xf @ np.hstack([pos, np.ones((len(pos), 1))]).T).T[:, :3]
        nw = (xf[:3, :3] @ nrm.T).T
        nw /= np.linalg.norm(nw, axis=1, keepdims=True)
        p0, p1, p2 = pw[tri[:, 0]], pw[tri[:, 1]], pw[tri[:, 2]]
        fn = np.cross(p1 - p0, p2 - p0)
        an = nw[tri[:, 0]] + nw[tri[:, 1]] + nw[tri[:, 2]]
        flip = (fn * an).sum(1) < 0
        tri[flip] = tri[flip][:, [0, 2, 1]]
        ok = np.linalg.norm(fn, axis=1) > 1e-12   # descarta triangulos degenerados
        self.parts.setdefault(material, []).append((pw, nw, tri[ok].reshape(-1)))

    def rbox(self, material, size, center=(0, 0, 0), r=0.004, seg=2, xf=None):
        """Caja de bordes redondeados (el 'clay'). seg=0 -> caja plana de 24 vertices."""
        xf = np.eye(4) if xf is None else xf
        h = np.array(size, float) / 2
        r = min(r, 0.45 * float(h.min())) if seg > 0 else 0.0
        P, N, I = [], [], []
        for k, s in FACES:
            i, j = [a for a in range(3) if a != k]
            us, vs = _axis_samples(h[i], r, seg), _axis_samples(h[j], r, seg)
            base = len(P)
            for u in us:
                for v in vs:
                    p = np.zeros(3); p[k] = s * h[k]; p[i] = u; p[j] = v
                    if seg > 0 and r > 0:
                        inner = np.clip(p, -(h - r), h - r); d = p - inner
                        n = d / np.linalg.norm(d); P.append(inner + n * r); N.append(n)
                    else:
                        n = np.zeros(3); n[k] = s; P.append(p); N.append(n)
            nv = len(vs)
            for a in range(len(us) - 1):
                for b in range(nv - 1):
                    q = base + a * nv + b
                    I += [q, q + 1, q + nv + 1, q, q + nv + 1, q + nv]
        self._add(material, P, N, I, xf @ T(*center))

    def lathe(self, material, profile, seg=40, xf=None, center=(0, 0, 0)):
        """Superficie de revolucion alrededor de Y. profile = [(radio, y)] de abajo hacia arriba."""
        xf = np.eye(4) if xf is None else xf
        pr = np.array(profile, float); n = len(pr)
        t = np.zeros_like(pr)
        t[0] = pr[1] - pr[0]; t[-1] = pr[-1] - pr[-2]; t[1:-1] = pr[2:] - pr[:-2]
        pn = np.stack([t[:, 1], -t[:, 0]], 1); pn /= np.linalg.norm(pn, axis=1, keepdims=True)
        P, N, I = [], [], []
        for s in range(seg + 1):
            a = 2 * math.pi * s / seg; c, sn = math.cos(a), math.sin(a)
            for (rad, y), (nr, ny) in zip(pr, pn):
                P.append((rad * c, y, rad * sn)); N.append((nr * c, ny, nr * sn))
        for s in range(seg):
            for q in range(n - 1):
                a = s * n + q; b = (s + 1) * n + q
                I += [a, b, b + 1, a, b + 1, a + 1]
        self._add(material, P, N, I, xf @ T(*center))

    def rcyl(self, material, radius, height, rr=0.003, seg=40, xf=None, center=(0, 0, 0), arc=3):
        """Cilindro (eje Y) con borde redondeado."""
        rr = min(rr, radius * 0.9, height * 0.45); h = height / 2
        prof = [(0, -h)]
        for i in range(arc + 1):   # esquina inferior
            a = -math.pi / 2 + (math.pi / 2) * i / arc
            prof.append((radius - rr + rr * math.cos(a), -h + rr + rr * math.sin(a)))
        for i in range(arc + 1):   # esquina superior
            a = (math.pi / 2) * i / arc
            prof.append((radius - rr + rr * math.cos(a), h - rr + rr * math.sin(a)))
        prof.append((0, h))
        # elimina puntos repetidos
        out = [prof[0]]
        for p in prof[1:]:
            if abs(p[0] - out[-1][0]) > 1e-9 or abs(p[1] - out[-1][1]) > 1e-9: out.append(p)
        self.lathe(material, out, seg, xf, center)

    def fan(self, m_blade, m_hub, m_ring, radius, blades=9, depth=0.004, xf=None):
        """Ventilador con eje Y (usa rotx(90) para que mire a +Z)."""
        xf = np.eye(4) if xf is None else xf
        hub = radius * 0.24
        self.rcyl(m_hub, hub, depth * 1.6, rr=0.0015, seg=24, xf=xf)
        L, W = radius * 0.62, radius * 0.36
        for k in range(blades):
            a = 360.0 * k / blades
            self.rbox(m_blade, (L, depth * 0.45, W), r=0.001, seg=1,
                      xf=xf @ roty(a) @ T(hub * 0.8 + L / 2, 0, 0) @ rotx(24))

    def to_glb(self, name, extras=None):
        bin_data = bytearray(); views, accs, prims, mats = [], [], [], []
        def push(arr, target):
            while len(bin_data) % 4: bin_data.append(0)
            views.append({"buffer": 0, "byteOffset": len(bin_data), "byteLength": arr.nbytes, "target": target})
            bin_data.extend(arr.tobytes()); return len(views) - 1
        for mname in [m for m in self.materials if m in self.parts]:
            pos, nrm, idx, off = [], [], [], 0
            for p, n, i in self.parts[mname]:
                pos.append(p); nrm.append(n); idx.append(i + off); off += len(p)
            pos = np.vstack(pos).astype("<f4"); nrm = np.vstack(nrm).astype("<f4"); idx = np.concatenate(idx)
            small = off < 65535; idx = idx.astype("<u2" if small else "<u4")
            vp, vn, vi = push(pos, 34962), push(nrm, 34962), push(idx, 34963)
            base = len(accs)
            accs += [{"bufferView": vp, "componentType": 5126, "count": len(pos), "type": "VEC3",
                      "min": pos.min(0).tolist(), "max": pos.max(0).tolist()},
                     {"bufferView": vn, "componentType": 5126, "count": len(nrm), "type": "VEC3"},
                     {"bufferView": vi, "componentType": 5123 if small else 5125, "count": len(idx), "type": "SCALAR"}]
            prims.append({"attributes": {"POSITION": base, "NORMAL": base + 1}, "indices": base + 2, "material": len(mats)})
            mats.append(self.materials[mname])
        while len(bin_data) % 4: bin_data.append(0)
        nodes = [{"name": name, "mesh": 0}]
        if self.anchors: nodes[0]["children"] = list(range(1, 1 + len(self.anchors)))
        if extras: nodes[0]["extras"] = extras
        for an, p in self.anchors: nodes.append({"name": an, "translation": [round(v, 5) for v in p]})
        gltf = {"asset": {"version": "2.0", "generator": "tacnalaptop-clay-kit"}, "scene": 0,
                "scenes": [{"nodes": [0]}], "nodes": nodes, "meshes": [{"name": name, "primitives": prims}],
                "materials": mats, "accessors": accs, "bufferViews": views,
                "buffers": [{"byteLength": len(bin_data)}]}
        js = json.dumps(gltf, separators=(",", ":")).encode()
        while len(js) % 4: js += b" "
        total = 12 + 8 + len(js) + 8 + len(bin_data)
        return (struct.pack("<III", 0x46546C67, 2, total) + struct.pack("<II", len(js), 0x4E4F534A) + js +
                struct.pack("<II", len(bin_data), 0x004E4942) + bytes(bin_data))
