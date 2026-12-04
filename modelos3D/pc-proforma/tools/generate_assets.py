from __future__ import annotations

import math
import os
import sys
from pathlib import Path

import numpy as np


ROOT = Path(__file__).resolve().parents[1]
PARTS = ROOT / "app" / "src" / "main" / "assets" / "3d" / "parts"
PREVIEWS = ROOT / "previews"
KIT_DIR = Path(os.environ.get(
    "TACNA_GLBKIT_DIR",
    r"D:\Descargas D\tacnalaptop-animaciones-ui\tacnalaptop-animaciones-ui\tools",
))
sys.path.insert(0, str(KIT_DIR))

import tacna_glbkit as K
import studio_kit as S


MATTE = K.mat("pc_matte_graphite", "#11151c", metal=0.12, rough=0.72)
PCB = K.mat("pcb_black", "#11151c", metal=0.08, rough=0.78)
TRACK = K.mat("pcb_trace", "#1f2937", metal=0.38, rough=0.48)
ALUMINUM = K.mat("anodized_graphite", "#2b323d", metal=0.78, rough=0.34)
FIN = K.mat("dark_anodized_fin", "#262c36", metal=0.82, rough=0.31)
STEEL = K.mat("brushed_steel", "#8d99a8", metal=0.88, rough=0.28)
COPPER = K.mat("copper_coldplate", "#b66a3c", metal=0.84, rough=0.29)
GOLD = K.mat("gold_contacts", "#c79a39", metal=0.82, rough=0.24)
BLACK = K.mat("black_polymer", "#090b10", metal=0.05, rough=0.62)
PLASTIC = K.mat("dark_polymer", "#202833", metal=0.12, rough=0.48)
FAN = K.mat("fan_blade_polymer", "#171c24", metal=0.18, rough=0.42)
CYAN = K.mat("rgb_cyan", "#24ffd0", metal=0.0, rough=0.3, emis="#24ffd0", strength=0.8)
ICE = K.mat("rgb_ice", "#43bfff", metal=0.0, rough=0.28, emis="#43bfff", strength=0.7)
SCREEN = K.mat("display_glass", "#101827", metal=0.18, rough=0.22, emis="#17395e", strength=0.35)
KEYCAP = K.mat("keycap_graphite", "#303844", metal=0.12, rough=0.48)
WHITE = K.mat("legend_ice", "#bdefff", metal=0.0, rough=0.35, emis="#4fcfff", strength=0.75)
RUBBER = K.mat("rubber", "#090b0f", metal=0.0, rough=0.82)

RX90 = K.rx(math.pi / 2)
RX_NEG90 = K.rx(-math.pi / 2)
RY90 = K.ry(math.pi / 2)
RZ90 = K.rz(math.pi / 2)


def add_box(node, material, size, position, rotation=None):
    node.part(K.box(*size), material, R=rotation, t=position)


def add_cylinder(node, material, radius, depth, position, axis="z", segments=16):
    rotation = {
        "y": None,
        "z": RX90,
        "x": RZ90,
    }[axis]
    node.part(K.cyl(radius, radius, depth, seg=segments), material, R=rotation, t=position)


def add_sphere(node, material, radius, position, scale=(1.0, 1.0, 1.0), segments=16, rings=10):
    geometry = K.sphere(radius, seg=segments, rings=rings)
    if scale != (1.0, 1.0, 1.0):
        scale_matrix = np.diag(np.asarray(scale, dtype=float))
        geometry = K.Geom(
            geometry.v @ scale_matrix.T,
            geometry.n @ np.linalg.inv(scale_matrix),
            geometry.i,
            fix=False,
        )
    node.part(geometry, material, t=position)


def add_tube(node, material, points, radius, sides=8):
    node.part(S.tube(np.asarray(points, dtype=float), radius, m=sides), material)


