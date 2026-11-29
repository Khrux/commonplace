import sys
from pathlib import Path

from PIL import Image, ImageDraw

COLOURS = {"D": (70, 42, 24, 255), "M": (166, 116, 74, 255), "P": (238, 220, 182, 255)}
ART = [
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    ".......DDDDDDDD..................................DDDDDDDD.......",
    "......DMMMMMMMM..................................MMMMMMMMD......",
    "......DPPDDDDDDD................................DDDDDDDPPD......",
    "......DPMDPPPPPPDDDDD......................DDDDDPPPPPPDMPD......",
    "......DMMDPPPPPPPPPPPDDDDD............DDDDDPPPPPPPPPPPDMMD......",
    "......DMMDPPPPPPPPPPPPPPPPDDD......DDDPPPPPPPPDDDDDPPPDMMD......",
    "......DMMDPPPPPPPPPPPPPPPPPPPDDDDDDPPPPPMPPPPDMMMMMDPPDMMD......",
    "......DMMDPPPPPPPPPPPPPPPPPPPPMDDMPPPPPPPPPPDMPPMMMMDPDMMD......",
    "......DMMDPPPPPPPPPPPPPPPPPPPPMDDMPPDDDDDDPPDMPMMMMMDPDMMD......",
    "......DMMDPPPPPPPPPPPPDDDDDDDDMDDMPDMMMMMMDPDMMMMMMMDPDMMD......",
    "......DMMDPPPPPPPPPPPPDPPPPPPDMDDMPPDDDMMMDPPDMMMMMDPPDMMD......",
    "......DMMDPPPDDDDDDDDDDPPPPPPDMDDMPPPPDMMDPPPPDDMDDPPPDMMD......",
    "......DMMDPPDMMMMMMMMMDPDPPDPDMDDMPPPDMMDPPPPPPDMDPMPPDMMD......",
    "......DMMDPDMMMMMMMMMMDPDPPDPDMDDMPPDMMMDPPPPPPDDDPPPPDMMD......",
    "......DMMDPDMMPMMMMMMMDPPPPPPDMDDMPPDMMDDPPPPPPPPPDDPPDMMD......",
    "......DMMDPDMMMMMMMMMMDPMMMMPDMDDMPPDMMMMDPPPPPPDDMMDPDMMD......",
    "......DMMDPDMMMMMMMMMMDPDMMDPDMDDMPPPDDMMMDDDDDDMMMDPPDMMD......",
    "......DMMDPDMMMMMMMMMMDPMMMMPDMDDMPPPPPDMMMMMMMMMDDPPPDMMD......",
    "......DMMDPDMMMMMMMMMMDPPPPPPDMDDMPPPPPPDDMMDDDDDPPPPPDMMD......",
    "......DMMDPPDMMMMMMMMMDDDDDDDDMDDMPMPPPDDMMMDPPPPPPPPPDMMD......",
    "......DMMDPPDMMDDDDMMDDDMMDMMDMDDMPPPPDMMMMDPPPPPPPPPPDMMD......",
    "......DMMDPPDMMDPPDMMDPDMMDMMDMDDMPPPDMMMDDPPPPDPPPDPPDMMD......",
    "......DMMDPPDDDDPPDDDDPDDDDDDDMDDMPPPDMMDPPPPPPPDPDPPPDMMD......",
    "......DMMDPPPPPPPPPPPPPPPPPPPPMDDMPPPDMMMDPPPPPPPDPPPPDMMD......",
    "......DMMDPPPMPMPPPPPPPPPMPMPPMDDMPPPPDMMMDPPMPPDPDPPPDMMD......",
    "......DMMDPPPPPPPPPPPPPPPPPPPPMDDMPPPPPDMMMDPPPDPPPDPPDMMD......",
    "......DMMDPPPPPPPPPPPPPPPPPPPPMDDMPPMMPPDMMDPPPPPPPPMPDMMD......",
    "......DMMDMMMMMMMMMMMMMMMMMMMMMDDMMMMMMMMMMMMMMMMMMMMMDMMD......",
    "......DMMDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDMMD......",
    "......DPMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMPD......",
    "......DPPMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMMPPD......",
    "......DMMDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDMMD......",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
    "................................................................",
]


def render(size):
    cell = size // len(ART)
    disc = Image.new("RGBA", (size * 4, size * 4), (0, 0, 0, 0))
    ImageDraw.Draw(disc).ellipse([0, 0, size * 4 - 1, size * 4 - 1], fill=COLOURS["D"])
    image = disc.resize((size, size), Image.LANCZOS)
    pixels = image.load()
    for y, row in enumerate(ART):
        for x, key in enumerate(row):
            if key in COLOURS:
                for dy in range(cell):
                    for dx in range(cell):
                        pixels[x * cell + dx, y * cell + dy] = COLOURS[key]
    return image


def main():
    render(128).save(Path(sys.argv[1]) / "src/main/resources/assets/commonplace/icon.png")
    if len(sys.argv) > 2:
        render(512).save(Path(sys.argv[2]))


if __name__ == "__main__":
    main()
