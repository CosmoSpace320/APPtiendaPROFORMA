#!/usr/bin/env python3
"""Pruebas del cerebro de compatibilidad. Uso: python test_rules.py <pc_compatibility_rules.json>
Compila TODAS las regex y valida ~230 comprobaciones sobre productos de ejemplo (estilo tienda peru)."""
import sys, re, json
from pc_rules_engine import Engine, normalizar

E = Engine(sys.argv[1] if len(sys.argv) > 1 else "../out/pc_compatibility_rules.json")
fails, total = [], 0
def ck(name, got, exp):
    global total; total += 1
    if got != exp: fails.append(f"{name}: obtenido {got!r} != esperado {exp!r}")

def P(nombre, categoria="", marca="", modelo="", descripcion=""):
    return dict(nombre=nombre, categoria=categoria, marca=marca, modelo=modelo, descripcion=descripcion)

# ------------------------------------------------------------ 0. todas las regex compilan
def walk(o, path=""):
    if isinstance(o, dict):
        for k, v in o.items():
            if k in ("patron", "cpu_patron", "placa_patron", "prefijo_nombre") and isinstance(v, str): yield path + "." + k, v
            elif k == "palabras_clave": 
                for x in v: yield path + ".palabras_clave", x
            else: yield from walk(v, path + "." + k)
    elif isinstance(o, list):
        for i, v in enumerate(o): yield from walk(v, f"{path}[{i}]")
n_re = 0
for path, pat in walk(E.R):
    n_re += 1
    try: re.compile(pat)
    except re.error as ex: fails.append(f"REGEX INVALIDA {path}: {pat} -> {ex}")
ck("regex_compiladas>0", n_re > 100, True)

# ------------------------------------------------------------ 1. normalizacion
ck("norm1", normalizar("Procesador AMD Ryzen™ 5 5600X – 3.7GHz"), "procesador amd ryzen 5 5600x – 3.7ghz".replace("–", "–"))
ck("norm2", normalizar("Intel Core i5-12400F"), "intel core i5 12400f")
ck("norm3", normalizar("B450M-A PRO (MAX)"), "b450m a pro max")
ck("norm4", normalizar("Memoria DDR4/DDR5 Ñandú"), "memoria ddr4 ddr5 nandu")

# ------------------------------------------------------------ 2. sockets de procesadores
CPU = [
 ("Procesador AMD Ryzen 3 1200 3.1GHz", "AM4"), ("Procesador AMD Ryzen 5 2600", "AM4"), ("AMD Ryzen 7 3700X", "AM4"),
 ("Procesador AMD Ryzen 5 4500 Tray", "AM4"), ("Procesador AMD Ryzen 5 5500", "AM4"), ("Procesador AMD Ryzen 5 5600G 4.4GHz", "AM4"),
 ("Procesador AMD Ryzen™ 5 5600X", "AM4"), ("Procesador AMD Ryzen 7 5700X3D", "AM4"), ("AMD Ryzen 7 5800XT", "AM4"),
 ("AMD Ryzen 9 5950X 16 nucleos", "AM4"), ("AMD Ryzen 5 PRO 4650G", "AM4"), ("AMD Athlon 3000G", "AM4"), ("AMD Athlon 200GE", "AM4"),
 ("Procesador AMD Ryzen 5 7600", "AM5"), ("Procesador AMD Ryzen 5 7500F", "AM5"), ("AMD Ryzen 7 7800X3D", "AM5"), ("AMD Ryzen 5 8600G", "AM5"),
 ("AMD Ryzen 7 8700F", "AM5"), ("AMD Ryzen 5 9600X", "AM5"), ("AMD Ryzen 7 9800X3D", "AM5"), ("AMD Ryzen 9 9950X3D", "AM5"), ("AMD Ryzen 9 9950X3D2", "AM5"),
 ("AMD Ryzen 7 9850X3D", "AM5"),
 ("Intel Core i3-10100F 3.6GHz", "LGA1200"), ("Intel Core i5-10400F", "LGA1200"), ("Intel Core i5-11400F", "LGA1200"), ("Intel Core i9-11900K", "LGA1200"),
 ("Intel Core i3-12100F", "LGA1700"), ("Intel Core i5-12400", "LGA1700"), ("Intel Core i5-13400F", "LGA1700"), ("Intel Core i7-13700KF", "LGA1700"),
 ("Intel Core i5 14600K", "LGA1700"), ("Intel Core i9-14900KS", "LGA1700"), ("Intel Core i3 14100F", "LGA1700"), ("Intel Core i5-13500T", "LGA1700"),
 ("Intel Pentium Gold G7400", "LGA1700"), ("Intel Celeron G6900", "LGA1700"), ("Intel Pentium Gold G6400", "LGA1200"), ("Intel Celeron G5905", "LGA1200"),
 ("Intel Core Ultra 5 245K", "LGA1851"), ("Intel Core Ultra 5 245KF", "LGA1851"), ("Intel Core Ultra 7 265K", "LGA1851"), ("Intel Core Ultra 9 285K", "LGA1851"),
 ("Intel Core Ultra 5 225F", "LGA1851"), ("Intel Core Ultra 5 250KF Plus", "LGA1851"), ("Intel Core Ultra 7 270K Plus", "LGA1851"),
 ("Core Ultra 7 265", "LGA1851"),
 # trampas: laptops / movil -> sin socket
 ("Intel Core i7-12700H", None), ("Intel Core i9-13900HX", None), ("Intel Core Ultra 7 155H", None), ("Intel Core Ultra 9 285H", None),
 ("Intel Core Ultra 7 258V", None), ("AMD Ryzen 7 5800U", None), ("AMD Ryzen 5 7640HS", None), ("AMD Ryzen 7 6800H", None), ("AMD Ryzen 9 8945HS", None),
 ("Intel Core i5-1235U", None), ("Intel Core i7-1165G7", None),
]
for nombre, exp in CPU:
    r = E.cpu_socket(P(nombre, "Procesadores"))
    ck(f"cpu_socket[{nombre}]", r["socket"] if r else None, exp)
