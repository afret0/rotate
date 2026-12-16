import math
import os

from PIL import Image

GRID = 22
SCALE = 57
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

FRAME = '#4DB6AC'
INNER = '#0C1410'
CREAM = '#F2EFE6'
WHITE = '#FFFFFF'
YELLOW = '#FCEB1D'
ORANGE = '#F88700'

SHINE = {(4, 0), (2, 1), (1, 2), (0, 4)}
ACCENT_YELLOW = {(19, 1), (20, 2), (18, 2), (17, 3), (18, 3), (16, 4), (17, 4)}
ACCENT_ORANGE = {(20, 0), (21, 1), (21, 2), (19, 3), (18, 4), (15, 4), (16, 5), (17, 5)}


def hex_rgb(h):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def shade(h, f=0.55):
    r, g, b, _ = hex_rgb(h)
    return (int(r * f), int(g * f), int(b * f), 255)


def in_rs(x, y, x0, y0, size, r):
    x -= x0
    y -= y0
    if x < 0 or y < 0 or x > size or y > size:
        return False
    if x < r and y < r:
        return math.hypot(x - r, y - r) <= r
    if x > size - r and y < r:
        return math.hypot(x - (size - r), y - r) <= r
    if x < r and y > size - r:
        return math.hypot(x - r, y - (size - r)) <= r
    if x > size - r and y > size - r:
        return math.hypot(x - (size - r), y - (size - r)) <= r
    return True


def in_poly(px, py, pts):
    inside = False
    j = len(pts) - 1
    for i in range(len(pts)):
        xi, yi = pts[i]
        xj, yj = pts[j]
        if (yi > py) != (yj > py) and px < (xj - xi) * (py - yi) / (yj - yi) + xi:
            inside = not inside
        j = i
    return inside


def rot_rect(cx, cy, hw, hh, deg):
    a = math.radians(deg)
    pts = []
    for sx, sy in ((-hw, -hh), (hw, -hh), (hw, hh), (-hw, hh)):
        pts.append((cx + sx * math.cos(a) - sy * math.sin(a),
                    cy + sx * math.sin(a) + sy * math.cos(a)))
    return pts


def glyph(x, y):
    cx, cy = 11.0, 11.5
    if in_poly(x, y, rot_rect(cx, cy, 3.4, 4.8, 45)):
        if in_poly(x, y, rot_rect(cx, cy, 1.8, 3.2, 45)):
            return 'screen'
        if in_poly(x, y, rot_rect(cx, cy, 2.6, 4.0, 45)):
            return 'cream'
        return 'white'
    return None


def draw():
    img = Image.new('RGBA', (GRID, GRID))
    frame = hex_rgb(FRAME)
    inner = hex_rgb(INNER)
    fshade = shade(FRAME)
    palette = {'cream': hex_rgb(CREAM), 'white': hex_rgb(WHITE),
               'screen': shade(FRAME, 0.45)}
    for gy in range(GRID):
        for gx in range(GRID):
            x, y = gx + 0.5, gy + 0.5
            color = inner
            if in_rs(x, y, 0, 0, GRID, 4.5):
                if not in_rs(x, y, 2, 2, 18, 3.0):
                    color = frame if not in_rs(x, y, 1, 1, 20, 3.8) else fshade
                else:
                    g = glyph(x, y)
                    if g is not None:
                        color = palette[g]
            cell = (gx, gy)
            if cell in SHINE:
                color = hex_rgb(WHITE)
            elif cell in ACCENT_YELLOW:
                color = hex_rgb(YELLOW)
            elif cell in ACCENT_ORANGE:
                color = hex_rgb(ORANGE)
            img.putpixel((gx, gy), color)
    return img.resize((GRID * SCALE, GRID * SCALE), Image.NEAREST)


if __name__ == '__main__':
    out = os.path.join(ROOT, 'assets', 'logo_source.png')
    draw().save(out)
    print('saved', out)