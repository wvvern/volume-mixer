# Volume Mixer

Give every sound in Minecraft its own volume. Mute a noisy machine or configure what Minecraft doesn't let you by default, even for sounds from other mods and servers.

![Volume Mixer Main page showing sound group sliders](https://raw.githubusercontent.com/wvvern/volume-mixer/master/modrinth/menu.png)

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

## Versions

| Loader | Minecraft |
|--------|-----------|
| Fabric | 1.16.5, 1.17.1, 1.18.2, 1.19 to 1.20.1, 1.20.3 to 1.21.11, 26.1 to 26.4.1 |
| Quilt | Fabric jar, 1.16.5 to 1.21.11 |
| NeoForge | 1.20.4, 1.20.6, 1.21.1, 1.21.3 to 1.21.5, 1.21.8, 1.21.10, 1.21.11, 26.1.2, 26.2 to 26.4.1 |
| Forge | 1.8.9, 1.12.2, 1.16.5, 1.17.1, 1.18.2, 1.19.2, 1.19.4, 1.20.1, 1.20.4 |

Fabric API is not required.

## Source

Source code and issue tracker are on [GitHub](https://github.com/wvvern/volume-mixer) under Apache 2.0.

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.
