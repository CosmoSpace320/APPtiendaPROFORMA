#!/usr/bin/env python3
"""Pruebas de las secciones nuevas del cerebro v2.0.0. Uso: python test_rules_v2.py <pc_compatibility_rules.json>"""
import sys
from pc_rules_engine import Engine
E = Engine(sys.argv[1] if len(sys.argv) > 1 else "../app/src/main/assets/data/pc_compatibility_rules.json")
fails, total = [], 0
def ck(name, got, exp):
    global total; total += 1
    if got != exp: fails.append(f"{name}: obtenido {got!r} != esperado {exp!r}")
def P(nombre, categoria="", marca="", modelo="", descripcion=""):
    return dict(nombre=nombre, categoria=categoria, marca=marca, modelo=modelo, descripcion=descripcion)

ck("schema", E.R["schema_version"], "2.0.0")
# --- 1. modelo de CPU solo en modelo+nombre+marca
mb = P("Placa Madre ASUS PRIME B550M-A", "Placas madre", "ASUS", "PRIME B550M-A", "Compatible con Ryzen 5 5600X y Ryzen 7 5800X3D. Soporta DDR4.")
ck("placa_chipset_no_cpu_desc", E.placa(mb)["socket"], "AM4")
ck("cpu_socket_ignora_descripcion", E.cpu_socket(P("Procesador generico", "Procesadores", "", "", "Equivale a un Ryzen 5 7600 de AM5")), None)
ck("cpu_socket_modelo", E.cpu_socket(P("Procesador AMD Ryzen 5 5600", "Procesadores", "AMD"))["socket"], "AM4")
# --- 2. formato placa / gabinete
ck("ff_placa_matx", E.formato_placa(mb), "Micro-ATX")
ck("ff_placa_itx", E.formato_placa(P("Placa Madre Gigabyte B550I AORUS PRO AX Mini-ITX")), "Mini-ITX")
ck("ff_placa_atx", E.formato_placa(P("Placa Madre MSI MAG B650 TOMAHAWK WIFI ATX")), "ATX")
ck("ff_placa_atx_default_chipset", E.formato_placa(P("Placa Madre ASUS TUF GAMING B550-PLUS")), "ATX")
ck("ff_case_atx", E.formato_gabinete(P("Gabinete Gamer Vidrio Templado ATX Mid Tower")), "ATX")
ck("ff_case_matx", E.formato_gabinete(P("Gabinete Micro-ATX Mini Tower con fuente")), "Micro-ATX")
ck("ff_case_mid_tower", E.formato_gabinete(P("Gabinete Corsair 4000D Mid Tower")), "ATX")
ck("ff_case_itx", E.formato_gabinete(P("Gabinete Mini-ITX cubo SFF")), "Mini-ITX")
ck("ff_case_lista_mayor", E.formato_gabinete(P("Gabinete soporta ATX, Micro-ATX y Mini-ITX")), "ATX")
ck("compat_ok", E.compat_formato(mb, P("Gabinete ATX Mid Tower"))["nivel"], "verde")
ck("compat_atx_en_matx", E.compat_formato(P("Placa Madre B650 TOMAHAWK ATX"), P("Gabinete Micro-ATX"))["nivel"], "naranja")
ck("compat_itx_en_matx", E.compat_formato(P("Placa B550I Mini-ITX"), P("Gabinete Micro-ATX"))["nivel"], "verde")
ck("compat_desconocido", E.compat_formato(P("Placa rara"), P("Gabinete X"))["nivel"], "amarillo")
# --- 3. M.2 por chipset / explicito
ck("m2_a520", E.m2_puertos(P("Placa Madre ASRock A520M-HDV"))[0], 1)
ck("m2_b550", E.m2_puertos(P("Placa Madre MSI B550 Tomahawk"))[0], 2)
ck("m2_x570", E.m2_puertos(P("Placa Madre Gigabyte X570 AORUS ELITE"))[0], 3)
ck("m2_h610", E.m2_puertos(P("Placa Madre ASUS PRIME H610M-K D4"))[0], 1)
ck("m2_z790", E.m2_puertos(P("Placa Madre ASUS ROG STRIX Z790-E"))[0], 3)
ck("m2_explicito", E.m2_puertos(P("Placa Madre B550 con 3 x M.2 NVMe")), (3, "explicito"))
ck("m2_b760", E.m2_puertos(P("Placa Madre MSI PRO B760M-A WIFI"))[1], "chipset")
# --- 4. dual channel y HDD
ck("dual_1_modulo", E.canal_dual(1, 4), True)
ck("dual_2_modulos", E.canal_dual(2, 4), False)
ck("dual_placa_1_slot", E.canal_dual(1, 1), False)
ck("solo_hdd", E.solo_hdd([P("Disco Duro Seagate Barracuda 1TB HDD")]), True)
ck("hdd+ssd", E.solo_hdd([P("Disco Duro 1TB HDD"), P("SSD NVMe M.2 500GB")]), False)
ck("solo_ssd", E.solo_hdd([P("SSD Kingston 480GB SATA")]), False)
# --- 5. UPS / estabilizador (Ryzen 5 5600 + RTX 3060 = 310 W -> 388)
cpu, gpu = P("Procesador AMD Ryzen 5 5600", "Procesadores", "AMD"), P("Tarjeta de video GeForce RTX 3060 12GB", "Tarjetas de video", "ASUS")
u = E.ups(cpu, gpu)
ck("ups_total", u["total"], 310); ck("ups_rec", u["recomendada"], 388); ck("ups_tipo", u["tipo"], "ups")
ck("ups_alto", E.ups(P("Intel Core i9-14900K", "Procesadores"), P("GeForce RTX 4090 24GB", "Tarjetas de video"))["tipo"], "ups_o_estabilizador")
# --- 6. fuente: semaforo y tablas de GPU por generacion
def w(g): return E.gpu_w(P(g, "Tarjetas de video"))[1]
for nombre in ("GeForce RTX 5090 32GB", "GeForce RTX 5070 Ti", "GeForce RTX 4060 Ti", "GeForce RTX 3080", "Radeon RX 9070 XT", "Radeon RX 7800 XT", "Radeon RX 6600", "Intel Arc B580", "Intel Arc A750"):
    ck("gpu_tabla " + nombre, w(nombre) != "generica", True)
