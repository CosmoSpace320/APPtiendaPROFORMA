"""Regenerate Armador PC assets using the shared procedural GLB kit."""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from tacna_glbkit import Geom, Node, box, cyl, extrude, mat, rbox, torus, world_bounds, write_glb


ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..', '..'))
OUT = os.path.join(ROOT, 'app', 'src', 'main', 'assets', '3d', 'parts')
PI = math.pi

CPU_PCB = mat('armador_cpu_pcb', '#126347', 0.18, 0.42)
CPU_EDGE = mat('armador_cpu_edge', '#0B362A', 0.42, 0.36)
CPU_GOLD = mat('armador_cpu_contacts', '#D6A94A', 0.82, 0.24)
CPU_IHS = mat('armador_cpu_ihs', '#AEB8BD', 0.86, 0.24)
CPU_TEXT = mat('armador_cpu_ihs_print', '#26343A', 0.3, 0.4)
CPU_MARK = mat('armador_cpu_trace', '#3B9670', 0.48, 0.36)

GPU_FRAME = mat('armador_gpu_shroud', '#171B22', 0.54, 0.32)
GPU_SHROUD_EDGE = mat('armador_gpu_edge', '#303944', 0.72, 0.29)
GPU_METAL = mat('armador_gpu_backplate', '#5C6670', 0.82, 0.25)
GPU_DARK = mat('armador_gpu_groove', '#202832', 0.62, 0.32)
GPU_BLADE = mat('armador_gpu_fan_blade', '#87929A', 0.56, 0.34)
GPU_HUB = mat('armador_gpu_fan_hub', '#323C45', 0.75, 0.26)
GPU_GOLD = mat('armador_gpu_pcie_gold', '#D6A94A', 0.84, 0.22)
GPU_PORT = mat('armador_gpu_port', '#101318', 0.28, 0.48)

SATA_TRAY = mat('armador_sata_tray', '#26313A', 0.62, 0.34)
SATA_BODY = mat('armador_sata_body', '#343B42', 0.42, 0.4)
SATA_LABEL = mat('armador_sata_label', '#A7B3B7', 0.12, 0.48)
SATA_DARK = mat('armador_sata_recess', '#10171C', 0.26, 0.48)
SATA_GOLD = mat('armador_sata_contact', '#C9A34E', 0.8, 0.24)

CABLE = mat('armador_cable_sleeve', '#171C22', 0.2, 0.56)
CABLE_ACCENT = mat('armador_cable_accent', '#72808A', 0.5, 0.38)
CABLE_CONNECTOR = mat('armador_cable_connector', '#252B31', 0.38, 0.42)
CABLE_DATA = mat('armador_sata_data', '#245E72', 0.18, 0.52)


def add_box(node, material, size, position, radius=0.0, k=2):
    geom = rbox(*size, radius, k) if radius else box(*size)
    node.part(geom, material, t=position)


def add_pixel_text(node, text, center_x, center_y, top_z, pixel=0.00039):
    font = {
        'A': ('01110', '10001', '10001', '11111', '10001', '10001', '10001'),
        'D': ('11110', '10001', '10001', '10001', '10001', '10001', '11110'),
        'M': ('10001', '11011', '10101', '10101', '10001', '10001', '10001'),
        'R': ('11110', '10001', '10001', '11110', '10100', '10010', '10001'),
        'Y': ('10001', '10001', '01010', '00100', '00100', '00100', '00100'),
        'Z': ('11111', '00001', '00010', '00100', '01000', '10000', '11111'),
        'E': ('11111', '10000', '10000', '11110', '10000', '10000', '11111'),
        'N': ('10001', '11001', '10101', '10011', '10001', '10001', '10001'),
        ' ': ('00000',) * 7,
    }
    pitch = pixel * 1.18
    width = len(text) * 6 * pitch - pitch
    height = 7 * pitch - (pitch - pixel)
    left = center_x - width / 2
    top = center_y + height / 2
    for ci, char in enumerate(text):
        for row, bits in enumerate(font[char]):
            for col, bit in enumerate(bits):
                if bit == '1':
                    x = left + ci * 6 * pitch + col * pitch
                    y = top - row * pitch
                    add_box(node, CPU_TEXT, (pixel, pixel, 0.00012),
                            (x + pixel / 2, y - pixel / 2, top_z))


