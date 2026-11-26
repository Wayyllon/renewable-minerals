#!/usr/bin/env python3
"""Generates the original placeholder textures for the Geocycler (stdlib only, deterministic).

Run from the repository root:  python3 tools/generate_textures.py
"""
import os
import random
import struct
import zlib

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "common", "src", "main", "resources", "assets", "renewable_minerals")


def write_png(path, pixels):
    h = len(pixels)
    w = len(pixels[0])
    raw = b"".join(b"\x00" + b"".join(struct.pack("BBBB", *p) for p in row) for row in pixels)

    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b"")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(png)


def noisy(base, rng, amount=10):
    d = rng.randint(-amount, amount)
    return tuple(max(0, min(255, c + d)) for c in base) + (255,)


def stone_base(rng, base=(126, 126, 130)):
    return [[noisy(base, rng) for _ in range(16)] for _ in range(16)]


def frame(px, color=(70, 70, 76)):
    for i in range(16):
        for (x, y) in ((i, 0), (i, 15), (0, i), (15, i)):
            px[y][x] = color + (255,)


def side(rng):
    px = stone_base(rng)
    frame(px)
    for y in (5, 10):  # iron bands
        for x in range(1, 15):
            px[y][x] = noisy((196, 196, 200), rng, 6)
    for (x, y) in ((3, 5), (12, 5), (3, 10), (12, 10)):  # rivets
        px[y][x] = (90, 90, 96, 255)
    return px


def top(rng):
    px = stone_base(rng, (150, 150, 152))
    frame(px)
    cx, cy = 7.5, 7.5
    for y in range(16):
        for x in range(16):
            r = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
            if 3.0 <= r <= 5.6:
                px[y][x] = noisy((112, 98, 84), rng, 8)  # grind wheel
            elif r < 1.6:
                px[y][x] = (60, 60, 64, 255)  # axle
    return px


def front(rng, lit):
    px = side(rng)
    for y in range(3, 13):
        for x in range(3, 13):
            if lit:
                glow = 255 - abs(y - 9) * 18
                px[y][x] = noisy((glow, max(0, glow - 110), 20), rng, 12)
            else:
                px[y][x] = noisy((38, 36, 36), rng, 5)
    for i in range(3, 13):  # grate bars
        for x in (5, 8, 11):
            px[i][x] = (88, 88, 94, 255)
    for x in range(3, 13):
        px[3][x] = (60, 60, 66, 255)
        px[12][x] = (60, 60, 66, 255)
    return px


def scale(px, factor):
    return [[px[y // factor][x // factor] for x in range(16 * factor)] for y in range(16 * factor)]


def main():
    tex = os.path.join(ROOT, "textures", "block")
    write_png(os.path.join(tex, "geocycler_side.png"), side(random.Random(1)))
    write_png(os.path.join(tex, "geocycler_top.png"), top(random.Random(2)))
    write_png(os.path.join(tex, "geocycler_front.png"), front(random.Random(3), False))
    write_png(os.path.join(tex, "geocycler_front_on.png"), front(random.Random(3), True))
    write_png(os.path.join(ROOT, "icon.png"), scale(front(random.Random(3), True), 8))


if __name__ == "__main__":
    main()
