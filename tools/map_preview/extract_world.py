"""Read a world's region files and write the surface survey the map renderer uses.

usage: extract_world.py <region dir> <out.bin> <minX> <minZ> <width> <depth>

out.bin: big-endian int minX, minZ, width, depth, then per column (z-major) an int packed like
MapColumn: canopy colour << 23 | ground colour << 17 | (ground y - MIN_Y) << 8 | extra << 4 | material (colours are
vanilla MapColor ids, guessed from block names here), extra = water depth on water, else canopy height above ground (0 = no tree).
"""
import re
import struct
import sys
import zlib

MIN_Y = -64
HEIGHT = 384
MATERIALS = ["none", "grass", "sand", "snow", "stone", "water", "ice", "lava", "leaves", "crops", "path", "built", "dirt", "gravel"]
M = {name: i for i, name in enumerate(MATERIALS)}

PLANT = re.compile(r"(short_grass|tall_grass|short_dry_grass|tall_dry_grass|fern|large_fern|dead_bush|flower|dandelion|poppy|orchid|allium|azure_bluet|tulip|daisy|cornflower|lily_of_the_valley|sunflower|lilac|rose_bush|peony|sapling|mushroom|sweet_berry|torch|bush|leaf_litter|wildflowers|firefly|cactus|pitcher|seagrass|kelp|lily_pad|vine|sugar_cane|snow$|carpet|button|pressure_plate|rail|sign|banner|lantern|bamboo$|azalea$|dripleaf|glow_lichen|moss_carpet|pink_petals|cocoa|hanging_roots|hanging_moss|eyeblossom)")

TREE = re.compile(r"(_leaves|_log|_wood|(?<!melon)(?<!pumpkin)_stem|mangrove_roots|mushroom_block|creaking_heart)$")


DYES = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"]


def map_color(name):
    n = name.removeprefix("minecraft:")
    for i, dye in enumerate(DYES):
        if n.startswith(dye + "_") and not (dye in ("gray", "blue") and n.startswith("light_")):
            if "terracotta" in n:
                return 36 + i
            return 8 if dye == "white" else 15 + i - 1
    table = [
        ("cherry_leaves", 20), ("pale_oak_leaves", 22), ("azalea", 7), ("_leaves", 7), ("pale_moss", 22),
        ("grass_block", 1), ("moss", 7), ("red_sand", 15), ("sand", 2), ("water", 12), ("ice", 5), ("snow", 8),
        ("powder_snow", 8), ("lava", 4), ("deepslate", 59), ("podzol", 34), ("mycelium", 24), ("mud", 45),
        ("clay", 9), ("dirt", 10), ("farmland", 10), ("terracotta", 37), ("spruce", 34), ("birch", 2),
        ("dark_oak", 26), ("jungle", 10), ("acacia", 15), ("mangrove", 28), ("cherry", 36), ("pale_oak", 3),
        ("bamboo", 18), ("crimson", 53), ("warped", 56), ("_log", 13), ("_planks", 13), ("_wood", 13),
        ("wheat", 7), ("carrots", 7), ("potatoes", 7), ("beetroots", 7), ("hay", 18), ("_wool", 3),
        ("calcite", 36), ("tuff", 43), ("granite", 10), ("diorite", 14), ("netherrack", 35), ("quartz", 14),
    ]
    for key, color in table:
        if key in n:
            return color
    return 11


def classify(name):
    n = name.removeprefix("minecraft:")
    if n in ("water", "bubble_column"):
        return M["water"]
    if "ice" in n:
        return M["ice"]
    if n == "lava" or n == "magma_block":
        return M["lava"]
    if n.endswith("leaves"):
        return M["leaves"]
    if n in ("snow_block", "powder_snow"):
        return M["snow"]
    if n in ("grass_block", "moss_block", "pale_moss_block"):
        return M["grass"]
    if n in ("sand", "red_sand", "sandstone", "red_sandstone", "suspicious_sand"):
        return M["sand"]
    if n in ("farmland", "wheat", "carrots", "potatoes", "beetroots", "melon", "pumpkin", "melon_stem", "pumpkin_stem", "attached_melon_stem", "attached_pumpkin_stem"):
        return M["crops"]
    if n in ("dirt_path",):
        return M["path"]
    if n in ("dirt", "coarse_dirt", "podzol", "mud", "rooted_dirt", "mycelium", "clay", "muddy_mangrove_roots"):
        return M["dirt"]
    if n in ("gravel", "suspicious_gravel"):
        return M["gravel"]
    if n in ("stone", "granite", "diorite", "andesite", "deepslate", "tuff", "calcite", "dripstone_block", "terracotta", "obsidian", "basalt", "blackstone", "bedrock", "mossy_cobblestone") or n.endswith("_terracotta") or n.endswith("_ore"):
        return M["stone"]
    if n.endswith("_log") or n.endswith("_wood") or n.endswith("_stem") or n == "mangrove_roots":
        return M["leaves"]
    return M["built"]


