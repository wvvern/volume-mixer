# Volume Mixer

A client-side Minecraft mod that gives each sound its own volume. Turn down the one that annoys you, or a whole group, such as footsteps or music. It works with the sounds of the game, other mods, resource packs and servers.

![The page Main with the sliders of the groups](https://raw.githubusercontent.com/wvvern/volume-mixer/master/modrinth/menu.png)

## Use

Press `F9` in a game and choose Volume Mixer, or open it from Mod Menu or the mods list.

- **Main** has a slider for each group: blocks, mobs, items, music, ambience and other. Open a group for its families, such as footsteps.
- **Recent** has the last 100 sounds, to find the one that you just heard.
- **All sounds** has every sound, with a search.

A sound with its own volume keeps it when you move the slider of its group. Mute silences the whole group and changes no volume in it.

Settings are in `config/volumemixer/config.json`; an edit of the file loads within a second.

## Limits

- No sound gets louder than the game plays it, and the game's own volume sliders still count.
- A song or a loop that was muted from its start can stay silent after you unmute it, until the game starts it again.
- Some sounds of other mods are under Other, because their ids are unlike those of the game.

## Versions

| Loader | Minecraft |
|--------|-----------|
| Fabric | 1.16.5, 1.17.1, 1.18.2, 1.19 to 1.20.1, 1.20.3 to 1.21.11, 26.1 to 26.3 |
| Quilt | Fabric jar, up to 1.21.11 |
| NeoForge | 1.20.4, 1.20.6, 1.21.1, 1.21.3 to 1.21.5, 1.21.8, 1.21.10, 1.21.11, 26.1.2, 26.2, 26.3 |
| Forge | 1.8.9, 1.12.2, 1.16.5, 1.17.1, 1.18.2, 1.19.2, 1.19.4, 1.20.1, 1.20.4 |

Fabric API is not needed.

## Source

The code and the issue tracker are on [GitHub](https://github.com/wvvern/volume-mixer), under Apache 2.0.

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.
