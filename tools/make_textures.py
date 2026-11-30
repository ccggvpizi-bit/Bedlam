"""Генерирует заглушечные текстуры мобов (чистый Python, без зависимостей).
Потом просто замени PNG на нарисованные — размеры: лягушка 64x32, гоблин 64x64."""
import random, struct, zlib, pathlib

OUT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/bedlam/textures/entity"

def write_png(path, w, h, px):
    raw = b"".join(b"\x00" + bytes(c for p in row for c in p) for row in px)
    def chunk(t, d):
        return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    data = (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))
    path.write_bytes(data)

def canvas(w, h, base, jitter=8, seed=1):
    rnd = random.Random(seed)
    px = []
    for _ in range(h):
        row = []
        for _ in range(w):
            j = rnd.randint(-jitter, jitter)
            row.append((max(0, min(255, base[0] + j)), max(0, min(255, base[1] + j)), max(0, min(255, base[2] + j)), 255))
        px.append(row)
    return px

def fill(px, x0, y0, x1, y1, color):
    for y in range(y0, y1):
        for x in range(x0, x1):
            px[y][x] = color

# ---- лягушка 64x32 ----
f = canvas(64, 32, (72, 150, 60))
fill(f, 18, 0, 26, 10, (205, 228, 150, 255))        # брюхо (низ тела)
fill(f, 5, 22, 12, 23, (40, 95, 35, 255))           # рот
fill(f, 0, 23, 8, 27, (240, 220, 60, 255))          # глаза
f[26][3] = (0, 0, 0, 255)                           # зрачок
f[26][2] = (0, 0, 0, 255)
write_png(OUT / "chaos_frog.png", 64, 32, f)

# ---- гоблин 64x64 (раскладка как у зомби) ----
g = canvas(64, 64, (96, 156, 64), seed=7)
fill(g, 16, 16, 40, 32, (112, 76, 44, 255))         # тело — коричневая куртка
fill(g, 0, 16, 16, 32, (70, 52, 36, 255))           # ноги — тёмные штаны
fill(g, 40, 16, 56, 32, (96, 156, 64, 255))         # руки — зелёная кожа
fill(g, 32, 0, 64, 16, (0, 0, 0, 0))                # слой "шляпы" прозрачный
fill(g, 0, 32, 64, 64, (0, 0, 0, 0))                # неиспользуемая часть прозрачная
fill(g, 9, 11, 11, 12, (240, 230, 60, 255))         # глаза (передняя грань головы 8..16 x 8..16)
fill(g, 13, 11, 15, 12, (240, 230, 60, 255))
g[11][10] = (0, 0, 0, 255)
g[11][13] = (0, 0, 0, 255)
fill(g, 11, 12, 13, 13, (70, 120, 45, 255))         # нос
fill(g, 10, 14, 14, 15, (70, 30, 30, 255))          # рот
write_png(OUT / "goblin.png", 64, 64, g)
# ---- водяной элементаль 64x64 (раскладка как у зомби) ----
w = canvas(64, 64, (52, 112, 220), jitter=20, seed=3)
fill(w, 16, 16, 40, 32, (90, 160, 245, 255))        # тело светлее
fill(w, 0, 16, 16, 32, (36, 84, 190, 255))          # ноги темнее
fill(w, 32, 0, 64, 16, (0, 0, 0, 0))
fill(w, 0, 32, 64, 64, (0, 0, 0, 0))
fill(w, 9, 11, 11, 12, (235, 250, 255, 255))        # глаза
fill(w, 13, 11, 15, 12, (235, 250, 255, 255))
w[11][10] = (10, 30, 90, 255)
w[11][13] = (10, 30, 90, 255)
fill(w, 10, 14, 14, 15, (20, 50, 130, 255))         # рот
write_png(OUT / "water_elemental.png", 64, 64, w)

# ---- живой блок 16x16: ручки/ножки (0..8, 0..7), глаза (0..6, 8..11) ----
b = canvas(16, 16, (214, 170, 120), jitter=6, seed=5)
fill(b, 0, 8, 6, 11, (250, 250, 250, 255))          # белки
b[10][2] = (20, 20, 20, 255)                        # зрачок на передней грани (1..3, 9..11)
b[9][2] = (20, 20, 20, 255)
write_png(OUT / "living_block.png", 16, 16, b)
# ---- летающие тарелки 128x64 (диск (0,0)-(96,28), купол (0,30)-(48,47), плита (50,30)-(106,46), огни (0,50)-(8,54)) ----
def ufo(path, light, seed):
    u = canvas(128, 64, (150, 156, 168), jitter=10, seed=seed)
    fill(u, 0, 0, 96, 28, (140, 146, 158, 255))
    fill(u, 24, 0, 48, 24, (180, 186, 198, 255))          # верх диска светлее
    fill(u, 0, 30, 48, 47, (120, 200, 230, 255))          # купол — стекло
    fill(u, 50, 30, 106, 46, (70, 74, 84, 255))           # нижняя плита тёмная
    fill(u, 0, 50, 8, 54, light)                          # огни
    write_png(OUT / path, 128, 64, u)

ufo("ufo_abductor.png", (80, 255, 110, 255), 11)
ufo("ufo_shooter.png", (255, 60, 60, 255), 12)

# ---- демоны 64x64 (раскладка как у зомби + рога (0,32) и крылья (16,32)) ----
def demon(path, skin, cloth, glow, seed):
    d = canvas(64, 64, skin, jitter=10, seed=seed)
    fill(d, 16, 16, 40, 32, cloth)                        # тело
    fill(d, 0, 16, 16, 32, tuple(max(0, c - 25) for c in cloth[:3]) + (255,))   # ноги
    fill(d, 40, 16, 56, 32, skin + (255,))                # руки
    fill(d, 32, 0, 64, 16, (0, 0, 0, 0))                  # слой шляпы прозрачный
    fill(d, 0, 32, 8, 38, (230, 220, 200, 255))           # рога
    fill(d, 16, 32, 34, 50, (60, 15, 20, 255))            # крылья
    fill(d, 9, 11, 11, 12, glow)                          # глаза на лице
    fill(d, 13, 11, 15, 12, glow)
    fill(d, 10, 14, 14, 15, (30, 5, 5, 255))              # рот
    write_png(OUT / path, 64, 64, d)

demon("demon_imp.png", (190, 50, 40), (110, 25, 25, 255), (255, 230, 80, 255), 21)
demon("demon_brute.png", (140, 30, 30), (60, 20, 20, 255), (255, 120, 40, 255), 22)
demon("demon_caster.png", (110, 40, 120), (40, 15, 60, 255), (120, 255, 255, 255), 23)
demon("demon_lord.png", (35, 10, 12), (15, 5, 8, 255), (255, 40, 40, 255), 24)
print("ok ->", OUT)
