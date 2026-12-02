#!/usr/bin/env python3
"""Genera el kit 'clay' de TacnaLaptop (GLB) desde cero. Solo numpy.
Uso: python3 generar_clay.py [carpeta_salida]   (por defecto ../out/parts)
Paleta editable en PALETTE: cambia un color y vuelve a correr el script."""
import json, math, os, sys
import numpy as np
from glbkit import Builder, T, rotx, roty, rotz

PALETTE = {  # nombre: (hex, rugosidad)
    "cream":    ("#E9E5DC", 0.90), "white":   ("#F6F4EF", 0.90),
    "graphite": ("#2C3038", 0.88), "graphite2": ("#3B404B", 0.88),
    "gray":     ("#9AA1AE", 0.85), "lightgray": ("#C8CCD3", 0.85),
    "screen":   ("#12161D", 0.35), "mint":     ("#2ED18B", 0.80),
    "orange":   ("#F26B38", 0.85), "yellow":   ("#F4C13D", 0.85),
    "blue":     ("#3B82D6", 0.85), "red":      ("#E5483A", 0.85),
    "gold":     ("#D9B25F", 0.60), "copper":   ("#D9793F", 0.55),
}
def new():
    b = Builder()
    for k, (h, r) in PALETTE.items(): b.mat(k, h, r)
    return b

# ------------------------------------------------------------------ CASE + ANCLAS
FZ, TRAY_FRONT = 0.115, -0.108
BOARD = (-0.04, 0.27, TRAY_FRONT)            # centro de la placa (cara trasera)
def anchors():
    A = BOARD; z = lambda rel: A[2] + rel
    d = {"slot_mobo": A,
         "slot_cpu": (A[0] - 0.03, A[1] + 0.05, z(0.0125)),
         "slot_cooler": (A[0] - 0.03, A[1] + 0.05, z(0.0161)),
         "slot_gpu": (0.12, A[1], A[2] + 0.045),
         "slot_psu": (-0.05, 0.025, TRAY_FRONT),
         "slot_ssd": (A[0] - 0.03, A[1] - 0.03, z(0.0095))}
    for i in range(4): d[f"slot_ram_{i+1}"] = (A[0] + 0.05 + 0.015 * i, A[1] - 0.02, z(0.010))
    return d
ANCH = anchors()

def part_gabinete(b):
    b.rbox("cream", (0.40, 0.025, 0.27), (0, 0.0125, 0), r=0.010)
    b.rbox("cream", (0.34, 0.40, 0.014), (0, 0.225, -0.115), r=0.007)
    for z in (FZ, -FZ):
        for x in (-0.186, 0.186): b.rbox("cream", (0.022, 0.43, 0.022), (x, 0.24, z), r=0.009)
        b.rbox("cream", (0.394, 0.022, 0.022), (0, 0.444, z), r=0.009)
    for x in (-0.186, 0.186): b.rbox("cream", (0.022, 0.022, 0.252), (x, 0.444, 0), r=0.009)
    # tablero perforado (cuadritos oscuros) sobre la bandeja
    for ix in range(14):
        for iy in range(17):
            x, y = -0.143 + ix * 0.022, 0.050 + iy * 0.0215
            b.rbox("graphite2", (0.008, 0.008, 0.0008), (x, y, TRAY_FRONT + 0.0004), seg=0)
    b.rbox("orange", (0.05, 0.008, 0.004), (0.0, 0.016, 0.1355), r=0.002, seg=2)
    for n, p in ANCH.items(): b.anchor(n, p)