ck("psu_verde", E.psu_estado(cpu, gpu, P("Fuente de poder 650W 80 Plus Bronze"))["estado"], "verde")
ck("psu_rojo", E.psu_estado(cpu, gpu, P("Fuente de poder 300W"))["estado"], "rojo")
ck("psu_amarillo", E.psu_estado(cpu, gpu, P("Fuente de poder 350W"))["estado"], "amarillo")
# --- 7. conectores 12VHPWR / 80 Plus Gold
g50 = P("GeForce RTX 5080 16GB", "Tarjetas de video", "", "", "Requiere conector 12V-2x6 / 12VHPWR 16-pin. Se recomienda fuente 80 Plus Gold")
c = E.conectores(g50, P("Fuente 750W 80 Plus Bronze", "Fuentes de poder"))
ck("falta_16pin", c["falta_16pin"], True); ck("calidad_dudosa", c["calidad_dudosa"], True)
c = E.conectores(g50, P("Fuente 1000W 80 Plus Gold ATX 3.0 con cable 12VHPWR", "Fuentes de poder"))
ck("16pin_ok", c["falta_16pin"], False); ck("gold_ok", c["falta_gold"], False)
ck("sin_16pin_gpu_normal", E.conectores(gpu, P("Fuente 650W 80 Plus Bronze"))["falta_16pin"], False)
# --- 8. holguras en mm
gtx = P("GeForce RTX 4080 Super", "Tarjetas de video", "", "", "Largo: 336 mm. Triple fan")
cas = P("Gabinete ATX Mid Tower", "Gabinetes", "", "", "Max GPU: 320 mm. Maximo cooler 165 mm. Maximo radiador 360 mm")
ck("gpu_largo", E.gpu_largo_mm(gtx), 336); ck("case_gpu", E.gabinete_max_gpu_mm(cas), 320)
ck("gpu_excede", E.holgura_gpu(gtx, cas)["nivel"], "naranja")
ck("gpu_cabe", E.holgura_gpu(P("RTX 3060", "Tarjetas de video", "", "", "Largo: 242 mm"), cas)["nivel"], "verde")
ck("gpu_desconocido", E.holgura_gpu(P("RTX 3060"), cas)["nivel"], "amarillo")
ck("aio_excede", E.holgura_cooler(P("Cooler AIO 360 mm", "Coolers"), P("Gabinete Mini Tower", "", "", "", "Maximo radiador 240 mm"))["nivel"], "naranja")
ck("torre_excede", E.holgura_cooler(P("Cooler torre", "Coolers", "", "", "Altura: 168 mm"), cas)["nivel"], "naranja")
ck("torre_cabe", E.holgura_cooler(P("Cooler torre", "Coolers", "", "", "Altura: 155 mm"), cas)["nivel"], "verde")
# --- 9. selector 3D
ck("3d_gabinete_vidrio", E.modelo_3d("gabinete", P("Gabinete Gamer Vidrio Templado RGB")), ("gamer_vidrio", "parts/gabinete_gamer_vidrio.glb"))
ck("3d_gabinete_negro", E.modelo_3d("gabinete", P("Gabinete Negro Mid Tower"))[0], "negro")
ck("3d_gabinete_default", E.modelo_3d("gabinete", P("Gabinete Blanco ATX"))[0], "default")
ck("3d_ram_rgb", E.modelo_3d("ram", P("Memoria Kingston Fury Beast RGB 16GB DDR5"))[0], "rgb")
ck("3d_ram_default", E.modelo_3d("ram", P("Memoria Kingston Fury Beast 16GB DDR5"))[0], "default")
ck("3d_cooler_liquida", E.modelo_3d("cooler", P("Cooler Liquido AIO 240mm"))[0], "liquida")
ck("3d_cooler_torre", E.modelo_3d("cooler", P("Cooler Hyper 212 Black"))[0], "torre")
ck("3d_cooler_stock", E.modelo_3d("cooler", P("Cooler Intel Stock"))[0], "stock")
ck("3d_gpu_2fan", E.modelo_3d("gpu", P("ASUS Dual RTX 3060"))[0], "2fan")
ck("3d_gpu_3fan", E.modelo_3d("gpu", P("MSI RTX 4070 Gaming X Trio"))[0], "3fan")
ck("3d_ssd_nvme", E.modelo_3d("almacenamiento", P("SSD NVMe M.2 PCIe 4.0 1TB"))[0], "nvme")
ck("3d_ssd_sata", E.modelo_3d("almacenamiento", P("SSD Kingston A400 480GB SATA 2.5"))[0], "sata")
ck("3d_ssd_default", E.modelo_3d("almacenamiento", P("SSD Kingston 480GB"))[0], "default")
print(f"{total} comprobaciones, {len(fails)} fallos")
for f in fails: print("  FALLO", f)
sys.exit(1 if fails else 0)
