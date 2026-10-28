"""Add focused Doberman asset and growth checks to local isolated smoke test."""

from pathlib import Path
import shutil


root = Path(r"E:\work-zht\createShortVideo\xiaoqiang-walk-validation")
source = root / "tests/PetRuntimeSmoke/Program.cs"
backup = Path(__file__).resolve().parent / "source-backup-21914/tests/PetRuntimeSmoke/Program.cs"
needle = '''            Check(PetSkinService.Get(PetSkinService.OrangeLonghairSkinId).Name == "橘绒长毛猫",
                "orange skin has an independent public name");'''
insertion = '''            Check(PetSkinService.IsDog(PetSkinService.DobermanSkinId) &&
                DesktopAccess.CanUse(PetSkinService.DobermanSkinId),
                "Doberman is a usable dog skin without cat sounds");
            foreach (var stage in new[] { GrowthStage.Kitten, GrowthStage.Junior, GrowthStage.Adult })
            {
                var grownDog = PetSkinService.WithGrowth(
                    PetSkinService.Get(PetSkinService.DobermanSkinId), new PetGrowth { Stage = stage });
                var dogFrames = PetSpriteLoader.Load(grownDog);
                Check(grownDog.Age == stage && dogFrames.Images.Count == 9 &&
                    grownDog.Animations[PetState.Walking].Length == 4,
                    $"Doberman {stage} loads all walk, food, sleep and greeting resources");
                Check(grownDog.ResourceBasePath.EndsWith(stage switch
                {
                    GrowthStage.Kitten => "Puppy", GrowthStage.Junior => "Junior", _ => "Adult"
                }, StringComparison.Ordinal), $"Doberman {stage} retains its growth artwork");
            }
'''
text = source.read_text(encoding="utf-8")
if text.count(needle) != 1:
    raise RuntimeError("Unexpected smoke test source; no edit made")
backup.parent.mkdir(parents=True, exist_ok=True)
shutil.copy2(source, backup)
source.write_text(text.replace(needle, needle + "\n" + insertion), encoding="utf-8", newline="")
print("Focused Doberman smoke checks added; test source backed up")
