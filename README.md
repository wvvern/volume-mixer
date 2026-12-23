# <img src="core/src/main/resources/volumemixer-icon.png" alt="" width="40" height="40" align="absmiddle"> Volume Mixer

Give every sound in Minecraft its own volume. Mute a noisy machine or configure what Minecraft doesn't let you by default, even for sounds from other mods and servers.

![Volume Mixer Main page showing sound group sliders](modrinth/menu.png)

## Install

Download the jar for your Minecraft version and loader from [Modrinth](https://modrinth.com/mod/volume-mixer), [CurseForge](https://www.curseforge.com/minecraft/mc-mods/volume-mixer), or [GitHub Releases](https://github.com/wvvern/volume-mixer/releases) and drop it in your `mods` folder. Fabric API is not required.

| Loader | Minecraft |
|--------|-----------|
| Fabric | 1.16.5, 1.17.1, 1.18.2, 1.19 to 1.20.1, 1.20.3 to 1.21.11, 26.1 to 26.4.1 |
| Quilt | Fabric jar, 1.16.5 to 1.21.11 |
| NeoForge | 1.20.4, 1.20.6, 1.21.1, 1.21.3 to 1.21.5, 1.21.8, 1.21.10, 1.21.11, 26.1.2, 26.2 to 26.4.1 |
| Forge | 1.8.9, 1.12.2, 1.16.5, 1.17.1, 1.18.2, 1.19.2, 1.19.4, 1.20.1, 1.20.4 |

## Usage

Press `F9` in-game and select Volume Mixer, or open it from Mod Menu or the mods list.

- **Main** groups sounds into sliders for blocks, mobs, items, music, ambience, and other. Click a group to drill into sub-families such as footsteps.
- **Recent** lists the last 100 sounds played so you can quickly find whatever you just heard.
- **All sounds** lists every registered sound with search.

Per-sound overrides stay intact when you adjust their parent group slider.

Settings are stored in `config/volumemixer/config.json`.

## Limits

- Volume Mixer can only lower sounds (up to 100% of vanilla volume), and Minecraft's own volume sliders still apply.
- Music or looping sounds that started while muted may stay silent after unmuting until the game restarts them.
- Some modded sounds appear under Other if their sound IDs don't follow vanilla naming.

## License

[Apache 2.0](LICENSE). The settings UI uses the [Geist](core/src/main/resources/dev/volumemixer/settingsui/internal/draw/LICENSE-Geist.txt) font (OFL 1.1) and [Lucide](core/src/main/resources/dev/volumemixer/settingsui/internal/draw/LICENSE-Lucide.txt) icons (ISC and MIT).

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.

For build instructions and internals, see [ARCHITECTURE.md](ARCHITECTURE.md) and [RULES.md](RULES.md).
