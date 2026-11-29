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


def main():
    folder = Path(sys.argv[1]) / "textures/gui/atlas"
    slider(folder / "colour_slider.png", 40, 9, 5)
    button(folder / "style_button.png", 11, 9)
    button(folder / "style_button_hovered.png", 11, 9, lerp(PAPER, EDGE, 0.18))


if __name__ == "__main__":
    main()
