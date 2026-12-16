"""
Genera las texturas del slime a partir de la geometria del modelo de Blockbench.
Cada pixel recibe su color segun su ALTURA REAL en el cuerpo (degradado) y la
orientacion de su cara respecto a la luz, mas brillos blancos arriba a la izquierda.

Requiere Pillow:  pip install pillow
Ejecutar desde la raiz del proyecto:  python tools/generar_texturas.py

Genera:
  slime_god.png            textura en color (slime sin teñir), con brillos incluidos
  slime_god_dyed.png       version gris con degradado (oscuro arriba, claro abajo); se multiplica por el tinte
  slime_god_highlight.png  solo los brillos, en blanco con transparencia; se dibuja encima del slime teñido
Si existe blockbench/slime.bbmodel, le actualiza la textura incrustada
para poder seguir editando el modelo en Blockbench.
"""
import base64, io, json, math, os, random
from PIL import Image

OUT = "src/main/resources/assets/slimegod/textures/entity/"
TEX = 64

# (u, v, x0, y0, z0, x1, y1, z1)   -- cubos del cuerpo, en coordenadas de Blockbench (y hacia arriba)
BODY = [
    (1, 45,  3, 0, -3,  4, 4, 3),
    (23, 18, -3, 0, -3,  3, 5, 3),
    (15, 45, -4, 0, -3, -3, 4, 3),
    (29, 10, -2, 6, -1,  2, 7, 1),   # cima
    (25, 13, -3, 5, -2,  3, 6, 2),
    (47, 23,  4, 0, -2,  5, 2, 2),
    (39, 50,  4, 2, -1,  5, 3, 1),
    (29, 49, -5, 0, -2, -4, 2, 2),
    (45, 50, -5, 2, -1, -4, 3, 1),
    (13, 20, -4, 4, -2, -3, 5, 2),
    (3, 20,   3, 4, -2,  4, 5, 2),
]
EYES = [(20, 11), (20, 13)]          # uv de los ojos (cada ojo: 1 x 2 pixeles)
EYE_COLOR = (14, 22, 62, 255)
HEIGHT = 7.0

LIGHT = (-0.45, 0.75, -0.5)           # arriba, a la izquierda y delante
_l = math.sqrt(sum(c * c for c in LIGHT)); LIGHT = tuple(c / _l for c in LIGHT)

STOPS = [(0.00, (77, 229, 233)),      # abajo: cian claro
         (0.35, (79, 200, 240)),
         (0.65, (88, 165, 246)),
         (1.00, (104, 142, 250))]     # arriba: azul periwinkle
WHITE = (238, 250, 255)

def lerp(a, b, t): return a + (b - a) * t
def mix(c1, c2, t): return tuple(lerp(a, b, t) for a, b in zip(c1, c2))
def clamp(v, lo=0.0, hi=1.0): return max(lo, min(hi, v))

def gradient(y):
    t = clamp(y / HEIGHT)
    for (t0, c0), (t1, c1) in zip(STOPS, STOPS[1:]):
        if t <= t1:
            return mix(c0, c1, (t - t0) / (t1 - t0))
    return STOPS[-1][1]

def face_texels(cube):
    """Para cada pixel de cada cara: (px, py, centro 3D, normal, ejes de columna/fila, nombre de cara)."""
    u, v, x0, y0, z0, x1, y1, z1 = cube
    w, h, d = x1 - x0, y1 - y0, z1 - z0
    faces = [
        # nombre, rect(x,y,ancho,alto), normal, eje_col, eje_fila, funcion(c,r)->(x,y,z)
        ("-x",    (u,             v + d, d, h), (-1, 0, 0), (0, 0, -1), (0, -1, 0), lambda c, r: (x0, y1 - r - .5, z1 - c - .5)),
        ("front", (u + d,         v + d, w, h), (0, 0, -1), (1, 0, 0),  (0, -1, 0), lambda c, r: (x0 + c + .5, y1 - r - .5, z0)),
        ("+x",    (u + d + w,     v + d, d, h), (1, 0, 0),  (0, 0, 1),  (0, -1, 0), lambda c, r: (x1, y1 - r - .5, z0 + c + .5)),
        ("back",  (u + 2 * d + w, v + d, w, h), (0, 0, 1),  (-1, 0, 0), (0, -1, 0), lambda c, r: (x1 - c - .5, y1 - r - .5, z1)),
        ("up",    (u + d,         v,     w, d), (0, 1, 0),  (1, 0, 0),  (0, 0, -1), lambda c, r: (x0 + c + .5, y1, z1 - r - .5)),
        ("down",  (u + d + w,     v,     w, d), (0, -1, 0), (1, 0, 0),  (0, 0, 1),  lambda c, r: (x0 + c + .5, y0, z0 + r + .5)),
    ]
    for name, (rx, ry, rw, rh), n, ac, ar, pos in faces:
        for r in range(rh):
            for c in range(rw):
                yield rx + c, ry + r, pos(c, r), n, ac, ar, name

