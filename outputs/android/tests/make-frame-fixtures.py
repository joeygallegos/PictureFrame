from pathlib import Path
import sys

from PIL import Image, ImageDraw


target = Path(sys.argv[1]) if len(sys.argv) > 1 else Path.cwd() / "frame-fixtures"
target.mkdir(exist_ok=True)
for name, size, rgb, rotation in (
    ("01-red.jpg", (1600, 1000), (214, 37, 54), None),
    ("02-green-rotate.jpg", (1800, 950), (30, 153, 78), 6),
    ("03-blue.jpg", (950, 1400), (25, 86, 205), None),
):
    picture = Image.new("RGB", size, rgb)
    draw = ImageDraw.Draw(picture)
    draw.rectangle((12, 12, size[0] // 5, size[1] // 5), fill="white")
    draw.rectangle((size[0] * 4 // 5, size[1] * 4 // 5, size[0] - 12, size[1] - 12), fill="black")
    options = {}
    if rotation:
        exif = Image.Exif()
        exif[274] = rotation
        options["exif"] = exif
    picture.save(target / name, quality=93, **options)
(target / "04-invalid.jpg").write_bytes(b"This synthetic file is intentionally not an image.\n")