def blade_geometry(radius, blade_count=7, thickness=0.0018):
    vertices = []
    normals = []
    indices = []
    inner = radius * 0.18
    for blade in range(blade_count):
        start = blade * 2.0 * math.pi / blade_count
        outline = [
            (inner, start),
            (radius * 0.53, start + 0.13),
            (radius, start + 0.43),
            (radius * 0.91, start + 0.58),
            (radius * 0.48, start + 0.36),
        ]
        points = [(r * math.cos(angle), r * math.sin(angle)) for r, angle in outline]
        base = len(vertices)
        vertices.extend((x, thickness * 0.5, z) for x, z in points)
        normals.extend([(0.0, 1.0, 0.0)] * len(points))
        vertices.extend((x, -thickness * 0.5, z) for x, z in points)
        normals.extend([(0.0, -1.0, 0.0)] * len(points))
        count = len(points)
        for index in range(1, count - 1):
            indices.append((base, base + index, base + index + 1))
            indices.append((base + count, base + count + index + 1, base + count + index))
        for index in range(count):
            next_index = (index + 1) % count
            indices.extend((
                (base + index, base + count + index, base + count + next_index),
                (base + index, base + count + next_index, base + next_index),
            ))
    return K.Geom(vertices, normals, indices)


def add_fan(root, center, radius, axis="y", index=1, blade_color=FAN, ring_color=CYAN):
    axis_rotation = RX90 if axis == "z" else None
    axis_node = K.Node(f"fan_axis_{index}", t=center, R=axis_rotation)
    root.add(axis_node)

    frame = K.Node(f"fan_frame_{index}")
    frame.part(K.torus(radius * 0.94, radius * 0.055, M=32, m=8), ALUMINUM)
    axis_node.add(frame)

    ring_name = "rgb_ring" if index == 1 else f"rgb_ring_{index}"
    ring = K.Node(ring_name)
    ring.part(K.torus(radius * 0.82, radius * 0.032, M=32, m=8), ring_color)
    axis_node.add(ring)

    blades_name = "fan_blades" if index == 1 else f"fan_blades_{index}"
    blades = K.Node(blades_name)
    blades.part(blade_geometry(radius * 0.78), blade_color)
    axis_node.add(blades)

    hub = K.Node(f"fan_hub_{index}")
    hub.part(K.sphere(radius * 0.19, seg=16, rings=8), BLACK)
    axis_node.add(hub)
    return blades


def add_bolt_ring(node, cx, cy, cz, radius, count=4, material=STEEL):
    for index in range(count):
        angle = math.tau * index / count
        add_cylinder(
            node, material, 0.0014, 0.001,
            (cx + math.cos(angle) * radius, cy + math.sin(angle) * radius, cz),
            axis="z", segments=8,
        )


