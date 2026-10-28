"""Apply reviewed Schnauzer and Doberman assets to the local desktop source.

Backs up every modified source file first. Never touches installed software or
user data. Run only after reviewing the staged 256x256 sprites.
"""

from __future__ import annotations

from pathlib import Path
import shutil
import sys


ROOT = Path(__file__).resolve().parent
SOURCE = Path(r"E:\work-zht\createShortVideo\xiaoqiang-walk-validation\src\XiaoQiangPet")
BACKUP = ROOT / "source-backup-21914"
SCRIPTS = [
    "XiaoQiangPet.csproj",
    "Services/PetSkinService.cs",
    "Services/SoundService.cs",
    "MainWindow.Growth.cs",
    "MainWindow.xaml.cs",
    "SettingsWindow.xaml.cs",
    "StoryWindow.Companionship.cs",
    "StoryWindow.PersonalHome.cs",
]


def replace_once(value: str, old: str, new: str, label: str) -> str:
    count = value.count(old)
    if count != 1:
        raise RuntimeError(f"{label}: expected one source location; found {count}")
    return value.replace(old, new)


def main() -> None:
    if (SOURCE / "Assets/Skins/Doberman").exists():
        raise RuntimeError("Doberman source directory already exists; inspect before reapplying")
    replacements = {}
    for name in SCRIPTS:
        raw = (SOURCE / name).read_bytes()
        text = raw.decode("utf-8")
        replacements[name] = (raw, text)

    def edit(name: str, old: str, new: str) -> None:
        raw, text = replacements[name]
        replacements[name] = (raw, replace_once(text, old, new, name))

    edit("XiaoQiangPet.csproj", "<Version>2.19.12</Version>", "<Version>2.19.14</Version>")

    edit("Services/PetSkinService.cs",
         "        if (skin.Id != DefaultSkinId || growth.Stage == GrowthStage.Adult) return skin;",
         """        if (skin.Id == DobermanSkinId)
        {
            var stage = growth.Stage switch
            {
                GrowthStage.Kitten => "Puppy", GrowthStage.Junior => "Junior", _ => "Adult"
            };
            return skin with { Age = growth.Stage, ResourceBasePath = "Assets/Skins/Doberman/" + stage };
        }
        if (skin.Id != DefaultSkinId || growth.Stage == GrowthStage.Adult) return skin;""")
    edit("Services/PetSkinService.cs",
         '    public const string SchnauzerSkinId = "schnauzer";',
         '''    public const string SchnauzerSkinId = "schnauzer";
    public const string DobermanSkinId = "doberman";
    public static bool IsDog(string? skinId) =>
        string.Equals(skinId, SchnauzerSkinId, StringComparison.Ordinal) ||
        string.Equals(skinId, DobermanSkinId, StringComparison.Ordinal);''')
    edit("Services/PetSkinService.cs",
         "    public static IReadOnlyList<PetSkinDefinition> All { get; } = [DefaultSkin, BlueWhiteFemaleSkin, RagdollSkin, OrangeLonghairSkin, SchnauzerSkin];",
         '''    private static readonly PetSkinDefinition DobermanSkin = new(
        DobermanSkinId, "杜宾犬", "同一只黑棕杜宾犬，从幼犬到成年陪你成长。",
        "Assets/Skins/Doberman/Adult",
        new Dictionary<PetState, string[]>
        {
            [PetState.Idle] = ["idle_0"],
            [PetState.Walking] = Frames("walk", 4),
            [PetState.Following] = Frames("walk", 4),
            [PetState.Petted] = ["hello_0"],
            [PetState.Dragged] = ["hello_0"],
            [PetState.Landing] = ["idle_0"],
            [PetState.Eating] = ["eat_0"],
            [PetState.Grooming] = ["idle_0"],
            [PetState.Sleeping] = ["sleep_0"],
            [PetState.Watching] = ["direction_front"],
            [PetState.SeekingAttention] = ["hello_0"],
            [PetState.Playing] = ["hello_0", "walk_0", "walk_2", "hello_0"],
            [PetState.Stretching] = ["walk_0"],
            [PetState.Singing] = ["hello_0"]
        },
        new Dictionary<PetState, double> { [PetState.Sleeping] = 1, [PetState.Playing] = 5 },
        [], 0.11, true);

    public static IReadOnlyList<PetSkinDefinition> All { get; } = [DefaultSkin, BlueWhiteFemaleSkin, RagdollSkin, OrangeLonghairSkin, SchnauzerSkin, DobermanSkin];''')

    edit("MainWindow.Growth.cs",
         "            if (_settings.SkinId == PetSkinService.DefaultSkinId && _skin.Age != current.Stage && _state == PetState.Idle)",
         "            if ((_settings.SkinId == PetSkinService.DefaultSkinId || _settings.SkinId == PetSkinService.DobermanSkinId) && _skin.Age != current.Stage && _state == PetState.Idle)")
    edit("MainWindow.xaml.cs",
         "        if (_skin.Id == PetSkinService.SchnauzerSkinId)\r\n        {\r\n            _sound.StopLooping();",
         "        if (PetSkinService.IsDog(_skin.Id))\r\n        {\r\n            _sound.StopLooping();")
    edit("MainWindow.xaml.cs",
         "        if (_skin.Id != PetSkinService.SchnauzerSkinId) _sound.Play(SoundCue.Purr);",
         "        if (!PetSkinService.IsDog(_skin.Id)) _sound.Play(SoundCue.Purr);")
    edit("SettingsWindow.xaml.cs",
         "        var isDog = skin.Id == PetSkinService.SchnauzerSkinId;",
         "        var isDog = PetSkinService.IsDog(skin.Id);")
    edit("Services/SoundService.cs",
         "        if (cue == SoundCue.Purr && _skinId() == PetSkinService.SchnauzerSkinId)\n        {",
         "        if (cue == SoundCue.Purr && PetSkinService.IsDog(_skinId()))\n        {")
    edit("Services/SoundService.cs",
         "        if (cue == SoundCue.Purr && _skinId() == PetSkinService.SchnauzerSkinId) return false;",
         "        if (cue == SoundCue.Purr && PetSkinService.IsDog(_skinId())) return false;")
    edit("Services/SoundService.cs",
         "        if (_skinId() != PetSkinService.SchnauzerSkinId) return cue;",
         "        if (!PetSkinService.IsDog(_skinId())) return cue;")
    edit("StoryWindow.Companionship.cs",
         "if (_skin.Id!=PetSkinService.SchnauzerSkinId) _sound?.Play(SoundCue.Purr);",
         "if (!PetSkinService.IsDog(_skin.Id)) _sound?.Play(SoundCue.Purr);")
    edit("StoryWindow.Companionship.cs",
         "SpeakBriefly(_skin.Id==PetSkinService.SchnauzerSkinId ?",
         "SpeakBriefly(PetSkinService.IsDog(_skin.Id) ?")
    edit("StoryWindow.PersonalHome.cs",
         "if (action == HomeCareAction.Pet && _skin.Id != PetSkinService.SchnauzerSkinId) _sound?.Play(SoundCue.Purr);",
         "if (action == HomeCareAction.Pet && !PetSkinService.IsDog(_skin.Id)) _sound?.Play(SoundCue.Purr);")

    if "--check" in sys.argv:
        print("All source anchors matched; files and sprites were not modified")
        return

    # All assertions above must pass before any write. Preserve byte-for-byte
    # backups and original line endings outside changed snippets.
    BACKUP.mkdir(exist_ok=False)
    for name, (raw, _) in replacements.items():
        dest = BACKUP / name
        dest.parent.mkdir(parents=True, exist_ok=True)
        dest.write_bytes(raw)
    original_walk = SOURCE / "Assets/Skins/Schnauzer/walk_1.png"
    target_backup = BACKUP / "Assets/Skins/Schnauzer/walk_1.png"
    target_backup.parent.mkdir(parents=True, exist_ok=True)
    shutil.copy2(original_walk, target_backup)

    for name, (raw, text) in replacements.items():
        # String replacements preserve the existing mixed line endings.
        (SOURCE / name).write_bytes(text.encode("utf-8"))
    shutil.copy2(ROOT.parent / "identity-audit/schnauzer-prototype/walk_1.png", original_walk)
    for stage in STAGES:
        source_stage = ROOT / "sprites" / stage
        target_stage = SOURCE / "Assets/Skins/Doberman" / stage
        target_stage.mkdir(parents=True, exist_ok=False)
        for file in source_stage.glob("*.png"):
            if file.name in {"contact.png", "walk-comparison.png", "direction_front_concept.png"}:
                continue
            shutil.copy2(file, target_stage / file.name)
    print("Applied source-only 2.19.14 candidate; original files in", BACKUP)


STAGES = ("Puppy", "Junior", "Adult")

if __name__ == "__main__":
    main()
