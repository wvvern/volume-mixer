# Volume Mixer

Volume Mixer is a client-side mod that sets the volume of each sound on its own. Turn down the sound that annoys you, mute it, or do the same for a whole group: all zombies, all footsteps, or everything of one mod.

It works with every sound of the game, of other mods, of resource packs and of servers.

## Features

- **A volume for each sound:** From 0% to 100% of what the game plays, with a mute button that keeps the volume.
- **One slider for many sounds:** All footsteps, note blocks, explosions or villagers, all mobs, or everything of one mod. A sound with its own level keeps it.
- **Filter:** Find sounds by their name, their id or their subtitle, and set all results at once.
- **Recent:** A list of the last sounds that played, to find the one that you just heard.
- **Play:** Hear a sound of the list at its level.
- **Undo:** Every change can be taken back.
- **At once:** A change counts for the sounds that play right now.

## Usage

Press `F9` in a game to open the settings menu, or open it from Mod Menu or the mods list of Forge and NeoForge. The key is in the controls of the game as "Mod settings".

- **Main:** All sounds, footsteps, hits, explosions, note blocks, doors and more, each with one slider.
- **Recent:** The last 100 different sounds.
- **All:** Every sound, in groups: blocks, mobs, items, music, ambience and other.
- **Changes:** Everything that you changed, with `Reset all`.
- **Keys:** A key that turns the mod on and off.

## Supported Versions

| Loader   | Minecraft |
|----------|-----------|
| Fabric   | 1.16.5, 1.17.1, 1.18.2, 1.19-1.20.1, 1.20.3-1.21.11, 26.1-26.3 |
| Quilt    | 1.16.5, 1.17.1, 1.18.2, 1.19-1.20.1, 1.20.3-1.21.11 |
| NeoForge | 1.20.4, 1.20.6, 1.21.1, 1.21.3-1.21.5, 1.21.8, 1.21.10, 1.21.11, 26.1.2, 26.2, 26.3 |
| Forge    | 1.8.9, 1.12.2, 1.16.5, 1.17.1, 1.18.2, 1.19.2, 1.19.4, 1.20.1, 1.20.4 |

Fabric API is not required. On Quilt, use the Fabric jar.

## Known Limitations

- Volume Mixer does not make a sound louder than the game plays it.
- When you unmute a song or a loop that was muted from its start, it comes back when the game starts it again.
- Up to 1.21.5, the game ends a muted song or loop when you move one of its own volume sliders.
- A sound of another mod is in a row of the page Main, such as Footsteps, only when its id is like those of the game. Every sound is on the page All.
- 1.8.9 has no subtitles. Its sounds have names from a table in the mod.

## Source & License

Source code, the full documentation and the issue tracker are on [GitHub](https://github.com/wvvern/volume-mixer). Licensed under Apache 2.0.

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.