def build_cpu():
    root = Node('cpu')
    root.part(rbox(0.038, 0.038, 0.0042, 0.0014, 3), CPU_PCB)
    root.part(rbox(0.0384, 0.0384, 0.0007, 0.0012, 2), CPU_EDGE,
              t=(0, 0, -0.00165))

    ihs_points = [
        (-0.0145, -0.016), (0.0145, -0.016), (0.016, -0.0145),
        (0.016, 0.0145), (0.0145, 0.016), (-0.0145, 0.016),
        (-0.016, 0.0145), (-0.016, -0.0145),
    ]
    root.part(extrude(ihs_points, 0.0011), CPU_IHS, t=(0, 0, 0.00255))
    for x in (-0.0172, 0.0172):
        add_box(root, CPU_MARK, (0.00055, 0.026, 0.00012), (x, 0, 0.00115))
    for y in (-0.0172, 0.0172):
        add_box(root, CPU_MARK, (0.026, 0.00055, 0.00012), (0, y, 0.00115))

    # A dense underside pad array reads as gold CPU contacts at normal viewing scale.
    for row in range(8):
        for col in range(8):
            x = (col - 3.5) * 0.00425
            y = (row - 3.5) * 0.00425
            root.part(rbox(0.00155, 0.00155, 0.00016, 0.00012, 1),
                      CPU_GOLD, t=(x, y, -0.00218))

    add_pixel_text(root, 'AMD RYZEN', 0, 0, 0.00318)
    return root


def add_rotor(node, center_y):
    rotor = Node('fan_rotor', t=(0, center_y, 0))
    rotor.part(torus(0.0252, 0.0014, 28, 6), GPU_SHROUD_EDGE,
               R=rx(PI / 2), t=(0, 0, 0.025))
    rotor.part(cyl(0.0085, 0.0085, 0.004, 20, smooth=True),
               GPU_HUB, R=rx(PI / 2), t=(0, 0, 0.026))

    for blade_index in range(7):
        angle = blade_index * (2 * PI / 7)
        def point(radius, degrees):
            theta = angle + math.radians(degrees)
            return (radius * math.cos(theta), radius * math.sin(theta))
        blade = [
            point(0.008, -16), point(0.015, -30), point(0.024, -24),
            point(0.026, -12), point(0.020, -4), point(0.011, 2),
        ]
        rotor.part(extrude(blade, 0.0011), GPU_BLADE, t=(0, 0, 0.025))
    node.add(rotor)


def add_heat_pipe(node, x, length):
    path = [
        [x, -length / 2, 0.022],
        [x, -length * 0.38, 0.024],
        [x, -length * 0.22, 0.024],
        [x, length * 0.22, 0.024],
        [x, length * 0.38, 0.024],
        [x, length / 2, 0.022],
    ]
    node.part(tube_mesh(path, 0.0017, 8), GPU_METAL)


def build_gpu(fan_count):
    length = 0.260 if fan_count == 3 else 0.185
    root = Node('gpu' if fan_count == 3 else 'gpu_compacta')

    root.part(rbox(0.074, length - 0.008, 0.058, 0.003, 2),
              GPU_FRAME, t=(0, 0, -0.008))
    root.part(rbox(0.072, length - 0.010, 0.0034, 0.002, 2),
              GPU_METAL, t=(0, 0, -0.0418))
    root.part(rbox(0.071, length - 0.020, 0.001, 0.0006, 1),
              GPU_DARK, t=(0, 0, -0.0396))

    # Backplate rails, etched seams, and screws.
    for x in (-0.032, 0.032):
        add_box(root, GPU_SHROUD_EDGE, (0.0011, length - 0.024, 0.0012),
                (x, 0, -0.038))
    for y in np.linspace(-length * 0.42, length * 0.42, fan_count + 1):
        add_box(root, GPU_DARK, (0.058, 0.00075, 0.0013),
                (0, float(y), -0.0377))
    for y in (-length * 0.44, length * 0.44):
        for x in (-0.030, 0.030):
            root.part(cyl(0.0013, 0.0013, 0.001, 10),
                      GPU_GOLD, R=rx(PI / 2), t=(x, y, -0.037))

    for x in (-0.031, 0.031):
        add_box(root, GPU_SHROUD_EDGE, (0.003, length - 0.016, 0.048),
                (x, 0, 0.007))
    for index in range(fan_count):
        y = (index - (fan_count - 1) / 2) * (0.071 if fan_count == 3 else 0.071)
        fan = Node('fan_%d' % (index + 1), t=(0, y, 0))
        fan.part(torus(0.0274, 0.0014, 30, 6), GPU_SHROUD_EDGE,
                 R=rx(PI / 2), t=(0, 0, 0.026))
        add_rotor(fan, 0)
        root.add(fan)

    for x in (-0.026, -0.013, 0.013, 0.026):
        add_heat_pipe(root, x, length - 0.030)

    bracket_y = -length / 2 + 0.006
    root.part(rbox(0.074, 0.005, 0.082, 0.001, 1),
              GPU_METAL, t=(0, bracket_y, 0))
    for x in (-0.021, 0, 0.021):
        root.part(cyl(0.0052, 0.0052, 0.0012, 14),
                  GPU_PORT, R=rx(PI / 2), t=(x, bracket_y, 0.001))

    # Low-profile PCIe edge connector; no white protruding rear pins.
    add_box(root, GPU_DARK, (0.004, length * 0.43, 0.004),
            (0.036, length * 0.20, -0.020))
    finger_count = max(8, int(length * 0.43 / 0.004))
    for index in range(finger_count):
        y = -length * 0.015 + index * 0.004
        add_box(root, GPU_GOLD, (0.00055, 0.002, 0.001),
                (0.038, y, -0.020))
    return root


