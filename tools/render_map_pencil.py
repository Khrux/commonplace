import sys
from pathlib import Path

from PIL import Image

PALETTE = {
    "o": (42, 26, 16),
    "R": (236, 122, 86),
    "r": (204, 70, 44),
    "D": (150, 44, 28),
    "w": (238, 204, 160),
    "W": (196, 154, 108),
    "t": (214, 74, 46),
}

PENCIL = [
    ".ooooo.",
    "oRrtrDo",
    "oRrrrDo",
    "oRrrrDo",
    "oRrrrDo",
    "oRrrrDo",
    "oRrrrDo",
    "oRrrrDo",
    "oRrrrDo",
    "oRrrrDo",
    "oRrrrDo",
    "oRrrrDo",
    "oRrrrDo",
    "oRrrrDo",
    "oWwwwWo",
    ".oWwWo.",
    ".oWwWo.",
    "..owo..",
    "..oto..",
    "...t...",
]


def main():
    assets = Path(sys.argv[1])
    image = Image.new("RGBA", (len(PENCIL[0]), len(PENCIL)), (0, 0, 0, 0))
    for y, row in enumerate(PENCIL):
        for x, key in enumerate(row):
            if key != ".":
                image.putpixel((x, y), PALETTE[key] + (255,))
    out = assets / "textures/gui/atlas/colour_pencil.png"
    out.parent.mkdir(parents=True, exist_ok=True)
    image.save(out)


if __name__ == "__main__":
    main()
