"""
Genera las texturas del slime (cuerpo + caras). Requiere Pillow:  pip install pillow
Ejecutar desde la raiz del proyecto:  python tools/generar_texturas.py

Las medidas (SIZES / HEIGHTS) deben coincidir con SlimeGodModel.java.
Textura: 64 x 96.  Cada capa es un cubo w=d=SIZE, h=HEIGHT con texOffs(0, v).
"""
import random
from PIL import Image

OUT = "src/main/resources/assets/slimegod/textures/entity/"
SIZES = [16, 14, 14, 12, 10, 8]
HEIGHTS = [4, 2, 2, 2, 2, 1]
TOTAL_H = sum(HEIGHTS)          # 13
TEX_W, TEX_H = 64, 96
BODY_ALPHA = 235

# offsets verticales (v) y alturas acumuladas de cada capa
V, Y0 = [], []
v = y = 0
for s, h in zip(SIZES, HEIGHTS):
    V.append(v); Y0.append(y)
    v += s + h; y += h

def faces(i):
    """Regiones (x0,y0,x1,y1) de cada cara de la capa i, segun el mapeo UV de Minecraft."""
    s, h, v = SIZES[i], HEIGHTS[i], V[i]
    w = d = s
    return {
        "top":    (d,         v,     d + w,         v + d),
        "bottom": (d + w,     v,     d + 2 * w,     v + d),
        "west":   (0,         v + d, d,             v + d + h),
        "front":  (d,         v + d, d + w,         v + d + h),
        "east":   (d + w,     v + d, 2 * d + w,     v + d + h),
        "back":   (2 * d + w, v + d, 2 * d + 2 * w, v + d + h),
    }

# ------------------------------------------------------------------ CUERPO
# Gris con degradado: abajo claro, arriba mas oscuro. El tinte del slime se multiplica encima.
rng = random.Random(7)
body = Image.new("RGBA", (TEX_W, TEX_H), (0, 0, 0, 0))
bp = body.load()

def shade(t, top=False):
    b = 1.0 - 0.22 * t
    if top:
        b = min(1.0, b + 0.10)
    return b

for i in range(len(SIZES)):
    for name, (x0, y0, x1, y1) in faces(i).items():
        for py in range(y0, y1):
            for px in range(x0, x1):
                if name == "top":
                    b = shade((Y0[i] + HEIGHTS[i]) / TOTAL_H, True)
                elif name == "bottom":
                    b = 0.55
                else:
                    r = py - y0
                    yc = Y0[i] + HEIGHTS[i] - r - 0.5
                    b = shade(yc / TOTAL_H)
                b += rng.uniform(-0.025, 0.025)      # ruido de voxel
                g = max(0, min(255, int(255 * b)))
                bp[px, py] = (g, g, g, BODY_ALPHA)
body.save(OUT + "slime_god.png")

# ------------------------------------------------------------------ CARAS + BRILLOS (sin tinte)
EYE = (14, 22, 62, 255)
PINK = (255, 105, 160, 255)

def base_overlay():
    im = Image.new("RGBA", (TEX_W, TEX_H), (0, 0, 0, 0))
    p = im.load()
    # brillo en la cara superior de la cima (esquina izquierda)
    x0, y0, _, _ = faces(5)["top"]
    for dx in range(1, 4):
        for dy in range(2, 4):
            p[x0 + dx, y0 + dy] = (255, 255, 255, 235)
    p[x0 + 4, y0 + 2] = (255, 255, 255, 200)
    # franja clara en el borde izquierdo de cada escalon
    for i in range(0, 5):
        x0, y0, x1, y1 = faces(i)["top"]
        for yy in range(y0 + 2, y1 - 2):
            p[x0, yy] = (255, 255, 255, 140)
    # brillos en el frente (arriba a la izquierda)
    for i, cols in ((3, (2, 3)), (4, (1, 2)), (5, (1, 2))):
        x0, y0, _, _ = faces(i)["front"]
        for c in cols:
            p[x0 + c, y0] = (255, 255, 255, 215)
    return im

def put_face(im, pixels):
    """pixels: lista de (col 0..13, fila 0..3, color). Fila 0 = y 4 (abajo) ... fila 3 = y 7 (arriba).
    Las filas 0-1 caen en la capa 1 y las filas 2-3 en la capa 2 (ambas de 14 de ancho)."""
    p = im.load()
    f1 = faces(1)["front"]; f2 = faces(2)["front"]
    for c, r, col in pixels:
        if r in (0, 1):
            p[f1[0] + c, f1[1] + (1 - r)] = col
        else:
            p[f2[0] + c, f2[1] + (3 - r)] = col

def rect(c0, c1, r0, r1, col):
    return [(c, r, col) for c in range(c0, c1 + 1) for r in range(r0, r1 + 1)]

neutral = rect(4, 5, 0, 3, EYE) + rect(8, 9, 0, 3, EYE)
happy = ([(4, 2, EYE), (5, 2, EYE), (3, 1, EYE), (6, 1, EYE)]
         + [(8, 2, EYE), (9, 2, EYE), (7, 1, EYE), (10, 1, EYE)])
love = neutral + rect(2, 3, 0, 0, PINK) + rect(10, 11, 0, 0, PINK)
sleeping = rect(3, 5, 1, 1, EYE) + rect(8, 10, 1, 1, EYE)
angry = [(3, 3, EYE), (4, 2, EYE), (3, 1, EYE), (10, 3, EYE), (9, 2, EYE), (10, 1, EYE)]

for name, px in (("neutral", neutral), ("happy", happy), ("love", love),
                 ("sleeping", sleeping), ("angry", angry)):
    im = base_overlay()
    put_face(im, px)
    im.save(OUT + f"face_{name}.png")
print("texturas generadas")
