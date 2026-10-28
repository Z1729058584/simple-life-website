"""Stage a reversible same-source head consistency prototype for walk_1.

Both input PNGs are existing frames of the same Schnauzer skin. This never
modifies the desktop source or the installed application.
"""

from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter


ROOT = Path(r"E:\work-zht\createShortVideo\xiaoqiang-walk-validation\src\XiaoQiangPet\Assets\Skins\Schnauzer")
OUT = Path(__file__).resolve().parent / "schnauzer-prototype"


def main() -> None:
    OUT.mkdir(exist_ok=True)
    base = Image.open(ROOT / "walk_0.png").convert("RGBA")
    target = Image.open(ROOT / "walk_1.png").convert("RGBA")
    assert base.size == target.size == (256, 256)

    # The source head overlaps the target's neck, but excludes all feet.
    mask = Image.new("L", base.size)
    draw = ImageDraw.Draw(mask)
    draw.polygon([(0, 0), (119, 0), (119, 107), (113, 139), (93, 166),
                  (71, 181), (0, 181)], fill=255)
    mask = mask.filter(ImageFilter.GaussianBlur(3))
    # Erase the taller target head completely; feather only the neck/body seam.
    ImageDraw.Draw(mask).rectangle((0, 0, 101, 138), fill=255)
    mask.paste(0, (0, 182, 256, 256))
    candidate = Image.composite(base, target, mask)
    candidate.save(OUT / "walk_1.png")

    canvas = Image.new("RGBA", (768, 256), (239, 243, 246, 255))
    for index, frame in enumerate((base, target, candidate)):
        canvas.alpha_composite(frame, (index * 256, 0))
    canvas.save(OUT / "comparison.png")


if __name__ == "__main__":
    main()