# fallback por generacion y mencion explicita
ck("cpu_gen_12", E.cpu_socket(P("Procesador Intel Core i5 de 12va Generacion"))["socket"], "LGA1700")
ck("cpu_mencion", E.cpu_socket(P("Procesador generico socket AM4"))["socket"], "AM4")
ck("cpu_legacy_8", E.cpu_socket(P("Intel Core i5-8400"))["socket"], "LGA1151")
ck("cpu_legacy_9", E.cpu_socket(P("Intel Core i3-9100F"))["socket"], "LGA1151")
ck("cpu_threadripper", E.cpu_socket(P("AMD Ryzen Threadripper 3960X"))["socket"], "WORKSTATION")

# ------------------------------------------------------------ 3. sockets / chipsets de placas
BOARD = [
 ("Placa Madre ASUS PRIME A320M-K", "A320", "AM4", ["DDR4"]), ("Placa Madre MSI B350 TOMAHAWK", "B350", "AM4", ["DDR4"]),
 ("Placa Madre Gigabyte B450M DS3H V2", "B450", "AM4", ["DDR4"]), ("Placa Madre ASUS TUF GAMING B450-PLUS II", "B450", "AM4", ["DDR4"]),
 ("Placa Madre ASRock A520M-HVS", "A520", "AM4", ["DDR4"]), ("Placa Madre MSI MAG B550 TOMAHAWK", "B550", "AM4", ["DDR4"]),
 ("Placa Madre Gigabyte B550I AORUS PRO AX", "B550", "AM4", ["DDR4"]), ("Placa Madre ASUS ROG STRIX X570-E GAMING", "X570", "AM4", ["DDR4"]),
 ("Placa Madre ASUS PRIME X570S", "X570", "AM4", ["DDR4"]),
 ("Placa Madre ASUS PRIME A620M-E", "A620", "AM5", ["DDR5"]), ("Placa Madre Gigabyte A620M GAMING X", "A620", "AM5", ["DDR5"]),
 ("Placa Madre MSI PRO B650M-P", "B650", "AM5", ["DDR5"]), ("Placa Madre ASUS TUF GAMING B650E-PLUS WIFI", "B650E", "AM5", ["DDR5"]),
 ("Placa Madre Gigabyte X670E AORUS MASTER", "X670E", "AM5", ["DDR5"]), ("Placa Madre ASRock X670E Steel Legend", "X670E", "AM5", ["DDR5"]),
 ("Placa Madre MSI MAG B840 GAMING PLUS WIFI", "B840", "AM5", ["DDR5"]), ("Placa Madre MSI MAG B850 TOMAHAWK MAX WIFI", "B850", "AM5", ["DDR5"]),
 ("Placa Madre Gigabyte X870E AORUS ELITE WIFI7", "X870E", "AM5", ["DDR5"]), ("Placa Madre ASUS ROG STRIX X870-A GAMING", "X870", "AM5", ["DDR5"]),
 ("Placa Madre ASUS PRIME H410M-E", "H410", "LGA1200", ["DDR4"]), ("Placa Madre Gigabyte B460M DS3H", "B460", "LGA1200", ["DDR4"]),
 ("Placa Madre MSI H510M-A PRO", "H510", "LGA1200", ["DDR4"]), ("Placa Madre ASUS PRIME B560M-A", "B560", "LGA1200", ["DDR4"]),
 ("Placa Madre ASUS ROG STRIX Z590-E", "Z590", "LGA1200", ["DDR4"]),
 ("Placa Madre ASUS PRIME H610M-K D4", "H610", "LGA1700", ["DDR4"]), ("Placa Madre ASRock H610M-HVS/M.2 R2.0", "H610", "LGA1700", ["DDR4", "DDR5"]),
 ("Placa Madre MSI PRO B660M-A DDR4", "B660", "LGA1700", ["DDR4"]), ("Placa Madre Gigabyte B760M GAMING X DDR5", "B760", "LGA1700", ["DDR5"]),
 ("Placa Madre MSI PRO B760M-P", "B760", "LGA1700", ["DDR4", "DDR5"]), ("Placa Madre ASUS TUF GAMING Z690-PLUS WIFI D4", "Z690", "LGA1700", ["DDR4"]),
 ("Placa Madre Gigabyte Z790 AORUS ELITE AX", "Z790", "LGA1700", ["DDR4", "DDR5"]), ("Placa Madre ASUS ROG STRIX Z790-E GAMING WIFI DDR5", "Z790", "LGA1700", ["DDR5"]),
 ("Placa Madre ASUS PRIME H810M-A WIFI", "H810", "LGA1851", ["DDR5"]), ("Placa Madre MSI PRO B860M-A WIFI", "B860", "LGA1851", ["DDR5"]),
 ("Placa Madre ASUS ROG STRIX Z890-E GAMING WIFI", "Z890", "LGA1851", ["DDR5"]), ("Placa Madre Gigabyte Z890 AORUS ELITE", "Z890", "LGA1851", ["DDR5"]),
]
for nombre, chip, sock, ram in BOARD:
    r = E.placa(P(nombre, "Placas Madre"))
    ck(f"placa[{nombre}].chipset", r["chipset"], chip); ck(f"placa[{nombre}].socket", r["socket"], sock); ck(f"placa[{nombre}].ram", r["ram"], ram)
