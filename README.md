# Dehydration: Unofficial NeoForge Port

Unofficial port of **[Dehydration](https://github.com/Globox1997/Dehydration)** by **Globox_Z** (Fabric 1.21.1, version 1.4.2) to **NeoForge 1.21.1**.

## Status

The port builds and starts on both the client (title screen) and a dedicated server; the automated smoke tests pass. In-world gameplay has not been played through manually, so treat this as a first release: please report anything that behaves differently from the original (see below).

## Requirements

- Minecraft 1.21.1, NeoForge 21.1.200 or newer
- [Cloth Config](https://modrinth.com/mod/cloth-config) for NeoForge (required)

Optional integrations kept from the original:

- [Patchouli](https://modrinth.com/mod/patchouli) for NeoForge 1.21.1 (tested with `1.21.1-92-NEOFORGE`) — opens the handbook. Optional, as in the original: without it the handbook cannot open and shows the original `§cPatchouli mod is missing` tooltip.
- [EMI](https://modrinth.com/mod/emi) for NeoForge 1.21.1 — world interaction recipes for bowls and bottles.

The Puddles and Origins integrations are not available on NeoForge 1.21.1; their Fabric-only code is kept in `_excluded/` and is not compiled. The EnvironmentZ API contract (`net.dehydration.access.ThirstManagerAccess`, `ThirstManager#addDehydration`, `#getThirstLevel`) is preserved for the EnvironmentZ NeoForge port.

## Getting textures, models and sounds

All Dehydration assets (textures, models, sounds, translations and the Patchouli book texts) are **All Rights Reserved** by Globox_Z. They are **not included** in this port. Game data from the original release (recipes, loot tables, tags, advancements, damage type, hydration values and the book definition) is included.

1. Download the original **Dehydration 1.4.2** for **Fabric 1.21.1** yourself: [CurseForge](https://www.curseforge.com/minecraft/mc-mods/dehydration/files) or [Modrinth](https://modrinth.com/mod/dehydration/version/1.4.2+1.21.1).
2. Put the downloaded `.jar` into your `resourcepacks` folder. **Not** into `mods`.

On startup the port finds the jar and loads **only its client assets** (textures, models, sounds, translations) as a built-in resource pack. Nothing is downloaded by the mod itself. Without the jar the game works, but items and blocks are purple-black, the thirst HUD icon is empty, and a one-time notice on the title screen explains what to do.

## Building

Requires JDK 21.

```bash
./gradlew build
```

The mod jar is in `build/libs/`.

Optional integration builds (for example the EnvironmentZ NeoForge port) can consume the API from the local Maven
repository:

```bash
./gradlew publishToMavenLocal
```

Coordinates: `net.dehydration:dehydration-neoforge:1.4.2-neoforge.0.1`.

## Reporting bugs

This is an **unofficial** port. Please **do not** report its bugs to Globox_Z or on the original issue tracker. Use this repository instead: https://github.com/sanufsoiii/dehydration-neoforge/issues

## License and credits

- Dehydration was created by **Globox_Z**: https://github.com/Globox1997/Dehydration. All gameplay design, art, sounds and names belong to them.
- This port is not affiliated with or endorsed by the original author.
- Code: **GPL-3.0-only**, same as the original code (see `LICENSE` and `NOTICE_MODIFICATIONS.txt`; also shipped in the jar as `LICENSE` and `LICENSE_dehydration`). Modified 2026-11 to 2026-12 by **sanufsoiii** from Dehydration 1.4.2 by Globox_Z.
- All original assets are **All Rights Reserved** and are not redistributed by this port.
- The `_excluded/` folder keeps original Fabric-only code (ModMenu integration, bootstrap/HUD mixins replaced by NeoForge mechanisms, Puddles/Origins compatibility) for reference; it is not compiled.