def build_motherboard():
    root = K.Node("placa")
    root.part(K.box(0.22, 0.24, 0.008), PCB, t=(0.0, 0.0, 0.004))

    # Keep the board socket centers tied to the reference app's local XY coordinates.
    for name, position in (
        ("socket_cpu", (-0.030, 0.050, 0.009)),
        ("slot_m2", (-0.030, -0.030, 0.009)),
        ("slot_pcie_x16", (-0.020, -0.075, 0.010)),
        ("connector_atx_24pin", (0.102, 0.035, 0.010)),
        ("connector_eps_8pin", (-0.065, 0.112, 0.010)),
    ):
        root.add(K.Node(name, t=position))
    for index, x_position in enumerate((0.050, 0.065, 0.080, 0.095), start=1):
        root.add(K.Node(f"slot_dimm_{index}", t=(x_position, -0.005, 0.010)))

    # PCB traces are shallow raised copper/graphite paths, all merged by material at export.
    traces = [
        ((-0.090, 0.095, 0.009), (0.070, 0.095, 0.009), (0.0010, 0.0010, 0.0007)),
        ((-0.090, 0.085, 0.009), (-0.048, 0.085, 0.009), (0.0010, 0.0010, 0.0007)),
        ((0.006, 0.080, 0.009), (0.045, 0.080, 0.009), (0.0010, 0.0010, 0.0007)),
        ((-0.088, 0.018, 0.009), (-0.060, 0.018, 0.009), (0.0010, 0.0010, 0.0007)),
        ((-0.085, -0.005, 0.009), (-0.045, -0.005, 0.009), (0.0010, 0.0010, 0.0007)),
        ((-0.010, -0.010, 0.009), (0.030, -0.010, 0.009), (0.0010, 0.0010, 0.0007)),
        ((-0.090, -0.050, 0.009), (-0.050, -0.050, 0.009), (0.0010, 0.0010, 0.0007)),
    ]
    for start, end, size in traces:
        add_box(root, TRACK, (abs(end[0] - start[0]), size[1], size[2]),
                ((start[0] + end[0]) * 0.5, start[1], start[2]))
    for x_position, y_position in ((-0.094, 0.020), (-0.094, -0.035), (0.075, 0.108),
                                   (0.025, -0.105), (-0.078, -0.092), (0.102, -0.058)):
        add_box(root, TRACK, (0.014, 0.006, 0.001), (x_position, y_position, 0.009))

    # IO shroud and machined VRM heat spreaders.
    add_box(root, BLACK, (0.022, 0.070, 0.018), (-0.096, 0.082, 0.016))
    add_box(root, ALUMINUM, (0.018, 0.060, 0.013), (-0.071, 0.082, 0.015))
    for index in range(8):
        y_position = 0.053 + index * 0.007
        add_box(root, FIN, (0.0012, 0.0045, 0.006), (-0.071, y_position, 0.021))
    led = K.Node("vrm_led")
    led.part(K.box(0.016, 0.002, 0.0012), CYAN, t=(-0.071, 0.050, 0.023))
    root.add(led)

    # Eight power phases surrounding the CPU socket.
    for index in range(8):
        if index < 4:
            x_position = -0.065
            y_position = 0.030 + index * 0.013
        else:
            x_position = -0.038 + (index - 4) * 0.013
            y_position = 0.080
        add_box(root, BLACK, (0.010, 0.010, 0.005), (x_position, y_position, 0.012))
        add_box(root, ALUMINUM, (0.007, 0.007, 0.004), (x_position, y_position, 0.016))
        add_cylinder(root, STEEL, 0.0021, 0.006,
                     (x_position + 0.006, y_position, 0.013), axis="z", segments=12)

    # CPU socket with a visible retention frame.
    add_box(root, BLACK, (0.044, 0.044, 0.004), (-0.030, 0.050, 0.011))
    add_box(root, STEEL, (0.040, 0.040, 0.0012), (-0.030, 0.050, 0.013))
    add_box(root, ALUMINUM, (0.043, 0.003, 0.003), (-0.030, 0.072, 0.014))
    add_box(root, ALUMINUM, (0.043, 0.003, 0.003), (-0.030, 0.028, 0.014))
    for index in range(12):
        contact_x = -0.046 + index * 0.0029
        add_box(root, GOLD, (0.0008, 0.0012, 0.0004), (contact_x, 0.050, 0.014))

    # DIMM sockets and retention clips at the four exact reference X centers.
    for x_position in (0.050, 0.065, 0.080, 0.095):
        add_box(root, BLACK, (0.0048, 0.101, 0.005), (x_position, -0.007, 0.011))
        add_box(root, ALUMINUM, (0.0011, 0.090, 0.0015), (x_position, -0.007, 0.014))
        for y_position in (-0.057, 0.043):
            add_box(root, STEEL, (0.006, 0.004, 0.003), (x_position, y_position, 0.012))

    # M.2 drive socket and a finned heatsink centered on its specified Y coordinate.
    add_box(root, BLACK, (0.083, 0.012, 0.004), (-0.030, -0.030, 0.011))
    add_box(root, FIN, (0.071, 0.024, 0.005), (-0.030, -0.030, 0.014))
    for index in range(9):
        x_position = -0.061 + index * 0.0078
        add_box(root, STEEL, (0.0012, 0.018, 0.001), (x_position, -0.030, 0.017))

    # Reinforced PCIe x16 slot and steel edge rails.
    add_box(root, BLACK, (0.132, 0.012, 0.006), (-0.020, -0.075, 0.012))
    add_box(root, STEEL, (0.122, 0.0018, 0.002), (-0.020, -0.068, 0.015))
    add_box(root, STEEL, (0.122, 0.0018, 0.002), (-0.020, -0.082, 0.015))
    for index in range(24):
        x_position = -0.078 + index * 0.005
        add_box(root, GOLD, (0.0012, 0.004, 0.0007), (x_position, -0.075, 0.016))

    # ATX 24-pin and EPS 8-pin housings with separate contact accents.
    add_box(root, BLACK, (0.012, 0.044, 0.014), (0.101, 0.035, 0.017))
    add_box(root, ALUMINUM, (0.013, 0.017, 0.014), (-0.065, 0.111, 0.017))
    for index in range(6):
        y_position = 0.018 + index * 0.006
        add_box(root, GOLD, (0.002, 0.002, 0.001), (0.094, y_position, 0.025))
    for x_position in (-0.069, -0.065, -0.061, -0.057):
        add_box(root, GOLD, (0.0016, 0.0016, 0.001), (x_position, 0.111, 0.025))

    # Screw heads at the board perimeter.
    for x_position in (-0.101, 0.101):
        for y_position in (-0.108, 0.108):
            add_cylinder(root, STEEL, 0.0022, 0.001, (x_position, y_position, 0.009), "z", 10)
    return root


