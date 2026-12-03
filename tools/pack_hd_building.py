"""Write view-cullable, guttered PNG tiles at three native sampling levels."""
import sys
from pathlib import Path
from PIL import Image
from paint_frontages import paint_hd


def pack(root, building, light, width, height):
    image = Image.frombytes("RGBA", (width, height), sys.stdin.buffer.read())
    paint_hd(image, building, light == "sunset")
    tile_size, gutter = 384, 2
    for factor in (1, 2, 6):
        level = image if factor == 1 else image.resize(
            (width // factor, height // factor), Image.Resampling.LANCZOS)
        directory = root / building / light / str(factor)
        directory.mkdir(parents=True, exist_ok=True)
        for top in range(0, level.height, tile_size):
            for left in range(0, level.width, tile_size):
                right = min(left + tile_size, level.width)
                bottom = min(top + tile_size, level.height)
                tile = level.crop((left-gutter, top-gutter, right+gutter, bottom+gutter))
                # Store even empty cells, so a missing packaged tile is an actionable error.
                tile.save(directory / f"{left//tile_size}-{top//tile_size}.png", compress_level=3)


if __name__ == "__main__":
    path, group, scheme, w, h = sys.argv[1:]
    pack(Path(path), group, scheme, int(w), int(h))
