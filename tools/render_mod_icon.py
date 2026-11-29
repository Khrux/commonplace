import sys
from pathlib import Path

from PIL import Image, ImageDraw

PAPER = (243, 222, 183, 255)
RING = (64, 35, 19, 255)
RING_RADIUS = 0.44
RING_WIDTH = 0.02
SOURCE = Path(__file__).with_name("mod_icon_source.png")
BOOK_WIDTH = 0.64


def cut_out():
    image = Image.open(SOURCE).convert("RGBA")
    for corner in ((0, 0), (image.width - 1, 0), (0, image.height - 1), (image.width - 1, image.height - 1)):
        ImageDraw.floodfill(image, corner, (0, 0, 0, 0), thresh=60)
    return image.crop(image.getbbox())


def render(size, book):
    scale = 4
    big = size * scale
    canvas = Image.new("RGBA", (big, big), PAPER)
    outer = big * (0.5 - RING_RADIUS)
    ImageDraw.Draw(canvas).ellipse([outer, outer, big - 1 - outer, big - 1 - outer], outline=RING, width=round(big * RING_WIDTH))
    width = round(big * BOOK_WIDTH)
    height = round(book.height * width / book.width)
    art = book.resize((width, height), Image.NEAREST)
    canvas.alpha_composite(art, ((big - width) // 2, (big - height) // 2))
    return canvas.resize((size, size), Image.LANCZOS)


def main():
    book = cut_out()
    render(128, book).save(Path(sys.argv[1]) / "src/main/resources/assets/commonplace/icon.png")
    if len(sys.argv) > 2:
        render(512, book).save(Path(sys.argv[2]))


if __name__ == "__main__":
    main()
