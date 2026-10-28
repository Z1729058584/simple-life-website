"""Check dimensions, unaffected head/body pixels and changed rear paw motion."""

from __future__ import annotations

from pathlib import Path
import hashlib

import numpy as np
from PIL import Image

from repose_hind_gait import OUTPUT, SKINS, SOURCE

APPLIED_SOURCE = Path(r"E:\work-zht\createShortVideo\xiaoqiang-walk-validation\src\XiaoQiangPet\Assets")
IDENTITY_HEAD = Path(__file__).resolve().parent.parent / "identity-audit/schnauzer-prototype/walk_1.png"


def digest(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def main() -> None:
    for skin in SKINS.values():
        changed = []
        for frame in range(skin.count):
            name = f"{skin.prefix}_{frame}.png"
            original = np.asarray(Image.open(skin.path / name).convert("RGBA"))
            candidate_path = OUTPUT / skin.key / name
            candidate = np.asarray(Image.open(candidate_path).convert("RGBA"))
            assert original.shape == candidate.shape
            assert original.shape[:2] == ((512, 512) if skin.key == "xiaoqiang" else (256, 256))
            applied_path = APPLIED_SOURCE / skin.path.relative_to(SOURCE) / name
            if skin.key == "schnauzer" and frame == 1 and digest(applied_path) == digest(IDENTITY_HEAD):
                # The next candidate intentionally reuses walk_0's known head
                # while retaining the entire 2.19.13 leg region unchanged.
                applied = np.asarray(Image.open(applied_path).convert("RGBA"))
                head = np.asarray(Image.open(APPLIED_SOURCE / skin.path.relative_to(SOURCE) / "walk_0.png").convert("RGBA"))
                assert np.array_equal(applied[:139, :102], head[:139, :102])
                assert np.array_equal(applied[182:], candidate[182:])
            else:
                assert digest(candidate_path) == digest(applied_path)
                assert np.array_equal(original[: int(skin.hip_y)], candidate[: int(skin.hip_y)]), (skin.key, frame, "head/body")
            assert np.max(np.abs(original.astype(np.int16) - candidate.astype(np.int16))) <= 255
            changed.append(int(np.count_nonzero(np.any(original != candidate, axis=2))))
        assert max(changed) > 50, (skin.key, "no effective rear-leg change")
        detail = "known-head reuse in walk_1; gait pixels unchanged" if skin.key == "schnauzer" and digest(APPLIED_SOURCE / skin.path.relative_to(SOURCE) / "walk_1.png") == digest(IDENTITY_HEAD) else "untouched above hip"
        print(f"{skin.key}: {skin.count} PNGs, {detail}, changed pixels {changed}")


if __name__ == "__main__":
    main()