def part_placa(b):
    b.rbox("graphite", (0.22, 0.24, 0.008), (0, 0, 0.004), r=0.005)
    z0 = 0.008
    b.rbox("graphite2", (0.056, 0.056, 0.003), (-0.03, 0.05, z0 + 0.0015), r=0.003)
    b.rbox("gray", (0.042, 0.042, 0.0015), (-0.03, 0.05, z0 + 0.00375), r=0.002)
    b.rbox("cream", (0.12, 0.026, 0.016), (-0.02, 0.105, z0 + 0.008), r=0.005)
    b.rbox("cream", (0.026, 0.10, 0.014), (-0.087, 0.06, z0 + 0.007), r=0.005)
    b.rbox("mint", (0.014, 0.004, 0.002), (-0.02, 0.105, z0 + 0.017), r=0.001, seg=1)
    for i in range(4): b.rbox("graphite2", (0.0065, 0.128, 0.007), (0.05 + 0.015 * i, 0.04, z0 + 0.0035), r=0.0015, seg=1)
    b.rbox("graphite2", (0.12, 0.008, 0.006), (-0.02, -0.075, z0 + 0.003), r=0.0015, seg=1)
    b.rbox("cream", (0.04, 0.04, 0.012), (0.075, -0.075, z0 + 0.006), r=0.005)
    b.rbox("graphite2", (0.075, 0.024, 0.0015), (-0.03, -0.03, z0 + 0.00075), r=0.002, seg=1)
    b.rbox("mint", (0.05, 0.003, 0.002), (-0.065, -0.105, z0 + 0.001), r=0.001, seg=1)

def part_cpu(b):
    b.rbox("gray", (0.036, 0.036, 0.0016), (0, 0, 0.0008), r=0.002, seg=2)
    b.rbox("lightgray", (0.030, 0.030, 0.002), (0, 0, 0.0026), r=0.0016, seg=2)
    b.rbox("mint", (0.012, 0.0025, 0.0006), (0, 0, 0.0036), r=0.0005, seg=1)
    b.rbox("gold", (0.004, 0.004, 0.0006), (-0.0135, 0.0135, 0.0036), r=0.0005, seg=1)

def part_cooler_stock(b):
    Z = rotx(90)
    b.rbox("graphite2", (0.074, 0.074, 0.008), (0, 0, 0.004), r=0.012)
    for sx in (-1, 1):
        for sy in (-1, 1): b.rbox("cream", (0.012, 0.012, 0.014), (sx * 0.031, sy * 0.031, 0.007), r=0.0045, seg=2)
    b.rcyl("cream", 0.031, 0.012, rr=0.004, xf=T(0, 0, 0.014) @ Z)
    b.rcyl("graphite", 0.027, 0.004, rr=0.001, xf=T(0, 0, 0.0165) @ Z)
    b.fan("lightgray", "mint", "cream", 0.027, 9, xf=T(0, 0, 0.019) @ Z)

def part_cooler_torre(b):
    Z = rotx(90)
    b.rbox("graphite2", (0.052, 0.052, 0.006), (0, 0, 0.003), r=0.008)
    for i in range(14):
        b.rbox("cream", (0.078, 0.116, 0.0018), (0, 0.0, 0.009 + i * 0.0032), r=0.0008, seg=1)
    for x in (-0.017, 0.017): b.rbox("copper", (0.006, 0.124, 0.006), (x, 0, 0.012), r=0.003, seg=2)
    for x in (-0.017, 0.017): b.rbox("copper", (0.006, 0.006, 0.040), (x, 0, 0.030), r=0.003, seg=2)  # tubos
    zf = 0.009 + 14 * 0.0032 + 0.002
    b.rbox("cream", (0.080, 0.116, 0.014), (0, 0, zf + 0.007), r=0.008)
    b.rcyl("graphite", 0.034, 0.003, rr=0.001, xf=T(0, 0, zf + 0.0135) @ Z)
    b.fan("lightgray", "mint", "cream", 0.033, 9, xf=T(0, 0, zf + 0.0155) @ Z)

def part_ram(b):   # de pie: largo Y, ancho Z, grosor X; origen = base, centro en X, cara trasera
    b.rbox("cream", (0.007, 0.115, 0.030), (0, 0.0575, 0.015), r=0.0025, seg=2)
    b.rbox("graphite2", (0.0012, 0.045, 0.020), (0.0036, 0.060, 0.015), r=0.0004, seg=1)
    b.rbox("mint", (0.0012, 0.004, 0.026), (0.0036, 0.108, 0.015), r=0.0004, seg=1)
    b.rbox("gold", (0.0050, 0.006, 0.026), (0, 0.003, 0.015), r=0.0008, seg=1)