ck("placa_lga1700_ambigua", E.placa(P("Placa Madre MSI PRO B760M-P"))["requiere_confirmacion_tipo_ram"], True)
ck("placa_lga1700_ddr4_no_ambigua", E.placa(P("Placa Madre MSI PRO B660M-A DDR4"))["requiere_confirmacion_tipo_ram"], False)
ck("placa_am4_no_ambigua", E.placa(P("Placa Madre Gigabyte B550M"))["requiere_confirmacion_tipo_ram"], False)
ck("placa_legacy", E.placa(P("Placa Madre ASUS PRIME H310M-E"))["socket"], "LGA1151")
ck("placa_mencion_socket", E.placa(P("Placa Madre generica socket AM5"))["socket"], "AM5")
ck("placa_desc_ddr4", E.placa(P("Placa Madre ASUS PRIME B760M-K", descripcion="Soporta memoria DDR4 hasta 3200"))["ram"], ["DDR4"])

# ------------------------------------------------------------ 4. slots DIMM
SLOTS = [
 ("Placa Madre ASRock A520M-HVS", 2), ("Placa Madre ASUS PRIME H610M-K D4", 2), ("Placa Madre MSI A320M-A PRO", 2), ("Placa Madre MSI B450M-A PRO MAX", 2),
 ("Placa Madre Gigabyte B550I AORUS PRO AX", 2), ("Placa Madre ASUS ROG STRIX B650E-I GAMING WIFI", 2), ("Placa Madre ASRock B760M-ITX/D4 Mini ITX", 2),
 ("Placa Madre Gigabyte B450M AORUS ELITE", 4), ("Placa Madre ASUS TUF GAMING B550-PLUS", 4), ("Placa Madre MSI MAG B650 TOMAHAWK", 4),
 ("Placa Madre ASUS PRIME B450M-A II", 2),   # la regla B450M-A es heuristica por pedido: si la ficha dice 4 DIMM, prevalece
]
for nombre, n in SLOTS:
    ck(f"slots[{nombre}]", E.placa(P(nombre, "Placas Madre"))["slots"], n)
