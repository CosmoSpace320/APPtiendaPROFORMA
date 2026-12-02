"""build_studio.py - genera el paquete completo tacnalaptop-kit-animaciones-studio (tema Ice Liquid Glass).
Uso:  python build_studio.py [carpeta_salida] [--jobs 2] [--skip-anim]
Requiere al lado: tacna_glbkit.py, build_nuevos.py, build_menus_anim.py, studio_kit.py, anim_scenes.py,
                  render_anim.py, build_clay_variantes.py, build_ilustraciones.py, build_extras_png.py
Solo numpy + Pillow (con soporte WebP). Tiempo aprox.: 10-15 min con 2 núcleos (las animaciones son lo pesado).
"""
import os, sys, json, glob, shutil, zipfile, subprocess, pickle
from concurrent.futures import ThreadPoolExecutor
HERE = os.path.dirname(os.path.abspath(__file__))
args = [a for a in sys.argv[1:] if not a.startswith('--')]
OUT = os.path.abspath(args[0] if args else os.path.join(HERE, '..', 'build_studio'))
JOBS = int(sys.argv[sys.argv.index('--jobs') + 1]) if '--jobs' in sys.argv else 2
MAIN = os.path.join(OUT, 'app/src/main'); DR = os.path.join(MAIN, 'res/drawable-nodpi'); RAW = os.path.join(MAIN, 'res/raw')
ANIMS = ['anim_welcome_hero', 'anim_login_acceso', 'anim_bienvenida_cliente', 'anim_bienvenida_admin', 'anim_pedido_yape']
TMP = os.path.join(OUT, '_frames')
for d in (DR, RAW, TMP): os.makedirs(d, exist_ok=True)
py = [sys.executable]

def run(*a): subprocess.run(py + [os.path.join(HERE, a[0])] + list(a[1:]), check=True)

# 1) animaciones (en paralelo)
if '--skip-anim' not in sys.argv:
    with ThreadPoolExecutor(JOBS) as ex: list(ex.map(lambda n: run('render_anim.py', n, TMP), ANIMS))
from PIL import Image, ImageDraw, ImageFont, ImageSequence
for n in ANIMS:
    if not os.path.isfile(os.path.join(TMP, n + '.webp')): continue      # --skip-anim: conserva los ya generados
    shutil.copy(os.path.join(TMP, n + '.webp'), os.path.join(DR, n + '.webp'))   # drawable: Animated WebP
    shutil.copy(os.path.join(TMP, n + '.gif'), os.path.join(RAW, n + '.gif'))     # raw: GIF (mismo nombre no puede repetirse en drawable)
# 2) variantes clay, ilustraciones, PNG de extras
run('build_clay_variantes.py', MAIN, *(['--ref', sys.argv[sys.argv.index('--ref') + 1]] if '--ref' in sys.argv else []))
run('build_ilustraciones.py', MAIN)
run('build_extras_png.py', MAIN)
# 3) manifest
src = os.path.join(HERE, '..', 'parts_manifest.json')
man = json.load(open(src)) if os.path.isfile(src) else json.load(open(os.path.join(HERE, 'parts_manifest.json')))
man['case'].setdefault('variants', {'default': man['case']['file']})['negro'] = 'parts/gabinete_negro.glb'
man['slots']['cooler']['variants']['liquida'] = 'parts/cooler_liquida.glb'
man['slots']['cooler']['notas_liquida'] = ('origen del glb = slot_cooler; bomba sobre la CPU (+Z) + 2 mangueras + radiador 2x120 bajo el techo; '
                                           'nodos animables: pump, radiator/fan_1, radiator/fan_2 (girar en Y)')
