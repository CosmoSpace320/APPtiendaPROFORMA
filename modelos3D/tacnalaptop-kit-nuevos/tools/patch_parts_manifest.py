"""Agrega la variante "sata" al slot "ssd" de parts_manifest.json.
Uso: python patch_parts_manifest.py ruta/a/parts_manifest.json
NO probado contra tu archivo real (no me llegó): hace una copia .bak y, si no reconoce
la estructura, imprime el fragmento para pegarlo a mano."""
import json, sys, copy, shutil
p = sys.argv[1] if len(sys.argv) > 1 else 'parts_manifest.json'
data = json.load(open(p, encoding='utf-8'))
def swap(o):
    if isinstance(o, str): return o.replace('ssd.glb', 'ssd_sata.glb').replace('clay_ssd.png', 'clay_ssd_sata.png').replace('clay_ssd', 'clay_ssd_sata') if 'sata' not in o else o
    if isinstance(o, list): return [swap(x) for x in o]
    if isinstance(o, dict): return {k: swap(v) for k, v in o.items()}
    return o
def find(d):
    if isinstance(d, dict):
        for k, v in d.items():
            if k == 'ssd' and isinstance(v, dict): return v
            r = find(v)
            if r is not None: return r
    elif isinstance(d, list):
        for x in d:
            r = find(x)
            if r is not None: return r
slot = find(data)
vs = slot.get('variants') if slot else None
if isinstance(vs, dict) and vs:
    vs['sata'] = swap(copy.deepcopy(next(iter(vs.values()))))
    shutil.copy(p, p + '.bak'); json.dump(data, open(p, 'w', encoding='utf-8'), indent=2, ensure_ascii=False)
    print('OK: variante "sata" agregada (copia en %s.bak). Revisa nombres de archivo/pivote.' % p)
else:
    print('Estructura no reconocida. Agrega a mano dentro de slots.ssd.variants:')
    print(json.dumps({"sata": {"model": "assets/3d/parts/ssd_sata.glb", "png": "clay_ssd_sata"}}, indent=2))