ck("slots_ficha_4_prevalece", E.placa(P("Placa Madre ASUS PRIME B450M-A II", descripcion="4 x DIMM, max 128GB"))["slots"], 4)
ck("slots_ficha_2_dimm", E.placa(P("Placa Madre Gigabyte B550M DS3H", descripcion="2 x DIMM sockets DDR4"))["slots"], 2)
ck("slots_ficha_4_slots_ram", E.placa(P("Placa Madre ASRock A520M-HDV", descripcion="4 slots de memoria RAM DDR4"))["slots"], 4)
ck("slots_ficha_2xddr", E.placa(P("Placa Madre X", descripcion="2 x DDR5 DIMM"))["slots"], 2)

# ------------------------------------------------------------ 5. RAM
RAM = [
 ("Memoria RAM Kingston Fury Beast 16GB DDR4 3200MHz", "DDR4", "DIMM", 3200, 1, 16, 16),
 ("Memoria RAM Corsair Vengeance 2x8GB DDR4-3600 CL18", "DDR4", "DIMM", 3600, 2, 8, 16),
 ("Memoria RAM Kingston Fury Beast DDR5 5600MT/s 32GB (2x16GB)", "DDR5", "DIMM", 5600, 2, 16, 32),
 ("Memoria RAM G.Skill Trident Z5 RGB 32GB (2x16GB) DDR5 6000 CL30", "DDR5", "DIMM", 6000, 2, 16, 32),
 ("Memoria RAM Crucial SODIMM 8GB DDR4 3200 para laptop", "DDR4", "SODIMM", 3200, 1, 8, 8),
 ("Memoria RAM Kingston SO-DIMM 16GB DDR5 4800MHz", "DDR5", "SODIMM", 4800, 1, 16, 16),
 ("Memoria RAM Adata XPG 4x8GB DDR4 3200MHz UDIMM", "DDR4", "DIMM", 3200, 4, 8, 32),
 ("Memoria RAM Patriot DDR3 1600MHz 4GB", "DDR3", "DIMM", 1600, 1, 4, 4),
]
for nombre, tipo, fmt, vel, mods, gbm, gbt in RAM:
    r = E.ram(P(nombre, "Memorias RAM"))
    ck(f"ram[{nombre}]", (r["tipo"], r["formato"], r["velocidad"], r["modulos"], r["gb_por_modulo"], r["gb_total"]), (tipo, fmt, vel, mods, gbm, gbt))