def gpu(b, n):
    H = 0.09 * n - 0.01 if n == 3 else 0.185; W, D = 0.075, 0.036
    b.rbox("graphite", (W, H, D), (0, 0, D / 2), r=0.010)
    b.rbox("mint", (0.004, H * 0.8, 0.004), (W / 2 - 0.006, 0, D + 0.0005), r=0.001, seg=1)
    pitch = (H - 0.02) / n
    for k in range(n):
        y = -((n - 1) / 2) * pitch + k * pitch
        b.rcyl("graphite2", 0.031, 0.003, rr=0.001, xf=T(-0.004, y, D + 0.0005) @ rotx(90))
        b.fan("lightgray", "mint", "cream", 0.029, 9, xf=T(-0.004, y, D + 0.0025) @ rotx(90))
    for y in (-H * 0.35, H * 0.35): b.rcyl("lightgray", 0.004, 0.045, rr=0.001, xf=T(0, y, -0.0225) @ rotx(90))
def part_gpu(b): gpu(b, 3)
def part_gpu_compacta(b): gpu(b, 2)

def part_psu(b):
    W, H, D = 0.20, 0.10, 0.136
    b.rbox("graphite", (W, H, D), (0, H / 2, D / 2 - 0.0), r=0.010, xf=T(0, 0, 0))
    for r, m in ((0.040, "graphite2"), (0.034, "cream"), (0.028, "graphite2"), (0.020, "cream"), (0.013, "graphite2")):
        b.rcyl(m, r, 0.002, rr=0.0006, seg=36, xf=T(-0.03, H / 2, D + 0.0002) @ rotx(90))
    b.rbox("mint", (0.032, 0.006, 0.003), (0.06, 0.072, D), r=0.001, seg=1)
    b.rbox("orange", (0.012, 0.012, 0.003), (0.06, 0.04, D), r=0.002, seg=1)

def part_ssd(b):
    b.rbox("graphite", (0.070, 0.022, 0.0016), (0, 0, 0.0008), r=0.0006, seg=1)
    b.rbox("cream", (0.046, 0.020, 0.003), (-0.009, 0, 0.0031), r=0.001, seg=1)
    b.rbox("mint", (0.008, 0.003, 0.0006), (-0.009, 0, 0.0047), r=0.0004, seg=1)
    b.rbox("gold", (0.008, 0.020, 0.0008), (0.031, 0, 0.0012), r=0.0003, seg=1)

# ------------------------------------------------------------------ PERIFERICOS
def key_grid(b, cols, rows, x0, z0, pitch, key, mat="white", y=0.0, accent=None):
    for r in range(rows):
        for c in range(cols):
            m = accent if (accent and r == 0 and c == 0) else mat
            b.rbox(m, (key, 0.005, key), (x0 + c * pitch, y, z0 + r * pitch), r=0.0018, seg=1)

def part_laptop(b):
    W, D, H = 0.34, 0.23, 0.012
    b.rbox("cream", (W, H, D), (0, H / 2, 0), r=0.006)
    key_grid(b, 12, 5, -0.096, -0.045, 0.0175, 0.0145, "white", H + 0.0015)
    b.rbox("graphite2", (0.09, 0.0012, 0.055), (0, H + 0.0004, 0.075), r=0.003, seg=1)
    lid = rotx(-14) @ T(0, 0, 0)
    X = T(0, H, -D / 2 + 0.01) @ lid
    b.rbox("cream", (W, 0.225, 0.010), (0, 0.1125, 0.0), r=0.006, xf=X)
    b.rbox("screen", (0.314, 0.200, 0.0016), (0, 0.1125, 0.0052), r=0.003, xf=X)
    for (x, y, w, h, m) in ((-0.07, 0.15, 0.10, 0.04, "blue"), (-0.115, 0.095, 0.045, 0.07, "graphite2"),
                            (-0.04, 0.10, 0.07, 0.055, "red"), (0.03, 0.12, 0.08, 0.025, "yellow"), (0.075, 0.07, 0.085, 0.07, "mint")):
        b.rbox(m, (w, h, 0.003), (x, y, 0.0068), r=0.003, seg=1, xf=X)
    b.rbox("graphite2", (0.012, 0.012, 0.002), (0, 0.213, 0.0062), r=0.003, seg=1, xf=X)

