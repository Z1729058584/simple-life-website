"""Compare opaque-pixel palettes across shipped walking and eating poses.

This is an outlier check, not proof that images depict the same individual.
"""

from pathlib import Path
import numpy as np
from PIL import Image, ImageFilter

ASSETS = Path(r"E:\work-zht\createShortVideo\xiaoqiang-walk-validation\src\XiaoQiangPet\Assets")
SPRITES = ASSETS / "Sprites"
SNOW = ASSETS / "Skins" / "Schnauzer"


def palette(path: Path) -> np.ndarray:
    rgba = np.asarray(Image.open(path).convert("RGBA"))
    rgb = rgba[:, :, :3][rgba[:, :, 3] >= 192]
    # Trim only the most saturated accessory pixels (food bowls and pupils).
    spread = rgb.max(axis=1).astype(np.int16) - rgb.min(axis=1).astype(np.int16)
    rgb = rgb[spread < 90]
    bins = (rgb // 32).astype(np.int32)
    index = bins[:, 0] * 64 + bins[:, 1] * 8 + bins[:, 2]
    counts = np.bincount(index, minlength=512).astype(np.float64)
    return counts / counts.sum()


def similarity(first: np.ndarray, second: np.ndarray) -> float:
    return float(np.sqrt(first * second).sum())


def score(group: str, walks: list[Path], other: list[Path], controls: list[Path]) -> None:
    walk_p = [palette(path) for path in walks]
    other_p = [palette(path) for path in other]
    controls_p = [palette(path) for path in controls]
    print(group)
    reference_image = Image.open(walks[0]).convert("RGBA")
    reference = np.asarray(reference_image)
    reference_blur = np.asarray(reference_image.filter(ImageFilter.GaussianBlur(2)).convert("RGB"), dtype=np.int16)
    top = int(reference.shape[0] * 0.54)
    for path in walks[1:]:
        frame_image = Image.open(path).convert("RGBA")
        frame = np.asarray(frame_image)
        visible = (reference[:top, :, 3] >= 16) | (frame[:top, :, 3] >= 16)
        frame_blur = np.asarray(frame_image.filter(ImageFilter.GaussianBlur(2)).convert("RGB"), dtype=np.int16)
        difference = np.abs(reference_blur[:top] - frame_blur[:top]).mean(axis=2) / 255
        print(f"  {path.stem}: upper-body blurred-color-error={difference[visible].mean():.3f}")
    for path, value in zip(walks, walk_p):
        peers = [similarity(value, peer) for peer in walk_p if peer is not value]
        baseline = max(similarity(value, other_value) for other_value in controls_p)
        print(f"  {path.stem}: walk-peer-min={min(peers):.3f}; control-max={baseline:.3f}")
    for path, value in zip(other, other_p):
        in_group = [similarity(value, peer) for peer in walk_p]
        controls_group = [similarity(value, peer) for peer in controls_p]
        print(f"  {path.stem}: own-walk-range={min(in_group):.3f}..{max(in_group):.3f}; control-max={max(controls_group):.3f}")


score(
    "Adult original",
    [SPRITES / "HighDpi" / f"walk_v11_{i}.png" for i in range(8)],
    [SPRITES / "eat_0.png", SPRITES / "idle_0.png"],
    [ASSETS / "Skins" / "OrangeLonghair" / "walk_0.png", ASSETS / "Skins" / "Ragdoll" / "walk_0.png", SNOW / "walk_0.png"],
)
score(
    "Schnauzer",
    [SNOW / f"walk_{i}.png" for i in range(4)],
    [SNOW / "eat_0.png", SNOW / "eat_bowl_0.png", SNOW / "idle_0.png"],
    [SPRITES / "HighDpi" / "walk_v11_0.png", ASSETS / "Skins" / "OrangeLonghair" / "walk_0.png", ASSETS / "Skins" / "Ragdoll" / "walk_0.png"],
)