# ------------------------------------------------------------ 6. cooling_tiers
COOL = [
 ("Procesador AMD Ryzen 5 5500 3.6GHz", "stock_suficiente"), ("Procesador AMD Ryzen 5 5600 4.4GHz", "stock_suficiente"),
 ("Procesador AMD Ryzen 5 5600G 4.4GHz", "stock_suficiente"), ("Procesador Intel Core i3-12100F 4.3GHz", "stock_suficiente"),
 ("Procesador Intel Core i5-12400F 4.4GHz", "stock_suficiente"), ("Procesador Intel Core i5-13400F 4.6GHz", "stock_suficiente"),
 ("Procesador Intel Core i5-14400F 2.5GHz hasta 4.7GHz", "stock_suficiente"), ("Procesador Intel Core Ultra 5 225F", "stock_suficiente"),
 ("Procesador AMD Ryzen 7 5700X", "torre_o_liquida"), ("Procesador AMD Ryzen 7 5700G", "torre_o_liquida"), ("Procesador Intel Core i7-12700F", "torre_o_liquida"),
 ("Procesador Intel Core Ultra 7 265", "torre_o_liquida"), ("Procesador AMD Ryzen 5 5600X", "torre_o_liquida"), ("Procesador AMD Ryzen 5 7600X", "torre_o_liquida"),
 ("Procesador AMD Ryzen 7 7800X3D", "torre_o_liquida"), ("Procesador Intel Core i5-12600K", "torre_o_liquida"), ("Procesador Intel Core i5-13600KF", "torre_o_liquida"),
 ("Procesador Intel Core Ultra 5 245K", "torre_o_liquida"), ("Procesador Intel Core Ultra 5 250KF Plus", "torre_o_liquida"),
 ("Procesador AMD Ryzen 9 5900X", "liquida_sugerida"), ("Procesador AMD Ryzen 9 7900", "liquida_sugerida"), ("Procesador Intel Core i9-12900F", "liquida_sugerida"),
 ("Procesador Intel Core i9-14900K", "liquida_sugerida"), ("Procesador Intel Core i9-14900KS", "liquida_sugerida"), ("Procesador Intel Core Ultra 9 285K", "liquida_sugerida"),
 ("Procesador AMD Ryzen 9 9950X3D2", "liquida_sugerida"),
 ("Procesador Intel Core i5-13500 hasta 4.8 GHz", "stock_suficiente"),
 ("Procesador Intel Core i5-12400 frecuencia turbo 5GHz", "torre_o_liquida"), ("Procesador generico 3.5 GHz base, 5.1 GHz turbo", "torre_o_liquida"),
 ("Procesador generico 2.5GHz", "stock_suficiente"),     # 2.5GHz no es 5GHz
]
for nombre, nivel in COOL:
    ck(f"cooling[{nombre}]", E.enfriamiento(P(nombre, "Procesadores"))["nivel"], nivel)
for nombre, exp in (("Procesador Intel Core i5-12600K", True), ("Procesador AMD Ryzen 5 7600X", True), ("Procesador AMD Ryzen 7 7800X3D", True),
                    ("Procesador AMD Ryzen 5 5600 con Wraith Stealth", False), ("Procesador Intel Core i5-12400F con cooler", False), ("Procesador AMD Ryzen 5 5500 Tray sin cooler", True),
                    ("Procesador Intel Core i5-12600K con cooler incluido", False), ("Procesador AMD Ryzen 5 5600X", False)):
    ck(f"sin_cooler[{nombre}]", E.enfriamiento(P(nombre))["sin_cooler"], exp)
# coolers
COOLER = [
 ("Cooler AMD Wraith Stealth stock", "stock", [], None), ("Cooler Cooler Master Hyper 212 Black torre 4 heatpipes compatible AM4 AM5 LGA1700 LGA1200", "torre", ["AM4", "AM5", "LGA1200", "LGA1700"], None),
 ("Refrigeracion liquida AIO DeepCool LE520 240mm Intel LGA1700/1200 AMD AM5/AM4", "liquida", ["AM4", "AM5", "LGA1200", "LGA1700"], 240),
 ("Water Cooling Corsair iCUE H150i Elite 360mm LGA1851 LGA1700 AM5", "liquida", ["AM5", "LGA1700", "LGA1851"], 360),
 ("Cooler para CPU Thermalright Assassin X 120 SE Intel LGA 115x/1200/1700 AMD AM4/AM5 ventilador 1700 RPM", "torre", ["AM4", "AM5", "LGA1200", "LGA1700"], None),
 ("Disipador ID-Cooling SE-214-XT ventilador 1200 RPM compatible Intel y AMD", "torre", [], None),   # 1200 RPM no es LGA1200
]
for nombre, tipo, socks, rad in COOLER:
    r = E.cooler(P(nombre, "Coolers"))
    ck(f"cooler[{nombre}]", (r["tipo"], sorted(r["sockets"]), r["radiador_mm"]), (tipo, sorted(socks), rad))