man['slots']['ram']['variants']['rgb'] = 'parts/ram_rgb.glb'
man['slots']['ram']['notas_rgb'] = 'nodo rgb_bar = barra luminosa (emisivo cian/menta), animable por emissiveIntensity'
os.makedirs(os.path.join(MAIN, 'assets/3d'), exist_ok=True)
json.dump(man, open(os.path.join(MAIN, 'assets/3d/parts_manifest.json'), 'w'), ensure_ascii=False, indent=2)
# 4) hoja de contacto de animaciones
try: F = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf', 18); Fs = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf', 13)
except Exception: F = Fs = ImageFont.load_default()
cell, mg, lab = 200, 14, 34
W = 6 * cell + 7 * mg; H = len(ANIMS) * (cell + lab) + (len(ANIMS) + 1) * mg + 40
sheet = Image.new('RGBA', (W, H), (0xF1, 0xF5, 0xFB, 255)); d = ImageDraw.Draw(sheet)
d.text((mg, 12), 'TacnaLaptop · animaciones hero (540x540 · 30 fps · 90 frames · bucle 3.0 s) — frames 0/15/30/45/60/75', fill=(30, 41, 59), font=F)
for r, n in enumerate(ANIMS):
    im = Image.open(os.path.join(DR, n + '.webp')); frs = [f.convert('RGBA').copy() for f in ImageSequence.Iterator(im)]
    y = 40 + mg + r * (cell + lab + mg)
    d.text((mg, y), n + '.webp / .gif', fill=(29, 99, 255), font=F)
    for c, k in enumerate((0, 15, 30, 45, 60, 75)):
        x = mg + c * (cell + mg)
        d.rounded_rectangle([x, y + lab - 6, x + cell, y + lab - 6 + cell], 14, fill=(255, 255, 255, 205), outline=(255, 255, 255, 255))
        sheet.alpha_composite(frs[k].resize((cell, cell), Image.LANCZOS), (x, y + lab - 6))
        d.text((x + 8, y + lab), 'f%02d  %.1fs' % (k, k / 30), fill=(100, 116, 139), font=Fs)
sheet.convert('RGB').save(os.path.join(OUT, 'preview_animaciones.png'))
# 5) hoja de vista previa de estáticos
items = [('clay_gabinete_negro', 'gabinete_negro.glb'), ('clay_cooler_liquida', 'cooler_liquida.glb'), ('clay_ram_rgb', 'ram_rgb.glb'),
         ('illus_sin_pedidos', '320 px'), ('illus_sin_notificaciones', '320 px'), ('illus_pago_confirmado', '320 px'),
         ('model_flota_hardware', '512 px'), ('model_nucleo_carga', '512 px'), ('model_caja_pedido', '512 px'),
         ('model_consola_admin', '512 px'), ('model_router_senal', '512 px')]
cell = 240; cols = 6; rows = 2
sheet = Image.new('RGBA', (cols * cell + (cols + 1) * mg, rows * (cell + 30) + (rows + 1) * mg + 36), (0xF1, 0xF5, 0xFB, 255)); d = ImageDraw.Draw(sheet)
d.text((mg, 10), 'Variantes clay (armador) · ilustraciones de estado · PNG de respaldo extras (fondo #F1F5FB)', fill=(30, 41, 59), font=F)
for i, (n, sub) in enumerate(items):
    x = mg + (i % cols) * (cell + mg); y = 36 + mg + (i // cols) * (cell + 30 + mg)
    d.rounded_rectangle([x, y, x + cell, y + cell], 16, fill=(255, 255, 255, 205), outline=(255, 255, 255, 255))
    sheet.alpha_composite(Image.open(os.path.join(DR, n + '.png')).convert('RGBA').resize((cell, cell), Image.LANCZOS), (x, y))
    d.text((x + 4, y + cell + 6), n + '.png', fill=(51, 65, 85), font=Fs)
sheet.convert('RGB').save(os.path.join(OUT, 'preview_kit_studio.png'))
# 6) zip
shutil.rmtree(TMP, ignore_errors=True)
zp = os.path.join(os.path.dirname(OUT), 'tacnalaptop-kit-animaciones-studio.zip')
with zipfile.ZipFile(zp, 'w', zipfile.ZIP_DEFLATED) as z:
    for f in sorted(glob.glob(os.path.join(OUT, '**', '*'), recursive=True)):
        if os.path.isfile(f): z.write(f, os.path.relpath(f, OUT))
print('ZIP:', zp)