def build_ram(rgb=False):
    root = K.Node("ram_rgb" if rgb else "ram")
    pcb = K.Node("ram_pcb")
    pcb.part(K.box(0.007, 0.107, 0.023), BLACK, t=(0.0, 0.0575, 0.0145))
    root.add(pcb)

    spreader = K.Node("heat_spreader")
    spreader.part(K.box(0.008, 0.101, 0.006), ALUMINUM, t=(0.0, 0.058, 0.027))
    spreader.part(K.box(0.0085, 0.096, 0.002), MATTE, t=(0.0, 0.058, 0.031))
    root.add(spreader)

    contacts = K.Node("gold_contacts")
    for index in range(18):
        x_position = -0.003 + index * 0.00035
        contacts.part(K.box(0.00025, 0.008, 0.0008), GOLD, t=(x_position, 0.004, 0.012))
    root.add(contacts)
    if rgb:
        bar = K.Node("rgb_bar")
        bar.part(K.box(0.0055, 0.0045, 0.0018), CYAN, t=(0.0, 0.112, 0.0295))
        root.add(bar)
    return root


def build_tower_cooler():
    root = K.Node("cooler_torre")
    # The cooler root stays at the socket center; its fin stack remains within the case profile.
    add_box(root, COPPER, (0.050, 0.050, 0.004), (0.0, 0.0, 0.003))
    add_box(root, STEEL, (0.054, 0.054, 0.002), (0.0, 0.0, 0.006))
    for index in range(32):
        y_position = -0.053 + index * 0.00342
        add_box(root, FIN, (0.073, 0.0018, 0.050), (0.0, y_position, 0.034))
    for index, x_position in enumerate((-0.022, -0.0075, 0.0075, 0.022), start=1):
        points = [
            (x_position, -0.058, 0.009),
            (x_position, -0.052, 0.014),
            (x_position, 0.050, 0.014),
            (x_position, 0.058, 0.025),
        ]
        add_tube(root, COPPER, points, 0.0021, 8)
        add_cylinder(root, BLACK, 0.003, 0.004, (x_position, 0.060, 0.025), "y", 12)

    for index in range(5):
        add_box(root, ALUMINUM, (0.077, 0.003, 0.003), (0.0, -0.050 + index * 0.025, 0.061))
    add_fan(root, (0.0, 0.0, 0.063), 0.038, axis="z", index=1)
    return root


