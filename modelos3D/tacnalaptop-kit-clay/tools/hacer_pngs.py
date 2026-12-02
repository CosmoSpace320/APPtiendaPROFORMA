import os, sys
from PIL import Image, ImageDraw
from render_glb import load, render
P = "../out/parts"; O = "../out/png"; os.makedirs(O, exist_ok=True)
views = {"gabinete": (32, 14), "placa": (28, 10), "cpu": (28, 30), "cooler_stock": (28, 25), "cooler_torre": (30, 14),
         "ram": (40, 14), "gpu": (30, 10), "gpu_compacta": (30, 10), "psu": (30, 16), "ssd": (28, 30),
         "laptop": (-28, 16), "monitor": (-22, 10), "teclado": (-24, 32), "mouse": (-30, 28), "pc_armada": (32, 14)}
names = list(views)
for n in names:
    y, p = views[n]
    render(load(f"{P}/{n}.glb"), y, p, 512, 2, True).save(f"{O}/model_{n}.png")
    print(n, flush=True)
cols = 5; cell = 320; rows = (len(names) + cols - 1) // cols
sheet = Image.new("RGB", (cols * cell, rows * cell), (30, 25, 22)); d = ImageDraw.Draw(sheet)
for i, n in enumerate(names):
    im = Image.open(f"{O}/model_{n}.png").resize((cell - 20, cell - 40), Image.LANCZOS)
    x, y = (i % cols) * cell, (i // cols) * cell
    sheet.paste(im, (x + 10, y + 30), im); d.text((x + 12, y + 10), n, fill=(46, 209, 139))
sheet.save("../out/preview_kit_clay.png")