def build_sata():
    root = Node('ssd_sata')
    root.part(rbox(0.107, 0.003, 0.075, 0.003, 2),
              SATA_TRAY, t=(0, -0.0023, 0))
    root.part(rbox(0.100, 0.006, 0.0698, 0.003, 2),
              SATA_BODY, t=(0, 0.0014, 0))
    root.part(rbox(0.091, 0.0008, 0.057, 0.002, 2),
              SATA_LABEL, t=(0, 0.00485, 0))

    # Tray rails and mounting ears make the drive read as a mounted 2.5-inch unit.
    for x in (-0.0515, 0.0515):
        add_box(root, SATA_TRAY, (0.002, 0.007, 0.071),
                (x, 0.0008, 0))
    for z in (-0.0345, 0.0345):
        add_box(root, SATA_TRAY, (0.106, 0.004, 0.002),
                (0, -0.0001, z))
    for x in (-0.048, 0.048):
        for z in (-0.031, 0.031):
            root.part(cyl(0.0018, 0.0018, 0.0009, 10),
                      SATA_DARK, R=rx(PI / 2), t=(x, 0.0039, z))

    # SATA data and power sockets with visible contacts on the drive edge.
    add_box(root, SATA_DARK, (0.004, 0.0045, 0.018),
            (0.0538, 0.0013, -0.016))
    add_box(root, SATA_DARK, (0.004, 0.0045, 0.018),
            (0.0538, 0.0013, 0.012))
    for z in np.linspace(-0.022, -0.010, 4):
        add_box(root, SATA_GOLD, (0.0006, 0.003, 0.0007),
                (0.056, 0.0013, float(z)))
    for z in np.linspace(0.006, 0.018, 4):
        add_box(root, SATA_GOLD, (0.0006, 0.003, 0.0007),
                (0.056, 0.0013, float(z)))
    return root


def rx(angle):
    c, s = math.cos(angle), math.sin(angle)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


def bezier_points(a, b, c, d, count=20):
    result = []
    for t in np.linspace(0, 1, count):
        u = 1 - t
        result.append(u ** 3 * a + 3 * u ** 2 * t * b +
                      3 * u * t ** 2 * c + t ** 3 * d)
    return np.asarray(result)


def tube_mesh(points, radius, sides=8):
    points = np.asarray(points, dtype=float)
    vertices = []
    normals = []
    faces = []
    for index, point in enumerate(points):
        tangent = points[min(index + 1, len(points) - 1)] - points[max(index - 1, 0)]
        tangent /= max(float(np.linalg.norm(tangent)), 1e-12)
        reference = np.array([0.0, 0.0, 1.0])
        if abs(float(np.dot(tangent, reference))) > 0.9:
            reference = np.array([0.0, 1.0, 0.0])
        normal = np.cross(tangent, reference)
        normal /= max(float(np.linalg.norm(normal)), 1e-12)
        binormal = np.cross(tangent, normal)
        for side in range(sides):
            angle = 2 * PI * side / sides
            radial = math.cos(angle) * normal + math.sin(angle) * binormal
            vertices.append(point + radius * radial)
            normals.append(radial)
    for index in range(len(points) - 1):
        for side in range(sides):
            a = index * sides + side
            b = index * sides + (side + 1) % sides
            c = (index + 1) * sides + (side + 1) % sides
            d = (index + 1) * sides + side
            faces.extend(((a, b, c), (a, c, d)))
    return Geom(vertices, normals, faces)


