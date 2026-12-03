# Minecraft HUD 0.2.0

A Minecraft-inspired HUD for a Java/libGDX survival/building game, as a mod for EdenModLoader **0.9.6** or newer (the mod itself needs loader API 2 / 0.7.0+).

## Features

- Ten pixel hearts for health, ten food icons for energy, and a thin XP-style oxygen bar right above the hotbar.
- Chunky grey bevelled inventory slots with a bright selected-slot frame.
- Original pixel art (hearts, food icons, oxygen bar, digits, slots, selected-slot frame, status panel). No Minecraft or Mojang textures, icons or fonts are included or used. "Minecraft-style" only describes the look.
- The game files on disk are not changed. Switch the mod off in the F8 menu to get the normal HUD back.

## Requirements

- EdenModLoader **0.9.6 or newer**.
- Two installs: "Minecraft HUD (1.11)" for the regular game, "Minecraft HUD (1.11d beta)" for the Steam beta. The code is the same (it looks up game classes by name); only `mod.json` differs.

## Install

This repository is the source. Built release zips can be added on GitHub later.

1. Close the game.
2. After building (see `build.sh`), copy the public folder (`minecraft-hud.jar`, `mod.json`, `textures/`, license and readme) into `C:\EdenMods\mods\minecraft-hud` for the regular 1.11 game.
3. For the Steam 1.11d beta, copy the same files into `C:\EdenMods [BETA]\mods\minecraft-hud`, but use `beta/mod.json` as `mod.json`.
4. Start the game with EdenModLoader 0.9.6 or newer and press F8 to confirm the mod is listed and on.

## Build

You need JDK 17+, a local copy of the game jar (for libGDX on the compile classpath; do not add it to this repository) and `EdenModLoader.jar` 0.9.6+. See `build.sh`. Pixel art can be regenerated with `art/gen_art.py`; the shipped textures are in `textures/`.

## License

See [LICENSE](LICENSE) and [CREDITS-LICENSE.txt](CREDITS-LICENSE.txt). All rights reserved unless stated otherwise. All textures are original pixel art. Minecraft is a trademark of Mojang Synergies AB. This mod is not affiliated with, endorsed by or supported by Mojang or Microsoft. No game files are included.

Unofficial community project for Eden Crafters. Not affiliated with, endorsed by or supported by Osaris Games.
