import math
import sys
from pathlib import Path

from PIL import Image

PALE = (232, 206, 160)
DARK = (58, 36, 24)
BOOK = [
    "..######.......................######..",
    ".############.............############.",
    ".################.....################.",
    ".##################.##################.",
    ".#.################.################.#.",
    ".#.################.#..#######...###.#.",
    ".#.################.##..#####.....##.#.",
    ".#.################.###.#####.....##.#.",
    ".#.################.###..#####...###.#.",
    ".#.#########....###.####.######.####.#.",
    ".#.#.......#....###.####..#####.####.#.",
    ".#.#.......#.#..###.#####.##########.#.",
    ".#.#.......#......#.#####..###.#.###.#.",
    ".#.#.......#......#.######.####.####.#.",
    ".#.#............###.######..##.#.###.#.",
    ".#.##..#..##..#..##.#######.########.#.",
    ".#.##..#..##..#..##.#######..#######.#.",
    ".#.################.################.#.",
    ".#.################.################.#.",
    ".#.################.################.#.",
    ".##################.##################.",
    ".#.#...............................#.#.",
    ".#####################################.",
    "................#.....#................",
    "................#######................",
]


def render(size, cell, ring_radius, ring_width):
    image = Image.new("RGB", (size, size), DARK)
    pixels = image.load()
    centre = size / 2
    for y in range(size):
        for x in range(size):
            distance = math.hypot(x + 0.5 - centre, y + 0.5 - centre)
            if ring_radius - ring_width <= distance <= ring_radius:
                pixels[x, y] = PALE
    width = len(BOOK[0]) * cell
    height = len(BOOK) * cell
    left = (size - width) // 2
    top = (size - height) // 2
    for row, line in enumerate(BOOK):
        for column, key in enumerate(line):
            if key == "#":
                for dy in range(cell):
                    for dx in range(cell):
                        pixels[left + column * cell + dx, top + row * cell + dy] = PALE
    return image


def main():
    root = Path(sys.argv[1])
    render(128, 2, 62, 3).save(root / "src/main/resources/assets/commonplace/icon.png")
    if len(sys.argv) > 2:
        render(512, 8, 248, 12).save(Path(sys.argv[2]))


if __name__ == "__main__":
    main()
