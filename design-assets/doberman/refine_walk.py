"""Keep each Doberman identity/upper body fixed while alternating rear paws."""

from __future__ import annotations

import sys
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent
sys.path.insert(0, str(ROOT.parent / "hind-gait-fix"))
from repose_hind_gait import Skin, repose  # noqa: E402


def main() -> None:
    for stage, amplitude in (("Puppy", 9), ("Junior", 11), ("Adult", 13)):
        out = ROOT / "sprites" / stage
        original = [Image.open(out / f"walk_{i}.png").convert("RGBA") for i in range(4)]
        skin = Skin(stage, out, "walk", 4, (164, 220), 174, 239, 18, amplitude)
        repaired = [repose(frame, skin, index) for index, frame in enumerate(original)]
        for index, (before, after) in enumerate(zip(original, repaired)):
            a, b = np.asarray(before), np.asarray(after)
            assert np.array_equal(a[:174], b[:174]), (stage, index, "identity pixels changed")
            assert np.any(a[190:] != b[190:]), (stage, index, "rear paws did not move")
            after.save(out / f"walk_{index}.png")
        sheet = Image.new("RGBA", (1024,512), (236,241,243,255))
        for i in range(4):
            sheet.alpha_composite(original[i], (i*256,0))
            sheet.alpha_composite(repaired[i], (i*256,256))
        sheet.save(out / "walk-comparison.png")
        repaired[0].save(out / "walk-preview.gif", save_all=True,
                         append_images=repaired[1:], duration=150, loop=0, disposal=2)
        names = [f"direction_{direction}.png" for direction in
                 ("front", "left_front", "left", "left_back", "back", "right_back", "right", "right_front")]
        names += [f"walk_{index}.png" for index in range(4)]
        names += ["idle_0.png", "eat_0.png", "sleep_0.png", "hello_0.png"]
        contact = Image.new("RGBA", (1024, 1024), (236, 241, 243, 255))
        for index, name in enumerate(names):
            contact.alpha_composite(Image.open(out / name).convert("RGBA"),
                                    ((index % 4) * 256, (index // 4) * 256))
        contact.save(out / "contact.png")
        print(f"{stage}: 4 rear-paw frames checked")


if __name__ == "__main__":
    main()
