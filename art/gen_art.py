"""Original Minecraft-inspired pixel art for the minecraft-hud mod (drawn from scratch here, no Mojang assets).
Writes art/out/healthb-overlay.png (512x512, same layout as the game's HUD sheet; only the patched rectangles are
filled) and art/out/healthb-regions.txt (field name + rectangle the mod patches)."""
from PIL import Image
import os
OUT = os.path.join(os.path.dirname(__file__), "out"); os.makedirs(OUT, exist_ok=True)

def hexc(h, a=255):
    h = h.lstrip('#'); return (int(h[0:2],16), int(h[2:4],16), int(h[4:6],16), a)

REG = {  # name: (x, y, w, h) in the 512x512 HUD sheet (same as the game's TextureRegion fields of class u)
    "dl": (0, 128, 128, 128),   # inventory slot
    "dk": (129, 128, 128, 128), # selected slot
    "dj": (384, 128, 128, 128), # hotbar slot / hover slot
    "cC": (0, 260, 420, 220),   # status panel (icons + bar troughs)
    "cD": (0, 484, 15, 28),     # bar fill left cap
    "cE": (15, 484, 260, 28),   # bar fill middle (stretched)
    "cF": (275, 484, 15, 28),   # bar fill right cap
    "cG": (0, 36, 290, 28),     # bar frame overlay (segments)
}

def grid_img(rows, pal, scale):
    h = len(rows); w = len(rows[0])
    im = Image.new("RGBA", (w*scale, h*scale), (0,0,0,0)); px = im.load()
    for y, r in enumerate(rows):
        for x, ch in enumerate(r):
            c = pal.get(ch)
            if c is None: continue
            for yy in range(scale):
                for xx in range(scale): px[x*scale+xx, y*scale+yy] = c
    return im

# ---------------------------------------------------------------- slots (16x16 logical, 8 texels per pixel)
def slot(kind):
    n = 16; g = [['.']*n for _ in range(n)]
    def ring(i, tl, br, corner=None):
        for k in range(i, n-i):
            g[i][k] = tl; g[k][i] = tl; g[n-1-i][k] = br; g[k][n-1-i] = br
        if corner: g[i][n-1-i] = corner; g[n-1-i][i] = corner
    for y in range(n):
        for x in range(n): g[y][x] = 'I'
    if kind == "dl":    # recessed inventory slot
        ring(0, 'D', 'W', 'I')
        pal = {'D': hexc('373737'), 'W': hexc('FFFFFF'), 'I': hexc('8B8B8B')}
    elif kind == "dj":  # hotbar / hover slot: dark outline + recessed bevel, slightly see-through lighter body
        ring(0, 'O', 'O'); ring(1, 'D', 'L', 'I')
        pal = {'O': hexc('1E1E1E', 235), 'D': hexc('4A4A4A', 235), 'L': hexc('D8D8D8', 235), 'I': hexc('9C9C9C', 205)}
    else:               # dk selected: chunky white frame
        ring(0, 'O', 'O'); ring(1, 'W', 'W'); ring(2, 'H', 'S'); ring(3, 'O2', 'O2')
        for y in range(n):
            for x in range(n):
                if g[y][x] == 'O2': g[y][x] = 'P'
        pal = {'O': hexc('101010'), 'W': hexc('FFFFFF'), 'H': hexc('E6E6E6'), 'S': hexc('A8A8A8'), 'P': hexc('3C3C3C', 230), 'I': hexc('B4B4B4', 215)}
    # notch the outer corners (blocky rounded look)
    if kind != "dl":
        for (x, y) in [(0,0),(n-1,0),(0,n-1),(n-1,n-1)]: g[y][x] = '.'
    return grid_img(["".join(r) for r in g], pal, 8)