# ------------------------------------------------------------ 7. integrated_graphics
IG = [
 ("Procesador Intel Core i5-12400F", "sin_igpu"), ("Procesador Intel Core i7-13700KF", "sin_igpu"), ("Procesador Intel Core Ultra 5 245KF", "sin_igpu"),
 ("Procesador Intel Core Ultra 5 250KF Plus", "sin_igpu"), ("Procesador Intel Core i3-10100F", "sin_igpu"),
 ("Procesador Intel Core i5-12400", "con_igpu"), ("Procesador Intel Core i9-14900K", "con_igpu"), ("Procesador Intel Core Ultra 7 265K", "con_igpu"),
 ("Procesador Intel Core i3-12100", "con_igpu"), ("Procesador Intel Pentium Gold G7400", "con_igpu"), ("Procesador Intel Core i5-13500T", "con_igpu"),
 ("Procesador AMD Ryzen 5 5600G", "con_igpu"), ("Procesador AMD Ryzen 5 5600GT", "con_igpu"), ("Procesador AMD Ryzen 7 8700G", "con_igpu"),
 ("Procesador AMD Ryzen 5 PRO 4650G", "con_igpu"), ("Procesador AMD Athlon 3000G", "con_igpu"),
 ("Procesador AMD Ryzen 5 7500F", "sin_igpu"), ("Procesador AMD Ryzen 5 9500F", "sin_igpu"), ("Procesador AMD Ryzen 7 8700F", "sin_igpu"),
 ("Procesador AMD Ryzen 5 7600X", "igpu_basica"), ("Procesador AMD Ryzen 7 9800X3D", "igpu_basica"), ("Procesador AMD Ryzen 9 9950X", "igpu_basica"), ("Procesador AMD Ryzen 5 9600X", "igpu_basica"),
 ("Procesador AMD Ryzen 5 5600", "sin_igpu"), ("Procesador AMD Ryzen 5 5600X", "sin_igpu"), ("Procesador AMD Ryzen 7 5700X", "sin_igpu"), ("Procesador AMD Ryzen 7 5800X3D", "sin_igpu"),
 ("Procesador AMD Ryzen 9 5900X", "sin_igpu"), ("Procesador AMD Ryzen 5 3600", "sin_igpu"), ("Procesador AMD Ryzen 5 4500", "sin_igpu"),
]
for nombre, v in IG:
    ck(f"igpu[{nombre}]", E.igpu(P(nombre, "Procesadores")), v)

# ------------------------------------------------------------ 8. PSU watts
CW = [("Procesador AMD Ryzen 5 5600", 90), ("Procesador AMD Ryzen 5 5600X", 90), ("Procesador AMD Ryzen 7 5800X3D", 145), ("Procesador AMD Ryzen 9 5950X", 145),
      ("Procesador AMD Ryzen 5 7600X", 142), ("Procesador AMD Ryzen 7 7800X3D", 140), ("Procesador AMD Ryzen 9 7950X", 230), ("Procesador AMD Ryzen 9 9950X3D", 200),
      ("Procesador AMD Ryzen 9 9900X", 162), ("Procesador Intel Core i3-12100F", 90), ("Procesador Intel Core i5-12400F", 120), ("Procesador Intel Core i5-13400F", 155),
      ("Procesador Intel Core i5-12600K", 150), ("Procesador Intel Core i5-14600K", 182), ("Procesador Intel Core i7-12700KF", 190), ("Procesador Intel Core i7-14700K", 253),
      ("Procesador Intel Core i7-13700F", 220), ("Procesador Intel Core i9-14900K", 253), ("Procesador Intel Core Ultra 5 245K", 160), ("Procesador Intel Core Ultra 7 265K", 250),
      ("Procesador Intel Pentium Gold G6400", 65), ("Procesador desconocido XYZ", 125)]
