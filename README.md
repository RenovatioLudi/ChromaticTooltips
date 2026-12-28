# Chromatic Tooltips

[![CurseForge downloads](https://cf.way2muchnoise.eu/1899399.svg)](https://www.curseforge.com/minecraft/mc-mods/chromatictooltips-modern)

A port of GTNH's ChromaticTooltips to Minecraft 1.20.1 (Forge, Fabric) and 1.21.1, 26.1.2, 26.2, 26.3 and 26.4
(NeoForge, Fabric). It redraws item and fluid tooltips, and resource packs can restyle them. It is a client mod, so
servers don't need it.

## Using it

- Damage, armor, durability, food values and burn time are shown as numbers next to icons. Enchantments get icons.
- Hold Shift for stack amounts and attribute names, and Ctrl for item tags.
- With F3+H on, tooltips also show the item's number and id.
- Z turns to the next page of a long tooltip. Change it, or bind "previous page", under Controls > Chromatic Tooltips.
- Settings are in `config/chromatictooltips.cfg`, with the original's names. F3+T reads them again.

## Resource packs

Style files go in `assets/chromatictooltips/tooltip.json`, in the original's format, which its
[README](https://github.com/slprime/ChromaticTooltips#readme) describes. `$` filters match item tags.

## Requirements

Fabric needs Fabric API. JEI and NEI Rewrite are optional. With JEI, tooltips in its item list and recipe screens are
restyled too.

With NEI Rewrite, tooltips in containers are restyled. Tooltips over NEI's panels and recipe window keep NEI's look,
and so does the slot tooltip while Alt is held. This needs a change in NEI Rewrite that is planned for a later
release.

## Differences from GTNH's ChromaticTooltips

- It runs on modern Minecraft. The original is for 1.7.10.
- Item tags stand in for the ore dictionary.
- Attack damage and other attributes are the numbers your Minecraft version shows, so Sharpness counts into attack
  damage on 1.20.1 only.
- The patches ChromaticTooltipsCompat makes for 1.7.10 mods are not included.
- Items in recipe screens are read through JEI's API instead of GTNH's NotEnoughItems.
- Tooltips with Hebrew or Arabic text keep the game's own look, and so do Equipment Compare's side by side ones.

## Building

`tools/build.sh all` builds every version into `dist/dev/`. `tools/build.sh 26.2` builds one.

## Credits and license

GPL-3.0, the same license as the original. This is a port of
[GTNH ChromaticTooltips](https://github.com/GTNewHorizons/ChromaticTooltips) (1.1.1-GTNH) by SLPrime and the
GTNewHorizons contributors. Numbers are formatted as [GTNHLib](https://github.com/GTNewHorizons/GTNHLib) does it,
see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). Not affiliated with them.