def face_shade(n, name):
    dot = max(0.0, sum(a * b for a, b in zip(n, LIGHT)))
    return 0.80 + 0.30 * dot if name != "down" else 0.72

def specular(idx, pos, name, col):
    """Cantidad de brillo (0..0.9): arriba y a la izquierda."""
    x, y, z = pos
    spec = clamp((y - 3.5) / 3.5) * clamp((0.5 - x) / 3.5)
    spec *= {"up": 0.85, "front": 0.60, "-x": 0.45}.get(name, 0.0)
    if idx == 3 and name == "up" and col <= 1:        # parche blanco en la cima
        spec = 0.85
    return clamp(spec, 0, 0.9)

def texel_color(rng, idx, pos, n, name, col, row):
    base = tuple(c * face_shade(n, name) for c in gradient(pos[1]))
    col_rgb = mix(base, WHITE, specular(idx, pos, name, col))
    j = 1.0 + rng.uniform(-0.02, 0.02)                 # ruido de voxel
    return tuple(int(clamp(c * j, 0, 255)) for c in col_rgb)

# Degradado de luminosidad de la version teñida: 1.0 abajo (claro) -> 0.50 arriba (oscuro)
GRAY_BOTTOM, GRAY_TOP = 1.0, 0.50
def gray_value(rng, n, name, y):
    h = lerp(GRAY_BOTTOM, GRAY_TOP, clamp(y / HEIGHT))
    v = min(1.0, face_shade(n, name) * h) * (1.0 + rng.uniform(-0.02, 0.02))
    return int(clamp(v, 0, 1) * 255)

def build():
    rng = random.Random(11)
    color = Image.new("RGBA", (TEX, TEX), (0, 0, 0, 0))
    gray = Image.new("RGBA", (TEX, TEX), (0, 0, 0, 0))
    glow = Image.new("RGBA", (TEX, TEX), (0, 0, 0, 0))
    cp, gp, hp = color.load(), gray.load(), glow.load()
    painted = {}
    for idx, cube in enumerate(BODY):
        for px, py, pos, n, ac, ar, name in face_texels(cube):
            # columna/fila dentro de la cara para reglas de brillo
            col = int(round(pos[0] - cube[2] - .5)) if name in ("front", "up", "down") else 0
            rgb = texel_color(rng, idx, pos, n, name, col, 0)
            sp = specular(idx, pos, name, col)
            if sp > 0.04:
                hp[px, py] = (255, 255, 255, int(255 * sp * 0.85))
            if (px, py) in painted:
                print("AVISO: pixel repetido", px, py)
            painted[(px, py)] = 1
            cp[px, py] = (*rgb, 255)
            g = gray_value(rng, n, name, pos[1])
            gp[px, py] = (g, g, g, 255)
    for (u, v) in EYES:                                # ojos: tira oscura 2 de ancho
        for dy in range(2):
            for dx in range(2):
                cp[u + dx, v + dy] = EYE_COLOR
                gp[u + dx, v + dy] = EYE_COLOR
    return color, gray, glow

def to_data_url(img):
    b = io.BytesIO(); img.save(b, "PNG")
    return "data:image/png;base64," + base64.b64encode(b.getvalue()).decode()

if __name__ == "__main__":
    color, gray, glow = build()
    os.makedirs(OUT, exist_ok=True)
    color.save(OUT + "slime_god.png")
    gray.save(OUT + "slime_god_dyed.png")
    glow.save(OUT + "slime_god_highlight.png")
    src = "blockbench/slime.bbmodel"
    if os.path.exists(src):
        m = json.load(open(src, encoding="utf-8"))
        url = to_data_url(color)
        m["textures"][0]["source"] = url
        for layer in m["textures"][0].get("layers", []):
            layer["data_url"] = url
        json.dump(m, open(src, "w", encoding="utf-8"), ensure_ascii=False)
    print("texturas generadas")
