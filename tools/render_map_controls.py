import colorsys
import math
import random
import sys
from pathlib import Path

from PIL import Image, ImageDraw

TEXEL = 3
SUPER = 8
PAPER = (241, 226, 190)
EDGE = (138, 95, 56)
INK = (42, 26, 16)
RED = (204, 70, 44)


def muted(rgb, saturation=0.3):
    h, s, v = colorsys.rgb_to_hsv(*(c / 255 for c in rgb))
    return tuple(round(c * 255) for c in colorsys.hsv_to_rgb(h, s * saturation, v))


def lerp(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


def wobbly(draw, points, colour, width, rng, scale, jitter=0.25):
    path = []
    for (x0, y0), (x1, y1) in zip(points, points[1:]):
        steps = max(2, int(math.hypot(x1 - x0, y1 - y0) * 2))
        for i in range(steps):
            t = i / steps
            path.append((x0 + (x1 - x0) * t + rng.uniform(-jitter, jitter) * 0.4, y0 + (y1 - y0) * t + rng.uniform(-jitter, jitter)))
    path.append(points[-1])
    for (x0, y0), (x1, y1) in zip(path, path[1:]):
        w = width * rng.uniform(0.85, 1.15)
        draw.line([(x0 * scale, y0 * scale), (x1 * scale, y1 * scale)], fill=colour + (255,), width=max(1, round(w * scale)))
        r = w * scale / 2
        draw.ellipse([(x1 * scale - r, y1 * scale - r), (x1 * scale + r, y1 * scale + r)], fill=colour + (255,))


def card(width, height, seed, paper=PAPER):
    rng = random.Random(seed)
    scale = TEXEL * SUPER
    image = Image.new("RGBA", (width * scale, height * scale), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    inset = 0.6
    draw.rounded_rectangle([(inset * scale, inset * scale), ((width - inset) * scale, (height - inset) * scale)], radius=1.2 * scale, fill=paper + (255,))
    for _ in range(width * height // 6):
        x = rng.uniform(1, width - 1)
        y = rng.uniform(1, height - 1)
        r = rng.uniform(0.2, 0.6) * scale
        draw.ellipse([(x * scale - r, y * scale - r), (x * scale + r, y * scale + r)], fill=lerp(paper, EDGE, rng.uniform(0.04, 0.1)) + (255,))
    corners = [(inset + 0.4, inset + 0.2), (width - inset - 0.3, inset + 0.3), (width - inset - 0.2, height - inset - 0.4), (inset + 0.3, height - inset - 0.3), (inset + 0.4, inset + 0.2)]
    wobbly(draw, corners, EDGE, 0.42, rng, scale, 0.18)
    return image, draw, rng, scale


def finish(image, width, height, out):
    image.resize((width * TEXEL, height * TEXEL), Image.LANCZOS).save(out)


def slider(out, width, height, inset):
    image, draw, rng, scale = card(width, height, 7)
    y = height / 2
    left = inset
    right = width - inset
    steps = int((right - left) * 3)
    for i in range(steps):
        t0 = i / steps
        t1 = (i + 1) / steps
        x0 = left + (right - left) * t0
        x1 = left + (right - left) * t1
        y0 = y + math.sin(t0 * 7.0 + 1.3) * 0.22 + rng.uniform(-0.06, 0.06)
        y1 = y + math.sin(t1 * 7.0 + 1.3) * 0.22
        w = (0.55 + 0.25 * math.sin(t0 * 4.0)) * scale
        draw.line([(x0 * scale, y0 * scale), (x1 * scale, y1 * scale)], fill=lerp(INK, muted(RED, 0.6), t0) + (255,), width=round(w))
    wobbly(draw, [(left - 0.1, y - 1.6), (left + 0.15, y + 1.5)], INK, 0.5, rng, scale, 0.1)
    wobbly(draw, [(right + 0.1, y - 1.6), (right - 0.1, y + 1.5)], muted(RED, 0.6), 0.5, rng, scale, 0.1)
    finish(image, width, height, out)


def button(out, width, height, paper=PAPER):
    image, draw, rng, scale = card(width, height, 11, paper)
    finish(image, width, height, out)


def blank(width, height):
    scale = TEXEL * SUPER
    image = Image.new("RGBA", (round(width * scale), round(height * scale)), (0, 0, 0, 0))
    return image, ImageDraw.Draw(image), scale


def save(image, width, height, out):
    image.resize((round(width * TEXEL), round(height * TEXEL)), Image.LANCZOS).save(out)


def pin_outline(cx, top, radius, height):
    points = []
    for i in range(0, 41):
        a = math.radians(-215 + 250 * i / 40)
        points.append((cx + math.cos(a) * radius, top + radius + math.sin(a) * radius))
    return [(cx, top + height)] + points + [(cx, top + height)]


def pins(folder):
    width, height = 7, 9
    rng = random.Random(3)
    image, draw, scale = blank(width, height)
    shape = pin_outline(3.5, 0.6, 2.9, 8.2)
    draw.polygon([(x * scale, y * scale) for x, y in shape], fill=(236, 236, 236, 255))
    draw.polygon([(x * scale, y * scale) for x, y in pin_outline(4.1, 1.2, 1.9, 6.6)][len(shape) // 2:], fill=(196, 196, 196, 255))
    save(image, width, height, folder / "waypoint_fill.png")
    image, draw, scale = blank(width, height)
    wobbly(draw, shape, INK, 0.55, rng, scale, 0.08)
    r = 0.95 * scale
    cx, cy = 3.5 * scale, 3.5 * scale
    draw.ellipse([(cx - r, cy - r), (cx + r, cy + r)], fill=PAPER + (255,), outline=INK + (255,), width=round(0.35 * scale))
    save(image, width, height, folder / "waypoint_outline.png")


def small_icons(folder):
    rng = random.Random(5)
    image, draw, scale = blank(9, 7)
    wobbly(draw, pin_outline(2.2, 0.7, 1.6, 5.4), INK, 0.45, rng, scale, 0.05)
    for i, y in enumerate((1.6, 3.5, 5.4)):
        wobbly(draw, [(4.6, y), (8.3 - i * 0.6, y + 0.1)], INK, 0.45, rng, scale, 0.08)
    save(image, 9, 7, folder / "waypoint_list.png")
    for name, closed in (("eye_open", False), ("eye_closed", True)):
        image, draw, scale = blank(7, 5)
        upper = [(0.6 + 5.8 * t, 2.5 - math.sin(math.pi * t) * 1.8) for t in [i / 12 for i in range(13)]]
        lower = [(0.6 + 5.8 * t, 2.5 + math.sin(math.pi * t) * (0.3 if closed else 1.6)) for t in [i / 12 for i in range(13)]]
        if closed:
            wobbly(draw, lower, INK, 0.5, rng, scale, 0.04)
            for x in (1.8, 3.5, 5.2):
                wobbly(draw, [(x, 3.0), (x - 0.3 * (3.5 - x), 4.4)], INK, 0.4, rng, scale, 0.02)
        else:
            wobbly(draw, upper, INK, 0.5, rng, scale, 0.04)
            wobbly(draw, lower, INK, 0.5, rng, scale, 0.04)
            r = 1.0 * scale
            draw.ellipse([(3.5 * scale - r, 2.5 * scale - r), (3.5 * scale + r, 2.5 * scale + r)], fill=INK + (255,))
        save(image, 7, 5, folder / (name + ".png"))
    image, draw, scale = blank(6, 7)
    wobbly(draw, [(0.6, 1.6), (5.4, 1.5)], INK, 0.5, rng, scale, 0.04)
    wobbly(draw, [(2.2, 1.4), (2.4, 0.6), (3.6, 0.6), (3.8, 1.4)], INK, 0.4, rng, scale, 0.03)
    wobbly(draw, [(1.2, 1.9), (1.6, 6.4), (4.4, 6.4), (4.8, 1.9)], INK, 0.45, rng, scale, 0.05)
    for x in (2.4, 3.0, 3.6):
        wobbly(draw, [(x, 2.6), (x, 5.6)], INK, 0.3, rng, scale, 0.03)
    save(image, 6, 7, folder / "remove.png")
    image, draw, scale = blank(7, 7)
    blob = [(3.5 + math.cos(a) * (2.7 + rng.uniform(-0.25, 0.25)), 3.5 + math.sin(a) * (2.7 + rng.uniform(-0.25, 0.25))) for a in [math.tau * i / 14 for i in range(14)]]
    draw.polygon([(x * scale, y * scale) for x, y in blob], fill=(236, 236, 236, 255))
    save(image, 7, 7, folder / "swatch_fill.png")
    image, draw, scale = blank(7, 7)
    wobbly(draw, blob + [blob[0]], INK, 0.4, rng, scale, 0.04)
    save(image, 7, 7, folder / "swatch_outline.png")
    image, draw, scale = blank(9, 9)
    ring = [(4.5 + math.cos(a) * 3.9, 4.5 + math.sin(a) * 3.9) for a in [math.tau * i / 20 for i in range(21)]]
    wobbly(draw, ring, INK, 0.55, rng, scale, 0.06)
    save(image, 9, 9, folder / "swatch_selected.png")


def main():
    folder = Path(sys.argv[1]) / "textures/gui/atlas"
    slider(folder / "colour_slider.png", 40, 12, 5)
    button(folder / "list_button.png", 12, 12)
    button(folder / "list_button_hovered.png", 12, 12, lerp(PAPER, EDGE, 0.18))
    button(folder / "waypoint_card.png", 100, 42)
    button(folder / "waypoint_list_card.png", 110, 96)
    pins(folder)
    small_icons(folder)


if __name__ == "__main__":
    main()