def nbt(data):
    pos = 0

    def read(fmt):
        nonlocal pos
        v = struct.unpack_from(fmt, data, pos)
        pos += struct.calcsize(fmt)
        return v[0]

    def string():
        nonlocal pos
        n = read(">H")
        s = data[pos:pos + n].decode("utf-8", "replace")
        pos += n
        return s

    def payload(t):
        nonlocal pos
        if t == 1: return read(">b")
        if t == 2: return read(">h")
        if t == 3: return read(">i")
        if t == 4: return read(">q")
        if t == 5: return read(">f")
        if t == 6: return read(">d")
        if t == 7:
            n = read(">i"); v = data[pos:pos + n]; pos += n; return v
        if t == 8: return string()
        if t == 9:
            et = read(">b"); n = read(">i"); return [payload(et) for _ in range(n)]
        if t == 10:
            out = {}
            while True:
                tt = read(">b")
                if tt == 0: return out
                k = string(); out[k] = payload(tt)
        if t == 11:
            n = read(">i"); v = struct.unpack_from(">%di" % n, data, pos); pos += 4 * n; return v
        if t == 12:
            n = read(">i"); v = struct.unpack_from(">%dq" % n, data, pos); pos += 8 * n; return v
        raise ValueError(t)

    t = read(">b"); string()
    return payload(t)


def chunks(path):
    with open(path, "rb") as f:
        raw = f.read()
    for i in range(1024):
        off = int.from_bytes(raw[i * 4:i * 4 + 3], "big")
        if off == 0:
            continue
        o = off * 4096
        n = int.from_bytes(raw[o:o + 4], "big")
        comp = raw[o + 4]
        body = raw[o + 5:o + 4 + n]
        if comp == 2:
            yield nbt(zlib.decompress(body))
        elif comp == 1:
            import gzip
            yield nbt(gzip.decompress(body))


def unpack(longs, bits, count):
    per = 64 // bits
    mask = (1 << bits) - 1
    out = []
    for v in longs:
        v &= (1 << 64) - 1
        for j in range(per):
            out.append((v >> (j * bits)) & mask)
            if len(out) == count:
                return out
    return out + [0] * (count - len(out))


def column_blocks(chunk):
    sections = {}
    for s in chunk.get("sections", []):
        bs = s.get("block_states")
        if not bs:
            continue
        pal = [p if isinstance(p, str) else p.get("id") or p.get("Name") or p.get("") for p in bs["palette"]]
        if len(pal) == 1:
            sections[s["Y"]] = (pal, None)
        else:
            bits = max(4, (len(pal) - 1).bit_length())
            sections[s["Y"]] = (pal, unpack(bs["data"], bits, 4096))
    return sections


def block(sections, x, y, z):
    s = sections.get(y >> 4)
    if s is None:
        return "minecraft:air"
    pal, idx = s
    if idx is None:
        return pal[0]
    return pal[idx[((y & 15) << 8) | (z << 4) | x]]


def main():
    region, out, min_x, min_z, width, depth = sys.argv[1], sys.argv[2], *map(int, sys.argv[3:7])
    grid = [0] * (width * depth)
    bits = (HEIGHT).bit_length()
    rx0, rz0 = min_x >> 9, min_z >> 9
    rx1, rz1 = (min_x + width - 1) >> 9, (min_z + depth - 1) >> 9
    for rx in range(rx0, rx1 + 1):
        for rz in range(rz0, rz1 + 1):
            try:
                it = list(chunks(f"{region}/r.{rx}.{rz}.mca"))
            except FileNotFoundError:
                continue
            for c in it:
                cx, cz = c["xPos"], c["zPos"]
                if c.get("Status") != "minecraft:full":
                    continue
                if cx * 16 + 15 < min_x or cx * 16 >= min_x + width or cz * 16 + 15 < min_z or cz * 16 >= min_z + depth:
                    continue
                hm = c.get("Heightmaps", {})
                surface = unpack(hm["WORLD_SURFACE"], bits, 256)
                floor = unpack(hm["OCEAN_FLOOR"], bits, 256)
                secs = column_blocks(c)
                for lz in range(16):
                    for lx in range(16):
                        wx, wz = cx * 16 + lx, cz * 16 + lz
                        if not (min_x <= wx < min_x + width and min_z <= wz < min_z + depth):
                            continue
                        if surface[lz * 16 + lx] == 0:
                            continue
                        y = surface[lz * 16 + lx] + MIN_Y - 1
                        name = block(secs, lx, y, lz)
                        canopy_top = None
                        canopy_color = 0
                        trunk = False
                        while y > MIN_Y and (name.endswith("air") or PLANT.search(name) or TREE.search(name)):
                            if canopy_top is None and TREE.search(name):
                                canopy_top = y
                                canopy_color = map_color(name)
                            if canopy_top is not None and not trunk and re.search(r"(_log|_wood|_stem)$", name):
                                trunk = True
                                canopy_color = map_color(name)
                            y -= 1
                            name = block(secs, lx, y, lz)
                        if y <= MIN_Y:
                            continue
                        mat = classify(name)
                        extra = 0
                        if mat == M["water"]:
                            extra = max(0, min(15, y - (floor[lz * 16 + lx] + MIN_Y - 1)))
                        elif canopy_top is not None:
                            extra = max(1, min(15, canopy_top - y))
                        if mat in (M["grass"], M["dirt"], M["stone"], M["gravel"]) and "snow" in block(secs, lx, y + 1, lz):
                            mat = M["snow"]
                        grid[(wz - min_z) * width + (wx - min_x)] = (canopy_color << 23) | (map_color(name) << 17) | ((y - MIN_Y) << 8) | (extra << 4) | mat
    with open(out, "wb") as f:
        f.write(struct.pack(">4i", min_x, min_z, width, depth))
        f.write(struct.pack(">%di" % len(grid), *grid))


if __name__ == "__main__":
    main()