# ---------------------------------------------------------------- bars
def bar_fill(w):
    # vertical-only shading (the game stretches this horizontally). 28 rows = 7 logical rows of 4 texels.
    prof = [None, 'FFFFFF', 'E2E2E2', 'D6D6D6', 'CACACA', '9A9A9A', None]
    im = Image.new("RGBA", (w, 28), (0,0,0,0)); px = im.load()
    for y in range(28):
        c = prof[y // 4]
        if c is None: continue
        for x in range(w): px[x, y] = hexc(c)
    return im

def bar_frame():
    W, H = 290, 28
    im = Image.new("RGBA", (W, H), (0,0,0,0)); px = im.load()
    K = hexc('141414'); SH = (255, 255, 255, 95)
    for y in range(H):
        for x in range(W):
            if x < 4 or x >= W-4 or y < 4 or y >= H-4: px[x, y] = K
    seg = 10
    for k in range(1, seg):
        cx = round(k * W / seg)
        for x in range(cx-2, cx+2):
            for y in range(H): px[x, y] = K
    for k in range(seg):  # tiny glint in each segment
        x0 = round(k * W / seg) + (4 if k == 0 else 2)
        for x in range(x0, x0+4):
            for y in range(4, 8): px[x, y] = SH
    # notch outer corners
    for (x0, y0) in [(0,0),(W-4,0),(0,H-4),(W-4,H-4)]:
        for x in range(x0, x0+4):
            for y in range(y0, y0+4): px[x, y] = (0,0,0,0)
    return im

# ---------------------------------------------------------------- icons (9x9 logical, 4 texels per pixel)
HEART = ["..KK.KK..",
         ".KRRKRRK.",
         "KRWRRRRDK",
         "KRWRRRRDK",
         "KRRRRRRDK",
         ".KRRRRDK.",
         "..KRRDK..",
         "...KDK...",
         "....K...."]
BOLT  = ["....KKKKK",
         "...KYWYK.",
         "..KYWYK..",
         ".KYYYKKKK",
         "KYYYYYYOK",
         "KKKKYYOK.",
         "...KYOK..",
         "..KYOK...",
         "..KKK...."]
BUBBLE= ["..KKKKK..",
         ".KBBBBBK.",
         "KBWWBBBBK",
         "KBWBBBBBK",
         "KBBBBBBBK",
         "KBBBBBBDK",
         "KBBBBBDDK",
         ".KBBDDDK.",
         "..KKKKK.."]
ICONPAL = {'K': hexc('1A1010'), 'R': hexc('E3342C'), 'D': hexc('A11E19'), 'W': hexc('FFFFFF'),
           'Y': hexc('FFD83A'), 'O': hexc('D99A12'), 'B': hexc('7CCBFF'), }
BUBPAL = dict(ICONPAL, D=hexc('3E8FD6'))

def panel():
    W, H, S = 420, 220, 4
    # bar rectangles in panel texels (bottom-up y), from the game's draw math (inventory view; HUD view is within 1.5 texels)
    bars = [(119.3, 134.5), (99.3, 86.5), (79.3, 38.5)]
    gw, gh = W // S, H // S
    mask = [[False]*gw for _ in range(gh)]
    rows = []
    for (bx, by) in bars:
        x0 = int((bx - 52) // S); x1 = int((bx + 290 + 12) // S)
        ytop = H - (by + 28); y0 = int((ytop - 12) // S); y1 = int((ytop + 28 + 12) // S)
        rows.append((x0, x1, y0, y1))
        for y in range(max(0,y0), min(gh,y1+1)):
            for x in range(max(0,x0), min(gw,x1+1)): mask[y][x] = True
    def m(x, y): return 0 <= x < gw and 0 <= y < gh and mask[y][x]
    im = Image.new("RGBA", (W, H), (0,0,0,0)); px = im.load()
    def put(x, y, c):
        for yy in range(S):
            for xx in range(S): px[x*S+xx, y*S+yy] = c
    OUTL = hexc('101010'); BODY = hexc('C6C6C6', 235); HI = hexc('FFFFFF', 240); SHD = hexc('555555', 240)
    def outer(x, y): return not m(x, y)
    outl = [[False]*gw for _ in range(gh)]
    for y in range(gh):
        for x in range(gw):
            if not mask[y][x]: continue
            if any(outer(x+dx, y+dy) for dx in (-1,0,1) for dy in (-1,0,1)):
                convex = (outer(x-1,y) or outer(x+1,y)) and (outer(x,y-1) or outer(x,y+1))
                if convex: continue  # notched outer corner
                outl[y][x] = True
    def o(x, y): return 0 <= x < gw and 0 <= y < gh and outl[y][x]
    for y in range(gh):
        for x in range(gw):
            if not mask[y][x]: continue
            if outl[y][x]: put(x, y, OUTL); continue
            if any(outer(x+dx, y+dy) for dx in (-1,0,1) for dy in (-1,0,1)): continue  # cell next to a notch
            if o(x-1,y) or o(x,y-1) or o(x-1,y-1): put(x, y, HI)
            elif o(x+1,y) or o(x,y+1) or o(x+1,y+1): put(x, y, SHD)
            else: put(x, y, BODY)
    # bar troughs (recessed), exact texel positions
    for (bx, by) in bars:
        x0 = round(bx) - 4; x1 = round(bx) + 290 + 4; y0 = round(H - (by + 28)) - 4; y1 = round(H - by) + 4
        for y in range(y0, y1):
            for x in range(x0, x1):
                if y < y0 + 4 or x < x0 + 4: c = hexc('373737')
                elif y >= y1 - 4 or x >= x1 - 4: c = hexc('FFFFFF')
                else: c = hexc('2A2A2A')
                px[x, y] = c
    for (bx, by), icon, pal in zip(bars, [HEART, BOLT, BUBBLE], [ICONPAL, ICONPAL, BUBPAL]):
        ic = grid_img(icon, pal, S)
        cx = round(bx) - 12 - ic.width; cy = round(H - (by + 14)) - ic.height // 2
        im.alpha_composite(ic, (cx, cy))
    return im

def build():
    sheet = Image.new("RGBA", (512, 512), (0,0,0,0))
    parts = {"dl": slot("dl"), "dk": slot("dk"), "dj": slot("dj"), "cC": panel(),
             "cD": bar_fill(15), "cE": bar_fill(260), "cF": bar_fill(15), "cG": bar_frame()}
    for k, im in parts.items():
        x, y, w, h = REG[k]; assert im.size == (w, h), (k, im.size)
        sheet.paste(im, (x, y))
    sheet.save(os.path.join(OUT, "healthb-overlay.png"))
    with open(os.path.join(OUT, "healthb-regions.txt"), "w") as f:
        f.write("# minecraft-hud: which rectangles of the game's HUD sheet (data/pics/healthb.png, 512x512) are replaced.\n")
        f.write("# field x y w h  -- the mod only patches a rectangle when the game's TextureRegion field has exactly this rectangle.\n")
        for k, (x, y, w, h) in REG.items(): f.write(f"{k} {x} {y} {w} {h}\n")
    return sheet, parts

if __name__ == "__main__":
    s, p = build()
    big = s.resize((1024, 1024), Image.NEAREST); bg = Image.new("RGBA", big.size, (255, 0, 255, 255)); bg.alpha_composite(big)
    bg.convert("RGB").save(os.path.join(OUT, "_sheet_view.png"))
    print("ok")

# ======================================================================= 0.2.0: Minecraft-style HUD rows
# hud-icons.png: 1 texel = 1 art pixel, drawn by the mod with nearest filtering.
HEART_FULL = ["..KK.KK..",
              ".KRRKRRK.",
              "KRWRRRRDK",
              "KRWRRRRDK",
              "KRRRRRRDK",
              ".KRRRRDK.",
              "..KRRDK..",
              "...KDK...",
              "....K...."]
FOOD_FULL = ["....KKKK.",
             "...KMMHMK",
             "..KMMMHMK",
             "..KMMMMMK",
             "..KMMMMDK",
             ".KBKDDDK.",
             "KBBBKKK..",
             "KBBK.....",
             ".KK......"]
ROWPAL = {'K': hexc('1A1010'), 'R': hexc('E3342C'), 'D': hexc('A11E19'), 'W': hexc('FFFFFF'),
          'M': hexc('C8733A'), 'H': hexc('EBA468'), 'B': hexc('F1EBDD'), 'E': hexc('3A2020', 200), 'F': hexc('FFFFFF')}
FOODPAL = dict(ROWPAL, D=hexc('8E4A22'))

def empty_of(rows, flash=False):
    out = []
    for r in rows:
        out.append("".join(('F' if flash else 'K') if c == 'K' else ('.' if c == '.' else 'E') for c in r))
    return out

def half_of(full, empty, keep_left):
    out = []
    for rf, re_ in zip(full, empty):
        out.append("".join(rf[i] if (i <= 4 if keep_left else i >= 4) else re_[i] for i in range(9)))
    return out

DIGITS = {  # 3x5 pixel digits, original
    '0': ["###", "#.#", "#.#", "#.#", "###"], '1': [".#.", "##.", ".#.", ".#.", "###"],
    '2': ["###", "..#", "###", "#..", "###"], '3': ["###", "..#", ".##", "..#", "###"],
    '4': ["#.#", "#.#", "###", "..#", "..#"], '5': ["###", "#..", "###", "..#", "###"],
    '6': ["###", "#..", "###", "#.#", "###"], '7': ["###", "..#", ".#.", ".#.", ".#."],
    '8': ["###", "#.#", "###", "#.#", "###"], '9': ["###", "#.#", "###", "..#", "###"],
    '%': ["#.#", "..#", ".#.", "#..", "#.#"]}

ICON_ATLAS = {}  # name: (x, y, w, h)
def build_icons():
    im = Image.new("RGBA", (128, 32), (0, 0, 0, 0))
    def put(name, rows, pal, x, y):
        im.paste(grid_img(rows, pal, 1), (x, y)); ICON_ATLAS[name] = (x, y, len(rows[0]), len(rows))
    he = empty_of(HEART_FULL); fe = empty_of(FOOD_FULL)
    put("heart_full", HEART_FULL, ROWPAL, 0, 0)
    put("heart_half", half_of(HEART_FULL, he, True), ROWPAL, 10, 0)
    put("heart_empty", he, ROWPAL, 20, 0)
    put("heart_flash", empty_of(HEART_FULL, True), ROWPAL, 30, 0)
    put("food_full", FOOD_FULL, FOODPAL, 40, 0)
    put("food_half", half_of(FOOD_FULL, fe, False), FOODPAL, 50, 0)
    put("food_empty", fe, FOODPAL, 60, 0)
    # XP-style bar: 1-pixel-wide vertical profiles (stretched sideways by the mod)
    put("bar_back", ["K", "E", "E", "E", "K"], {'K': hexc('101010'), 'E': hexc('2A2A2A', 220)}, 70, 0)
    put("bar_fill", ["K", "H", "M", "D", "K"], {'K': hexc('101010'), 'H': hexc('B8F2FF'), 'M': hexc('4FC8F0'), 'D': hexc('2B86B8')}, 72, 0)
    put("bar_fill_low", ["K", "H", "M", "D", "K"], {'K': hexc('101010'), 'H': hexc('FFC4B8'), 'M': hexc('F0604F'), 'D': hexc('B82B2B')}, 74, 0)
    put("bar_tick", ["K", "K", "K", "K", "K"], {'K': hexc('101010')}, 76, 0)
    put("white", ["W"], {'W': hexc('FFFFFF')}, 78, 0)
    x = 0
    for ch, rows in DIGITS.items():
        put("d" + ch, rows, {'#': hexc('FFFFFF')}, x, 12); x += 4
    return im

def write_icons():
    im = build_icons()
    im.save(os.path.join(OUT, "hud-icons.png"))
    with open(os.path.join(OUT, "hud-icons.txt"), "w") as f:
        f.write("# minecraft-hud: sprites in hud-icons.png (name x y w h), 1 texel = 1 pixel-art pixel\n")
        for k, (x, y, w, h) in ICON_ATLAS.items(): f.write(f"{k} {x} {y} {w} {h}\n")
    big = im.resize((im.width * 8, im.height * 8), Image.NEAREST); bg = Image.new("RGBA", big.size, (255, 0, 255, 255)); bg.alpha_composite(big)
    bg.convert("RGB").save(os.path.join(OUT, "_icons_view.png"))
    return im

if __name__ == "__main__":
    write_icons(); print("icons ok")
