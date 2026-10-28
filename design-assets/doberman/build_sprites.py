"""Extract one Doberman individual per frame from the reviewed concept sheets.

This writes only to this repository's `sprites/` directory. It does not edit
the desktop source, installation, account data, or public download.
"""

from __future__ import annotations

from collections import deque
from pathlib import Path

import numpy as np
from PIL import Image, ImageFilter


ROOT = Path(__file__).resolve().parent
SOURCES = ROOT / "sources"
STAGES = {
    "Puppy": ("puppy-turnaround-walk-concept.png", "puppy-actions.png", 190, 172),
    "Junior": ("adolescent-turnaround-walk-concept.png", "junior-actions.png", 210, 189),
    "Adult": ("adult-turnaround-walk-concept.png", "adult-actions.png", 230, 207),
}
DIRECTIONS = ("front", "left_front", "left", "left_back", "back", "right_back", "right", "right_front")
ACTIONS = ("idle_0", "eat_0", "sleep_0", "hello_0")


def connected_parts(image: Image.Image, y0: int, y1: int) -> list[tuple[int, tuple[int, int, int, int], Image.Image]]:
    alpha = np.asarray(image.convert("RGBA"), dtype=np.uint8)[y0:y1, :, 3]
    foreground = np.ascontiguousarray(alpha > 150)
    height, width = foreground.shape
    seen = np.zeros_like(foreground)
    result = []
    for start_y in range(height):
        for start_x in range(width):
            if not foreground[start_y, start_x] or seen[start_y, start_x]:
                continue
            queue = deque([(start_y, start_x)])
            seen[start_y, start_x] = True
            pixels = []
            xmin = xmax = start_x
            ymin = ymax = start_y
            while queue:
                y, x = queue.popleft()
                pixels.append((y, x))
                xmin, xmax = min(xmin, x), max(xmax, x)
                ymin, ymax = min(ymin, y), max(ymax, y)
                for ny, nx in ((y-1,x), (y+1,x), (y,x-1), (y,x+1)):
                    if 0 <= ny < height and 0 <= nx < width and foreground[ny, nx] and not seen[ny, nx]:
                        seen[ny, nx] = True
                        queue.append((ny, nx))
            if len(pixels) < 2000:
                continue
            # Pad the component by four pixels to retain feathered alpha edges.
            x0, x1 = max(0, xmin-5), min(width, xmax+6)
            top, bottom = max(0, ymin-5), min(height, ymax+6)
            mask = np.zeros((bottom-top, x1-x0), np.uint8)
            for y, x in pixels:
                mask[y-top, x-x0] = 255
            mask_image = Image.fromarray(mask, "L").filter(ImageFilter.MaxFilter(9))
            box = (x0, top+y0, x1, bottom+y0)
            result.append((len(pixels), box, mask_image))
    return sorted(result, key=lambda item: item[1][0])


def render_part(source: Image.Image, part: tuple[int, tuple[int,int,int,int], Image.Image],
                max_width: int, max_height: int) -> Image.Image:
    _, box, mask = part
    crop = source.crop(box).convert("RGBA")
    rgba = np.array(crop)
    rgba[:, :, 3] = (rgba[:, :, 3].astype(np.uint16) * np.array(mask).astype(np.uint16) // 255).astype(np.uint8)
    rgba[rgba[:, :, 3] == 0, :3] = 0
    crop = Image.fromarray(rgba, "RGBA")
    scale = min(max_width / crop.width, max_height / crop.height)
    size = (max(1, round(crop.width*scale)), max(1, round(crop.height*scale)))
    crop = crop.resize(size, Image.Resampling.LANCZOS)
    canvas = Image.new("RGBA", (256,256))
    canvas.alpha_composite(crop, ((256-size[0])//2, 244-size[1]))
    return canvas


def build() -> None:
    for stage, (turn_name, action_name, max_width, max_height) in STAGES.items():
        out = ROOT / "sprites" / stage
        out.mkdir(parents=True, exist_ok=True)
        turn = Image.open(ROOT / turn_name).convert("RGBA")
        groups = [connected_parts(turn, y0, y1) for y0, y1 in ((0,360),(360,735),(735,1024))]
        if [len(group) for group in groups] != [4,4,4]:
            raise RuntimeError(f"{stage}: expected four dogs in each turnaround row, got {[len(g) for g in groups]}")
        for index, part in enumerate(groups[0] + groups[1]):
            render_part(turn, part, max_width, max_height).save(out / f"direction_{DIRECTIONS[index]}.png")
        for index, part in enumerate(groups[2]):
            render_part(turn, part, max_width, max_height).save(out / f"walk_{index}.png")

        actions = Image.open(SOURCES / action_name).convert("RGBA")
        parts = connected_parts(actions, 0, actions.height)
        if len(parts) != 4:
            raise RuntimeError(f"{stage}: expected four action figures, got {len(parts)}")
        # Sort by vertical center into top and bottom rows, then by X.
        top = sorted(sorted(parts, key=lambda p: (p[1][1]+p[1][3])/2)[:2], key=lambda p:p[1][0])
        bottom = sorted(sorted(parts, key=lambda p: (p[1][1]+p[1][3])/2)[2:], key=lambda p:p[1][0])
        for name, part in zip(ACTIONS, top+bottom):
            render_part(actions, part, max_width, max_height).save(out / f"{name}.png")

        # The action-sheet frontal pose preserves the distinctive chest mark
        # more clearly than the initial turnaround front concept.
        Image.open(out / "direction_front.png").save(out / "direction_front_concept.png")
        Image.open(out / "idle_0.png").save(out / "direction_front.png")

        # Review the full 16-frame identity/pose matrix before using any sprite.
        names = [f"direction_{d}.png" for d in DIRECTIONS] + [f"walk_{i}.png" for i in range(4)] + [f"{a}.png" for a in ACTIONS]
        sheet = Image.new("RGBA", (256*4,256*4), (236,241,243,255))
        for index, name in enumerate(names):
            sheet.alpha_composite(Image.open(out/name).convert("RGBA"), ((index%4)*256,(index//4)*256))
        sheet.save(out/"contact.png")
        print(f"{stage}: {len(names)} sprites at {out}")


if __name__ == "__main__":
    build()