def add_bundle(node, name, start, controls, end, material, accent=False):
    bundle = Node(name)
    points = bezier_points(np.asarray(start), np.asarray(controls[0]),
                           np.asarray(controls[1]), np.asarray(end))
    bundle.part(tube_mesh(points, 0.0032, 8), material)
    if accent:
        stripe = points + np.array([0.0, 0.0, 0.0024])
        bundle.part(tube_mesh(stripe, 0.00075, 6), CABLE_ACCENT)
    for point in (points[0], points[-1]):
        bundle.part(rbox(0.006, 0.005, 0.006, 0.001, 1),
                    CABLE_CONNECTOR, t=point)
    node.add(bundle)


def build_cables():
    root = Node('cables_pc')
    standard = Node('layout_default')
    gamer = Node('layout_gamer_vidrio')

    # Standard shell routing (negro and gamer_vidrio_v2).
    add_bundle(standard, 'cable_atx24', (0.018, 0.090, 0.004),
               ((0.060, 0.110, 0.010), (0.105, 0.175, -0.020)),
               (0.075, 0.232, -0.074), CABLE, True)
    add_bundle(standard, 'cable_eps8', (-0.020, 0.090, 0.004),
               ((-0.090, 0.130, -0.010), (-0.125, 0.225, -0.050)),
               (-0.105, 0.328, -0.080), CABLE, True)
    add_bundle(standard, 'cable_sata_data', (0.138, 0.255, -0.108),
               ((0.125, 0.265, -0.095), (0.095, 0.225, -0.080)),
               (0.055, 0.222, -0.078), CABLE_DATA)
    add_bundle(standard, 'cable_sata_power', (0.018, 0.090, 0.004),
               ((0.090, 0.135, -0.020), (0.130, 0.225, -0.070)),
               (0.138, 0.255, -0.108), CABLE, True)
    add_bundle(standard, 'cable_pcie_power', (0.020, 0.092, 0.004),
               ((0.100, 0.120, -0.015), (0.135, 0.175, -0.040)),
               (0.100, 0.214, -0.018), CABLE, True)

    # Compact glass case routing; each route ends at the actual case-profile part locations.
    add_bundle(gamer, 'cable_atx24', (0.052, 0.080, 0.006),
               ((0.085, 0.105, 0.012), (0.120, 0.155, -0.030)),
               (0.095, 0.212, -0.071), CABLE, True)
    add_bundle(gamer, 'cable_eps8', (0.025, 0.080, 0.006),
               ((-0.040, 0.130, -0.015), (-0.075, 0.215, -0.050)),
               (-0.075, 0.307, -0.076), CABLE, True)
    add_bundle(gamer, 'cable_sata_data', (0.138, 0.255, -0.108),
               ((0.105, 0.255, -0.090), (0.090, 0.215, -0.074)),
               (0.052, 0.210, -0.074), CABLE_DATA)
    add_bundle(gamer, 'cable_sata_power', (0.052, 0.080, 0.006),
               ((0.090, 0.125, -0.020), (0.135, 0.210, -0.065)),
               (0.138, 0.255, -0.108), CABLE, True)
    add_bundle(gamer, 'cable_pcie_power', (0.052, 0.080, 0.006),
               ((0.110, 0.110, -0.015), (0.140, 0.160, -0.035)),
               (0.040, 0.198, -0.018), CABLE, True)

    root.add(standard, gamer)
    return root


def save(name, root):
    path = os.path.join(OUT, name)
    write_glb(path, root, generator='tacna_glbkit-armador')
    minimum, maximum = world_bounds(root)
    print('%s: min=%s max=%s size=%s' % (
        name,
        np.round(minimum, 5).tolist(),
        np.round(maximum, 5).tolist(),
        np.round(maximum - minimum, 5).tolist(),
    ))


def main():
    os.makedirs(OUT, exist_ok=True)
    save('cpu.glb', build_cpu())
    save('gpu.glb', build_gpu(3))
    save('gpu_compacta.glb', build_gpu(2))
    save('ssd_sata.glb', build_sata())
    save('cables_pc.glb', build_cables())


if __name__ == '__main__':
    main()