def build_stock_cooler():
    root = K.Node("cooler_stock")
    add_box(root, COPPER, (0.050, 0.050, 0.006), (0.0, 0.0, -0.016))
    add_box(root, STEEL, (0.062, 0.062, 0.005), (0.0, 0.0, -0.0105))
    for index in range(9):
        y_position = -0.030 + index * 0.0075
        add_box(root, FIN, (0.077, 0.0022, 0.014), (0.0, y_position, -0.001))
    add_fan(root, (0.0, 0.0, 0.008), 0.038, axis="z", index=1)
    return root


def build_aio(fan_count):
    is_triple = fan_count == 3
    root = K.Node("cooler_liquida_360" if is_triple else "cooler_liquida")
    width = 0.268 if is_triple else 0.230
    radiator_y = 0.092
    radiator_z = -0.012

    radiator = K.Node("radiator")
    radiator.part(K.box(width, 0.027, 0.082), BLACK, t=(0.0, radiator_y, radiator_z))
    radiator.part(K.box(width - 0.008, 0.003, 0.078), ALUMINUM,
                  t=(0.0, radiator_y - 0.015, radiator_z))
    for index in range(23 if is_triple else 19):
        x_position = -width * 0.47 + index * (width * 0.94 / ((23 if is_triple else 19) - 1))
        radiator.part(K.box(0.001, 0.020, 0.072), FIN,
                      t=(x_position, radiator_y, radiator_z))
    root.add(radiator)

    pump = K.Node("pump", t=(-0.025, 0.010, 0.047))
    pump.part(K.cyl(0.025, 0.025, 0.012, seg=32), BLACK, R=RX90, t=(0.0, 0.0, 0.0))
    pump.part(K.cyl(0.021, 0.021, 0.003, seg=32), ALUMINUM, R=RX90, t=(0.0, 0.0, 0.007))
    root.add(pump)

    ring = K.Node("rgb_ring")
    ring.part(K.torus(0.018, 0.0022, M=32, m=8).xf(RX90), CYAN, t=(-0.025, 0.010, 0.054))
    root.add(ring)

    hose = K.Node("hoses")
    for index, side in enumerate((-1.0, 1.0), start=1):
        start = np.array((-0.025 + side * 0.019, 0.010, 0.051))
        end = np.array((side * (width * 0.47), radiator_y - 0.012, radiator_z + 0.025))
        control_a = start + np.array((side * 0.030, 0.018, 0.004))
        control_b = end + np.array((-side * 0.018, -0.020, 0.006))
        path = S.bezier(start, control_a, control_b, end, n=20)
        hose.part(S.tube(path, 0.0032, m=10), RUBBER)
        hose.part(S.tube(path, 0.0012, m=8), STEEL) if index == 1 else None
    root.add(hose)

    fan_x = [((index - (fan_count - 1) / 2) * (width * 0.31)) for index in range(fan_count)]
    for index, x_position in enumerate(fan_x, start=1):
        add_fan(root, (x_position, radiator_y - 0.016, radiator_z), 0.031, axis="y", index=index)
    return root


def build_monitor():
    root = K.Node("monitor")
    add_box(root, BLACK, (0.520, 0.292, 0.030), (0.0, 0.275, -0.010))
    add_box(root, ALUMINUM, (0.508, 0.280, 0.003), (0.0, 0.275, 0.007))
    add_box(root, SCREEN, (0.492, 0.264, 0.0015), (0.0, 0.277, 0.0095))
    add_box(root, CYAN, (0.110, 0.002, 0.001), (0.0, 0.126, 0.010))
    for index, width in enumerate((0.180, 0.128, 0.156, 0.094), start=1):
        add_box(root, ICE if index == 3 else CYAN, (width, 0.003, 0.0007),
                (-0.105 + width * 0.5, 0.344 - index * 0.014, 0.0108))
    for index, height in enumerate((0.040, 0.072, 0.052, 0.092, 0.064, 0.110)):
        x_position = -0.150 + index * 0.060
        add_box(root, ICE if index % 2 else CYAN, (0.022, height, 0.0007),
                (x_position, 0.188 + height * 0.5, 0.0108))
    add_box(root, ALUMINUM, (0.304, 0.0015, 0.0007), (0.0, 0.184, 0.0108))
    add_box(root, ALUMINUM, (0.018, 0.090, 0.020), (0.0, 0.073, -0.008))
    add_box(root, BLACK, (0.155, 0.012, 0.150), (0.0, 0.012, -0.010))
    add_box(root, CYAN, (0.055, 0.001, 0.001), (0.0, 0.281, 0.011))
    return root


