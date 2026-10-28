"""Stage reversible hind-leg gait candidates from the original pet PNG frames.

This script never changes the desktop-pet source assets. Review the generated
contact sheets and GIFs before copying any candidate into a client build.
"""

from __future__ import annotations

import argparse
import math
from dataclasses import dataclass
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw


SOURCE = Path(__file__).resolve().parent / "originals"
OUTPUT = Path(__file__).resolve().parent / "candidates"


@dataclass(frozen=True)
class Skin:
    key: str
    path: Path
    prefix: str
    count: int
    paws: tuple[float, float]
    hip_y: float
    foot_y: float
    sigma: float
    amplitude: float


SKINS = {
    "orange": Skin("orange", SOURCE / "Skins/OrangeLonghair", "walk", 8, (151, 211), 177, 235, 20, 13),
    "bluewhite": Skin("bluewhite", SOURCE / "Skins/BlueWhiteFemale", "walk", 8, (150, 211), 178, 236, 20, 13),
    "ragdoll": Skin("ragdoll", SOURCE / "Skins/Ragdoll", "walk", 8, (50, 104), 178, 236, 19, 12),
    "schnauzer": Skin("schnauzer", SOURCE / "Skins/Schnauzer", "walk", 4, (163, 216), 182, 238, 19, 13),
    "kitten": Skin("kitten", SOURCE / "Skins/Growth/Kitten", "walk", 4, (145, 178), 178, 217, 13, 9),
    "junior": Skin("junior", SOURCE / "Skins/Growth/Junior", "walk", 4, (138, 184), 178, 220, 14, 9),
    "xiaoqiang": Skin("xiaoqiang", SOURCE / "Sprites/HighDpi", "walk_v11", 8, (282, 430), 352, 486, 42, 27),
}


def smoothstep(t: np.ndarray) -> np.ndarray:
    t = np.clip(t, 0, 1)
    return t * t * (3 - 2 * t)


def repose(image: Image.Image, skin: Skin, frame: int) -> Image.Image:
    src = np.asarray(image.convert("RGBA"), dtype=np.float32) / 255.0
    height, width, _ = src.shape
    x = np.arange(width, dtype=np.float32)[None, :]
    y = np.arange(height, dtype=np.float32)[:, None]
    vertical = smoothstep((y - skin.hip_y) / (skin.foot_y - skin.hip_y))
    first = np.exp(-0.5 * ((x - skin.paws[0]) / skin.sigma) ** 2)
    second = np.exp(-0.5 * ((x - skin.paws[1]) / skin.sigma) ** 2)
    phase = math.cos(2 * math.pi * frame / skin.count + 0.32)
    displacement = skin.amplitude * phase * vertical * (first - second)
    sample_x = np.clip(x - displacement, 0, width - 1)
    low = np.floor(sample_x).astype(np.int32)
    high = np.minimum(low + 1, width - 1)
    blend = (sample_x - low)[..., None]
    rows = np.arange(height)[:, None]
    # Interpolate premultiplied colors to avoid colored halos at transparent edges.
    premult = src.copy()
    premult[:, :, :3] *= premult[:, :, 3:4]
    sampled = premult[rows, low] * (1 - blend) + premult[rows, high] * blend
    alpha = sampled[:, :, 3:4]
    colors = np.divide(sampled[:, :, :3], alpha, out=np.zeros_like(sampled[:, :, :3]), where=alpha > 1e-5)
    result = np.concatenate((colors, alpha), axis=2)
    result = np.where(np.abs(displacement)[..., None] > 1e-4, result, src)
    return Image.fromarray(np.clip(result * 255 + 0.5, 0, 255).astype(np.uint8), "RGBA")


def build(skin: Skin) -> None:
    out = OUTPUT / skin.key
    out.mkdir(parents=True, exist_ok=True)
    originals: list[Image.Image] = []
    repaired: list[Image.Image] = []
    for frame in range(skin.count):
        original = Image.open(skin.path / f"{skin.prefix}_{frame}.png").convert("RGBA")
        candidate = repose(original, skin, frame)
        originals.append(original)
        repaired.append(candidate)
        candidate.save(out / f"{skin.prefix}_{frame}.png")
    size = originals[0].size[0]
    sheet = Image.new("RGBA", (size * skin.count, size * 2), (247, 247, 247, 255))
    for index, (original, candidate) in enumerate(zip(originals, repaired)):
        sheet.alpha_composite(original, (index * size, 0))
        sheet.alpha_composite(candidate, (index * size, size))
    sheet.save(out / "comparison.png")
    repaired[0].save(out / "walk-preview.gif", save_all=True, append_images=repaired[1:], duration=125, loop=0, disposal=2)


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("skins", nargs="*", choices=sorted(SKINS))
    args = parser.parse_args()
    for name in args.skins or SKINS:
        build(SKINS[name])
        print(f"staged {name}: {SKINS[name].count} frames")


if __name__ == "__main__":
    main()
