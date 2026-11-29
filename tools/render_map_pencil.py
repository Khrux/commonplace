import colorsys
import math
import sys
from pathlib import Path

from PIL import Image, ImageDraw

TEXEL = 3
SUPER = 8
SATURATION = 0.3
OUTLINE = (42, 26, 16)
ANGLE = math.radians(54)
LENGTH = 13.0
WIDTH = 3.6
PAD = 1.0


def muted(rgb):
    h, s, v = colorsys.rgb_to_hsv(*(c / 255 for c in rgb))
    return tuple(round(c * 255) for c in colorsys.hsv_to_rgb(h, s * SATURATION, v))


def pencil(out):
    scale = TEXEL * SUPER
    along = (math.cos(ANGLE), -math.sin(ANGLE))
    across = (math.sin(ANGLE), math.cos(ANGLE))
    width = LENGTH * math.cos(ANGLE) + WIDTH * math.sin(ANGLE) + PAD * 2
    height = LENGTH * math.sin(ANGLE) + WIDTH * math.cos(ANGLE) + PAD * 2
    size = (math.ceil(width), math.ceil(height))
    tip = (PAD + WIDTH / 2 * math.sin(ANGLE), size[1] - PAD - 0.2)
    image = Image.new("RGBA", (size[0] * scale, size[1] * scale), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)

    def point(u, v):
        return ((tip[0] + along[0] * u + across[0] * v) * scale, (tip[1] + along[1] * u + across[1] * v) * scale)

    def shape(points, colour, grow=0.0):
        draw.polygon([point(u, v * (1 + grow) + (grow if v > 0 else -grow if v < 0 else 0)) for u, v in points], fill=colour + (255,))

    half = WIDTH / 2
    body = [(4.0, -half), (LENGTH, -half), (LENGTH, half), (4.0, half), (0.0, 0.0)]
    draw.polygon([point(u - (0.45 if u == 0 else 0), v + (0.45 if v > 0 else -0.45 if v < 0 else 0)) for u, v in body] , fill=OUTLINE + (255,))
    draw.polygon([point(LENGTH + 0.45, -half - 0.45), point(LENGTH + 0.45, half + 0.45), point(LENGTH - 1, half + 0.45), point(LENGTH - 1, -half - 0.45)], fill=OUTLINE + (255,))
    shape([(4.0, -half), (LENGTH, -half), (LENGTH, half), (4.0, half)], muted((204, 70, 44)))
    shape([(4.0, -half), (LENGTH, -half), (LENGTH, -half / 3), (4.0, -half / 3)], muted((236, 122, 86)))
    shape([(4.0, half / 3), (LENGTH, half / 3), (LENGTH, half), (4.0, half)], muted((150, 44, 28)))
    shape([(1.4, -half * 0.35), (4.0, -half), (4.0, half), (1.4, half * 0.35)], muted((238, 204, 160)))
    shape([(0.0, 0.0), (1.4, -half * 0.35), (1.4, half * 0.35)], muted((214, 74, 46)))
    image = image.resize((size[0] * TEXEL, size[1] * TEXEL), Image.LANCZOS)
    image.save(out)
    print("pencil", size, "tip", tip)


def icon(out, ink):
    scale = TEXEL * SUPER
    size = (9, 7)
    image = Image.new("RGBA", (size[0] * scale, size[1] * scale), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    s = scale
    if ink:
        draw.polygon([(0.5 * s, 6 * s), (3.5 * s, 1.5 * s), (5 * s, 3 * s), (6.2 * s, 2.2 * s), (8.5 * s, 6 * s)], fill=(214, 190, 150, 255), outline=OUTLINE + (255,), width=s // 3)
        for i in range(6):
            x = (3.6 + i * 0.7) * s
            draw.line([(x, 2.4 * s + i * 0.55 * s), (x - 0.9 * s, 5.6 * s)], fill=OUTLINE + (255,), width=s // 4)
    else:
        draw.polygon([(0.5 * s, 6 * s), (3 * s, 1 * s), (5.5 * s, 6 * s)], fill=(170, 150, 120, 255), outline=OUTLINE + (255,), width=s // 3)
        draw.ellipse([(5.2 * s, 2 * s), (8.4 * s, 5 * s)], fill=(120, 140, 90, 255), outline=OUTLINE + (255,), width=s // 3)
        draw.line([(6.8 * s, 5 * s), (6.8 * s, 6.4 * s)], fill=OUTLINE + (255,), width=s // 3)
    image.resize((size[0] * TEXEL, size[1] * TEXEL), Image.LANCZOS).save(out)


def main():
    folder = Path(sys.argv[1]) / "textures/gui/atlas"
    folder.mkdir(parents=True, exist_ok=True)
    pencil(folder / "colour_pencil.png")
    icon(folder / "style_ink.png", True)
    icon(folder / "style_antique_atlas.png", False)


if __name__ == "__main__":
    main()