for nombre, w in CW: ck(f"cpu_w[{nombre}]", E.cpu_w(P(nombre))[0], w)
GW = [("Tarjeta de Video ASUS Dual GeForce RTX 3060 12GB", 170), ("Tarjeta de Video MSI GeForce RTX 3060 Ti Ventus 2X", 200), ("Tarjeta de Video GeForce RTX 4060 8GB", 115),
      ("Tarjeta de Video GeForce RTX 4060 Ti 16GB", 165), ("Tarjeta de Video GeForce RTX 4070 SUPER 12GB", 220), ("Tarjeta de Video GeForce RTX 4070 Ti SUPER", 285),
      ("Tarjeta de Video GeForce RTX 4070 12GB", 200), ("Tarjeta de Video GeForce RTX 4080 SUPER 16GB", 320), ("Tarjeta de Video GeForce RTX 4090 24GB", 450),
      ("Tarjeta de Video GeForce RTX 5050 8GB", 130), ("Tarjeta de Video GeForce RTX5060 8GB", 145), ("Tarjeta de Video GeForce RTX 5060 Ti 16GB", 180), ("Tarjeta de Video GeForce RTX 5070 12GB", 250),
      ("Tarjeta de Video GeForce RTX 5070 Ti 16GB", 300), ("Tarjeta de Video GeForce RTX 5080 16GB", 360), ("Tarjeta de Video GeForce RTX 5090 32GB", 575),
      ("Tarjeta de Video Radeon RX 6600 8GB", 132), ("Tarjeta de Video Radeon RX 6600 XT", 160), ("Tarjeta de Video Radeon RX 7600 8GB", 165), ("Tarjeta de Video Radeon RX 7600XT 16GB", 190),
      ("Tarjeta de Video Radeon RX 7800 XT", 263), ("Tarjeta de Video Radeon RX 7900 XTX", 355), ("Tarjeta de Video Radeon RX 9060 XT 16GB", 160), ("Tarjeta de Video Radeon RX 9070 XT", 304),
      ("Tarjeta de Video Radeon RX 9070", 220), ("Tarjeta de Video GTX 1650 4GB", 75), ("Tarjeta de Video GTX 1660 SUPER", 125), ("Tarjeta de Video Intel Arc B580 12GB", 190), ("Tarjeta de Video Intel Arc B570", 150),
      ("Tarjeta de Video RTX 3050 6GB", 70), ("Tarjeta de Video RTX 3050 8GB", 130), ("Tarjeta de Video Marca X modelo Z", 150)]
for nombre, w in GW: ck(f"gpu_w[{nombre}]", E.gpu_w(P(nombre))[0], w)
FW = [("Fuente de Poder Corsair CV550 550W 80 Plus Bronze", 550), ("Fuente de Poder Cooler Master MWE 650 Watts Gold", 650), ("Fuente EVGA 750 W 80+ Gold", 750),
      ("Fuente de Poder Thermaltake 1000W ATX 3.0 12V-2x6", 1000), ("Fuente Antryx 600 vatios", 600), ("Fuente sin dato de potencia", None), ("Fuente 80 Plus 5000 rpm", None)]
for nombre, w in FW: ck(f"fuente_w[{nombre}]", E.fuente_w(P(nombre, "Fuentes de Poder")), w)
# semaforo end-to-end: R5 5600 (90) + RTX 3060 (170) + base 50 = 310 -> recomendada 387.5 -> 400
c, g = P("Procesador AMD Ryzen 5 5600"), P("Tarjeta de Video GeForce RTX 3060 12GB")
for pot, estado in ((300, "rojo"), (350, "amarillo"), (380, "amarillo"), (400, "verde"), (450, "verde")):
    r = E.psu_estado(c, g, P(f"Fuente de Poder {pot}W"))
    ck(f"semaforo[{pot}W]", (r["estado"], r["total"], r["recomendada"]), (estado, 310, 400))
r = E.psu_estado(P("Procesador Intel Core i9-14900K"), P("Tarjeta de Video GeForce RTX 4090"), P("Fuente 850W"))     # 253+450+50=753
ck("semaforo_i9_4090_850", (r["estado"], r["total"]), ("amarillo", 753))
r = E.psu_estado(P("Procesador Intel Core i9-14900K"), P("Tarjeta de Video GeForce RTX 4090"), P("Fuente 1000W"))
ck("semaforo_i9_4090_1000", (r["estado"], r["recomendada"]), ("verde", 1000))
r = E.psu_estado(P("Procesador AMD Ryzen 5 5600G"), None, P("Fuente 450W"))
ck("semaforo_sin_gpu", (r["estado"], r["total"]), ("verde", 140))