def part_monitor(b):
    b.rbox("cream", (0.20, 0.012, 0.15), (0, 0.006, 0), r=0.006)
    b.rbox("cream", (0.03, 0.17, 0.02), (0, 0.095, -0.02), r=0.008)
    b.rbox("cream", (0.52, 0.31, 0.022), (0, 0.27, -0.01), r=0.010)
    b.rbox("screen", (0.49, 0.28, 0.002), (0, 0.27, 0.002), r=0.004)
    for (x, y, w, h, m) in ((-0.13, 0.31, 0.17, 0.08, "blue"), (-0.18, 0.21, 0.07, 0.12, "graphite2"),
                            (-0.04, 0.22, 0.11, 0.10, "red"), (0.07, 0.30, 0.12, 0.04, "yellow"), (0.13, 0.20, 0.14, 0.11, "mint")):
        b.rbox(m, (w, h, 0.004), (x, y, 0.004), r=0.004, seg=1)

def part_teclado(b):
    b.rbox("cream", (0.37, 0.016, 0.13), (0, 0.008, 0), r=0.008)
    key_grid(b, 14, 5, -0.1625, -0.045, 0.0245, 0.020, "white", 0.0185, accent="orange")
    b.rbox("white", (0.14, 0.005, 0.020), (-0.02, 0.0185, 0.0525), r=0.002, seg=1)

def part_mouse(b):
    b.rbox("cream", (0.060, 0.032, 0.100), (0, 0.016, 0), r=0.015, seg=4)
    b.rbox("graphite2", (0.008, 0.004, 0.020), (0, 0.033, -0.022), r=0.0018, seg=1)
    b.rbox("graphite", (0.0012, 0.0012, 0.044), (0, 0.0325, -0.028), r=0.0004, seg=0)

PARTS = {  # archivo: (funcion, extras)
    "gabinete": (part_gabinete, {"slot": "case"}),   "placa": (part_placa, {"slot": "mobo"}),
    "cpu": (part_cpu, {"slot": "cpu"}),              "cooler_stock": (part_cooler_stock, {"slot": "cooler"}),
    "cooler_torre": (part_cooler_torre, {"slot": "cooler"}), "ram": (part_ram, {"slot": "ram"}),
    "gpu": (part_gpu, {"slot": "gpu"}),              "gpu_compacta": (part_gpu_compacta, {"slot": "gpu"}),
    "psu": (part_psu, {"slot": "psu"}),              "ssd": (part_ssd, {"slot": "ssd"}),
    "laptop": (part_laptop, {"slot": "periferico"}), "monitor": (part_monitor, {"slot": "periferico"}),
    "teclado": (part_teclado, {"slot": "periferico"}), "mouse": (part_mouse, {"slot": "periferico"}),
}
# ---- pieza -> ancla donde va, para el modelo armado
ASSEMBLY = [("gabinete", None), ("placa", "slot_mobo"), ("psu", "slot_psu"), ("cpu", "slot_cpu"),
            ("cooler_stock", "slot_cooler"), ("ram", "slot_ram_1"), ("ram", "slot_ram_2"),
            ("ssd", "slot_ssd"), ("gpu", "slot_gpu")]

def build_part(name):
    b = new(); PARTS[name][0](b); return b
def build_assembled(cooler="cooler_stock", gpu_name="gpu"):
    b = new()
    for n, a in ASSEMBLY:
        n = {"cooler_stock": cooler, "gpu": gpu_name}.get(n, n)
        b.base = np.eye(4) if a is None else T(*ANCH[a])
        PARTS[n][0](b)
    b.base = np.eye(4)
    return b

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(__file__), "..", "out", "parts")
    os.makedirs(out, exist_ok=True)
    for n, (_, ex) in PARTS.items():
        data = build_part(n).to_glb(n, ex)
        open(os.path.join(out, n + ".glb"), "wb").write(data)
        print(f"{n:14s} {len(data)/1024:7.1f} KB")
    d = build_assembled().to_glb("pc_armada", {"slot": "hero"})
    open(os.path.join(out, "pc_armada.glb"), "wb").write(d); print(f"{'pc_armada':14s} {len(d)/1024:7.1f} KB")
    json.dump({k: [round(x, 4) for x in v] for k, v in ANCH.items()}, open(os.path.join(out, "anchors.json"), "w"), indent=2)
