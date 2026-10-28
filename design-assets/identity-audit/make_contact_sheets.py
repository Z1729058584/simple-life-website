"""Make read-only comparison sheets for the two reported pet skins."""

from pathlib import Path
from PIL import Image, ImageDraw, ImageOps

ASSETS = Path(r"E:\work-zht\createShortVideo\xiaoqiang-walk-validation\src\XiaoQiangPet\Assets")
HERE = Path(__file__).parent


def sheet(name: str, groups: list[tuple[str, list[Path]]]) -> None:
    tile = 230
    margin = 20
    label_h = 34
    columns = 8
    row_h = tile + label_h + 20
    canvas = Image.new("RGB", (columns * tile + margin * 2, len(groups) * row_h + 25), "#eef1f4")
    draw = ImageDraw.Draw(canvas)
    for row, (title, paths) in enumerate(groups):
        y = row * row_h + 25
        draw.text((margin, y - 17), title, fill="#162b37")
        for col, path in enumerate(paths):
            if not path.is_file():
                raise FileNotFoundError(path)
            image = Image.open(path).convert("RGBA")
            image = ImageOps.contain(image, (tile - 14, tile - 14), Image.Resampling.LANCZOS)
            x = margin + col * tile + (tile - image.width) // 2
            image_y = y + (tile - image.height) // 2
            canvas.paste(image, (x, image_y), image)
            draw.text((margin + col * tile + 8, y + tile + 2), path.stem, fill="#20323b")
    target = HERE / f"{name}-identity-contact.png"
    canvas.save(target)
    print(target)


sprites = ASSETS / "Sprites"
schnauzer = ASSETS / "Skins" / "Schnauzer"
sheet(
    "adult-original",
    [
        ("Adult original: current walking frames", [sprites / "HighDpi" / f"walk_v11_{i}.png" for i in range(8)]),
        ("Adult original: idle, eating and adjacent states", [sprites / f"{state}.png" for state in ("idle_0", "eat_0", "groom_0", "pet_0", "drag_0", "sleep_0")]),
    ],
)
sheet(
    "schnauzer",
    [
        ("Schnauzer: walking frames", [schnauzer / f"walk_{i}.png" for i in range(4)]),
        ("Schnauzer: idle, eating, bowl base, greeting", [schnauzer / f"{state}.png" for state in ("idle_0", "eat_0", "eat_bowl_0", "hello_0")]),
    ],
)


def face_sheet(name: str, entries: list[tuple[str, Path, tuple[int, int, int, int]]]) -> None:
    width = 250
    height = 310
    result = Image.new("RGB", (width * len(entries), height), "#eef1f4")
    draw = ImageDraw.Draw(result)
    for i, (label, path, crop) in enumerate(entries):
        face = Image.open(path).convert("RGBA").crop(crop)
        face = ImageOps.contain(face, (width - 16, height - 34), Image.Resampling.LANCZOS)
        x = i * width + (width - face.width) // 2
        y = (height - 34 - face.height) // 2
        result.paste(face, (x, y), face)
        draw.text((i * width + 10, height - 25), label, fill="#20323b")
    target = HERE / f"{name}-face-detail.png"
    result.save(target)
    print(target)


face_sheet(
    "adult-original",
    [(f"walk_{i}", sprites / "HighDpi" / f"walk_v11_{i}.png", (0, 125, 195, 320)) for i in range(8)]
    + [("eat_0", sprites / "eat_0.png", (30, 125, 180, 250)), ("idle_0", sprites / "idle_0.png", (45, 40, 190, 175))],
)
face_sheet(
    "schnauzer",
    [(f"walk_{i}", schnauzer / f"walk_{i}.png", (0, 53, 112, 157)) for i in range(4)]
    + [("eat_0", schnauzer / "eat_0.png", (0, 115, 126, 228)),
       ("eat_bowl_0", schnauzer / "eat_bowl_0.png", (0, 115, 126, 228)),
       ("idle_0", schnauzer / "idle_0.png", (58, 34, 188, 171))],
)