# ------------------------------------------------------------ 8b. casos adversarios (descripciones que nombran OTRAS piezas)
ADV = P("Procesador AMD Ryzen 5 5600", "Procesadores", descripcion="Ideal si vienes de un Core i7 o i9 y quieres pasarte a AM4. Compatible con placas B550 y X570, tarjetas RTX 4090.")
ck("adv_cpu_socket", E.cpu_socket(ADV)["socket"], "AM4")
ck("adv_cooling_no_i7", E.enfriamiento(ADV)["nivel"], "stock_suficiente")
ck("adv_igpu", E.igpu(ADV), "sin_igpu")
ck("adv_cpu_w", E.cpu_w(ADV)[0], 90)
ADV2 = P("Placa Madre ASUS PRIME B550M-A", "Placas Madre", descripcion="Soporta Ryzen 5000, Ryzen 7000? No. Compatible con DDR4 3200. Mejor que una Z790 o B650.")
ck("adv_placa_chipset", E.placa(ADV2)["chipset"], "B550")
ck("adv_placa_ram", E.placa(ADV2)["ram"], ["DDR4"])
ADV3 = P("Tarjeta de Video ASUS Dual RTX 4060 8GB", "Tarjetas de Video", descripcion="Rinde mas que una RTX 3060 Ti y menos que una RTX 4070.")
ck("adv_gpu_w", E.gpu_w(ADV3)[0], 115)
ADV4 = P("Procesador AMD Ryzen 5 5600", "Procesadores", descripcion="Frecuencia turbo hasta 4.4GHz, 6 nucleos, 12 hilos. Cache 35MB.")
ck("adv_freq_44", E.enfriamiento(ADV4)["nivel"], "stock_suficiente")
ck("adv_freq_desc_50", E.enfriamiento(P("Procesador Intel Core i5-12400", descripcion="Turbo hasta 5.0 GHz"))["nivel"], "torre_o_liquida")

# ------------------------------------------------------------ 9. categorias
CATS = [(P("Procesador AMD Ryzen 5 5600", "Procesadores"), "procesador"), (P("Placa Madre ASUS B550", "Placas Madre"), "placa_madre"),
        (P("Memoria Kingston 16GB", "Memorias RAM"), "memoria_ram"), (P("RTX 4060", "Tarjetas de Video"), "tarjeta_video"), (P("CV550", "Fuentes de Poder"), "fuente_poder"),
        (P("Hyper 212", "Coolers y Refrigeración"), "cooler"), (P("NZXT H5", "Gabinetes"), "gabinete"), (P("Kingston NV2 1TB", "SSD / Almacenamiento"), "almacenamiento"),
        (P("Laptop Lenovo IdeaPad Ryzen 5 5500U 16GB RAM", "Laptops"), "laptop"), (P("Procesador Intel Core i5-12400F"), "procesador"), (P("Placa madre MSI B450M"), "placa_madre"),
        (P("Tarjeta de video GeForce RTX 3060"), "tarjeta_video"), (P("Fuente de poder 650W"), "fuente_poder"), (P("Monitor Samsung 24", "Monitores"), None)]
for p, exp in CATS: ck(f"categoria[{p['nombre']}|{p['categoria']}]", E.categoria(p), exp)

# ------------------------------------------------------------ 10. campos y estructura exigidos
for k in ("sockets", "ram_types", "cooling_tiers", "integrated_graphics", "psu_watts"): ck(f"seccion_{k}", k in E.R, True)
ck("margen_25", E.R["psu_watts"]["formula"]["margen_seguridad"], 0.25)
ck("sockets_validos", [s["id"] for s in E.R["sockets"]["valores"]], ["AM4", "AM5", "LGA1200", "LGA1700", "LGA1851"])
for chip in ("A320", "B450", "A520", "B550", "X570", "A620", "B650", "X670", "B850", "X870", "H610", "B660", "B760", "Z690", "Z790", "B860", "Z890"):
    ck(f"chipset_pedido_{chip}", any(c["chipset"] == chip for c in E.R["sockets"]["placas"]["chipsets"]), True)

print(f"\n{total} comprobaciones, {len(fails)} fallos, {n_re} regex compiladas")
for f in fails: print("  FALLO", f)
sys.exit(1 if fails else 0)
