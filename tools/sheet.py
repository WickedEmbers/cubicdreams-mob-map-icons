"""Contact sheet: per mob, final icon on grass / snow / dark at 4x, plus head and body variants. Usage: sheet.py <mobmapicons dir> <out.png> [filter: missing|all]"""
import sys, csv, os
from PIL import Image, ImageDraw, ImageFont
src, out, mode = sys.argv[1], sys.argv[2], (sys.argv[3] if len(sys.argv) > 3 else "missing")
rows = [r for r in csv.DictReader(open(os.path.join(src, "report.csv"))) if mode == "all" or r["ftb_icon_before"] == "none"]
rows.sort(key=lambda r: r["entity"])
Z, CELL_W, CELL_H, COLS = 4, 330, 84, 4
BGS = [(96, 150, 64), (235, 240, 245), (40, 40, 48)]
font = ImageFont.load_default()
sheet = Image.new("RGB", (CELL_W * COLS, CELL_H * ((len(rows) + COLS - 1) // COLS) + 30), (24, 24, 28))
d = ImageDraw.Draw(sheet)
d.text((8, 8), f"{len(rows)} mobs. Per mob: final icon on grass/snow/dark (4x), then head, 3/4 body and side body variants (2x). Label: id [what was used]", fill=(230, 230, 230), font=font)
def load(kind, flat):
    p = os.path.join(src, "preview", kind, flat + ".png")
    return Image.open(p).convert("RGBA") if os.path.exists(p) else None
for i, r in enumerate(rows):
    x, y = (i % COLS) * CELL_W + 6, (i // COLS) * CELL_H + 34
    ns, path = r["entity"].split(":", 1)
    flat = ns + "__" + path.replace("/", "_")
    fin = load("final", flat)
    if fin:
        big = fin.resize((16 * Z, 16 * Z), Image.NEAREST)
        for j, bg in enumerate(BGS):
            tile = Image.new("RGBA", big.size, bg + (255,)); tile.alpha_composite(big)
            sheet.paste(tile.convert("RGB"), (x + j * (16 * Z + 2), y))
    xo = x + 3 * (16 * Z + 2) + 4
    for k, kind in enumerate(("head", "body", "side")):
        im = load(kind, flat)
        if im:
            t = Image.new("RGBA", (32, 32), BGS[0] + (255,)); t.alpha_composite(im.resize((32, 32), Image.NEAREST))
            sheet.paste(t.convert("RGB"), (xo + k * 34, y))
    label = path if ns == "minecraft" else f"{ns.split('_')[0][:10]}:{path}"
    d.text((x, y + 16 * Z + 2), f"{label[:40]} [{r['icon']}]", fill=(220, 220, 220), font=font)
sheet.save(out)
print(out, sheet.size)