def build_keyboard():
    root = K.Node("teclado")
    add_box(root, BLACK, (0.370, 0.014, 0.130), (0.0, 0.007, 0.0))
    add_box(root, ALUMINUM, (0.364, 0.002, 0.124), (0.0, 0.014, 0.0))
    add_box(root, CYAN, (0.330, 0.001, 0.002), (0.0, 0.0155, -0.056))

    row_lengths = (15, 15, 14, 13, 10)
    for row, key_count in enumerate(row_lengths):
        z_position = 0.045 - row * 0.022
        spacing = 0.022
        start_x = -((key_count - 1) * spacing) * 0.5
        for column in range(key_count):
            x_position = start_x + column * spacing
            width = 0.018 if not (row == 4 and column in (3, 4, 5, 6)) else 0.039
            if row == 4 and column in (4, 5, 6):
                continue
            add_box(root, KEYCAP, (width, 0.004, 0.016),
                    (x_position, 0.018, z_position))
            if column % 2 == 0:
                add_box(root, WHITE, (0.003, 0.0007, 0.001),
                        (x_position, 0.0202, z_position + 0.001))
    return root


def build_mouse():
    root = K.Node("mouse")
    add_sphere(root, BLACK, 1.0, (0.0, 0.0175, -0.002),
               scale=(0.030, 0.0175, 0.050), segments=24, rings=14)
    add_box(root, PLASTIC, (0.026, 0.007, 0.045), (0.0, 0.025, -0.002))
    add_box(root, BLACK, (0.0015, 0.009, 0.034), (0.0, 0.025, 0.002))
    add_cylinder(root, ALUMINUM, 0.0035, 0.010, (0.0, 0.026, 0.012), "z", 16)
    add_box(root, CYAN, (0.002, 0.0015, 0.040), (-0.026, 0.018, -0.003))
    add_box(root, CYAN, (0.002, 0.0015, 0.040), (0.026, 0.018, -0.003))
    return root


BUILDERS = {
    "placa": build_motherboard,
    "ram": lambda: build_ram(False),
    "ram_rgb": lambda: build_ram(True),
    "cooler_torre": build_tower_cooler,
    "cooler_stock": build_stock_cooler,
    "cooler_liquida": lambda: build_aio(2),
    "cooler_liquida_360": lambda: build_aio(3),
    "monitor": build_monitor,
    "teclado": build_keyboard,
    "mouse": build_mouse,
}


def render_preview(name, model):
    minimum, maximum = K.world_bounds(model)
    bounds = maximum - minimum
    target = (minimum + maximum) * 0.5
    span = float(max(bounds[0], bounds[1], bounds[2])) * 1.25
    image = S.render_view(
        model, size=384, ss=1, az=38, el=24, style="studio",
        target=target, span=span, fit=0.84,
    )
    image.save(PREVIEWS / f"{name}.png")


def main():
    PARTS.mkdir(parents=True, exist_ok=True)
    PREVIEWS.mkdir(parents=True, exist_ok=True)
    for name, builder in BUILDERS.items():
        model = builder()
        output = PARTS / f"{name}.glb"
        K.write_glb(str(output), model, generator="TACNALAPTOP-Proforma-PC-AssetPack")
        render_preview(name, model)
        minimum, maximum = K.world_bounds(model)
        dimensions = maximum - minimum
        print(
            f"{name}.glb | {output.stat().st_size} bytes | "
            f"bbox={dimensions[0]:.4f} x {dimensions[1]:.4f} x {dimensions[2]:.4f} m"
        )


if __name__ == "__main__":
    main()
