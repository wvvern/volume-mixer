# <img src="core/src/main/resources/volumemixer-icon.png" alt="" width="40" height="40" align="absmiddle"> Volume Mixer

[![CI](https://github.com/wvvern/volume-mixer/actions/workflows/ci.yml/badge.svg?branch=master)](https://github.com/wvvern/volume-mixer/actions/workflows/ci.yml)
[![Modrinth version](https://img.shields.io/modrinth/v/volume-mixer?logo=modrinth&label=modrinth)](https://modrinth.com/mod/volume-mixer)
[![Modrinth downloads](https://img.shields.io/modrinth/dt/volume-mixer?logo=modrinth&label=downloads)](https://modrinth.com/mod/volume-mixer)

Volume Mixer is a client-side Minecraft mod that sets the volume of each sound on its own. Turn down the sound that annoys you, mute it, or do the same for a whole group: all zombies, all footsteps, or everything of one mod.

It works with every sound of the game, of other mods, of resource packs and of servers, and it changes nothing but the volume that you hear.

## Features

- **A volume for each sound:** From 0% to 100% of what the game plays, with a mute button that keeps the volume.
- **One slider for many sounds:** All footsteps, note blocks, explosions or villagers, all mobs, or everything of one mod. A sound with its own level keeps it.
- **Filter:** Find sounds by their name, their id or their subtitle, and set all results at once, such as every `step`.
- **Recent:** A list of the last sounds that played, the newest first, to find the one that you just heard.
- **Play:** Hear a sound of the list at its level.
- **Undo:** Every change can be taken back.
- **At once:** A change counts for the sounds that play right now. An edit of `config.json` on disk loads within a second.
- **No loader API needed:** Fabric API is not required.

## Installation

Download the jar for your Minecraft version and loader from [Modrinth](https://modrinth.com/mod/volume-mixer) or the [GitHub releases](https://github.com/wvvern/volume-mixer/releases) and put it in your `mods/` folder. Fabric API is not required. On Quilt, use the Fabric jar.

| Minecraft | Fabric | Quilt | NeoForge | Forge | Fabric jar also supports |
|-----------|:------:|:-----:|:--------:|:-----:|--------------------------|
| 1.8.9     |        |       |          | Yes   |                          |
| 1.12.2    |        |       |          | Yes   |                          |
| 1.16.5    | Yes    | Yes   |          | Yes   |                          |
| 1.17.1    | Yes    | Yes   |          | Yes   |                          |
| 1.18.2    | Yes    | Yes   |          | Yes   |                          |
| 1.19.2    | Yes    | Yes   |          | Yes   | 1.19, 1.19.1             |
| 1.19.4    | Yes    | Yes   |          | Yes   | 1.19.3                   |
| 1.20.1    | Yes    | Yes   |          | Yes   | 1.20                     |
| 1.20.4    | Yes    | Yes   | Yes      | Yes   | 1.20.3                   |
| 1.20.6    | Yes    | Yes   | Yes      |       | 1.20.5                   |
| 1.21.1    | Yes    | Yes   | Yes      |       | 1.21                     |
| 1.21.3    | Yes    | Yes   | Yes      |       | 1.21.2                   |
| 1.21.4    | Yes    | Yes   | Yes      |       |                          |
| 1.21.5    | Yes    | Yes   | Yes      |       |                          |
| 1.21.8    | Yes    | Yes   | Yes      |       | 1.21.6, 1.21.7           |
| 1.21.10   | Yes    | Yes   | Yes      |       | 1.21.9                   |
| 1.21.11   | Yes    | Yes   | Yes      |       |                          |
| 26.1.2    | Yes    |       | Yes      |       | 26.1, 26.1.1             |
| 26.2      | Yes    |       | Yes      |       |                          |
| 26.3      | Yes    |       | Yes      |       |                          |

The 1.8.9 and 1.12.2 jars are for Forge and carry their own Mixin. In all there are 39 jars. The game and the mod need the Java version of the Minecraft version, as usual.

## Usage

Press `F9` in a game to open the settings menu. It also opens from the mods list: Mod Menu on Fabric, and the Config button of the mod on Forge and NeoForge. The key is in the controls of the game as "Mod settings".

All mods with this menu share the key and the first page, which turns each of them on and off. When Volume Mixer is off, all sounds play as the game sets them. Your settings stay.

- **Main:** All sounds, then what you hear most: footsteps, hits, explosions, note blocks, doors and so on.
- **Recent:** The last 100 different sounds, also the muted ones. Open the menu again to update it.
- **All:** Every sound, under Blocks, Mobs, Items, Music, Ambience and Other. Each of them and each group in them has its own level. Click one to open it. The sounds of other mods are under Other.
- **Changes:** Everything that you changed, with `Reset` for each row and `Reset all`.
- **Keys:** A key that turns the mod on and off. None is set at first. Backspace takes a key away.

The filter on All searches every sound. The words can be parts of the name, the id or the subtitle, in any order. The first row of the results sets them all.

Each row has a slider and `Mute`. Click the number to type it. Click the name of a sound to play it. `Mixed` means that some sounds in the row play at another level. A slider for many sounds does not change the own levels in it. `Mute` silences them all, and they have their levels back when you take it off. You can then unmute one of them, such as a single sound of a muted family. A mute of a larger group, such as All sounds, still silences it, and it plays again when you take that mute off.

The keyboard works too: Tab goes from part to part, the arrows move and change a slider, Space mutes, Enter plays a sound or opens a group, Delete resets, Ctrl+Z is Undo.

## Configuration

Settings are stored in `config/volumemixer/config.json`. Changes on disk are checked once a second, and the file may hold `//` comments. If a file cannot be read, the settings in memory stay, the log tells why, and the next save first copies the file to `config.invalid.json`. A setting that this version does not know has no effect, is named in the log, and stays in the file.

```json
{
  "enabled": true,
  "levels": {
    "create:*": { "volume": 50 },
    "entity.zombie.*": { "volume": 40 },
    "entity.zombie.ambient": { "muted": true }
  },
  "keys": { "toggle": "F6" }
}
```

- `levels`: the key is the id of a sound, or a group: the start of an id and `.*`, the name of a mod and `:*`, or `*` for all sounds. A name with `#` is a family of sounds, such as `#footsteps`, or a part of the page All, such as `#page.blocks` ([all names](core/src/main/resources/dev/volumemixer/core/config/sound-sets.json)). The own volume of a sound counts first, then its family, its groups, its part of the page All, and `*`. Sounds of the game have no `minecraft:`. Names that this version does not have do nothing, so one file can serve many versions.
- `volume`: a whole number from 0 to 100. `muted`: true or false. A missing field takes its default, 100 and false; a mute or an exception without a volume keeps that of the wider key. A mute silences every sound in its key.
- `exceptionTo`: a list of wider muted keys that do not silence this one, such as `["#footsteps"]` for one sound that plays although Footsteps is muted. Any other mute still counts. It ends when that mute is taken off. `"muted": false`, as the first release writes it, is an exception to every mute around the key.
- `keys`: `toggle` turns the mod on and off. A key name such as `F6`, `A`, `KP_1` or `RIGHT_ALT`, or `NONE`.

## Known limitations

- The volume sliders of the game still count: Volume Mixer lowers what they leave.
- A sound that is muted from the start is not played at all. When you unmute it, a song or a loop, such as rain or the wind of an elytra, comes back when the game starts it again (music from 1.21.6 on comes back at once).
- Up to 1.21.5, the game stops the sounds that are at 0 when you move one of its own volume sliders. A song that you muted while it played does not come back after that.
- Subtitles of muted sounds stay as each Minecraft version handles silent sounds: 1.12.2 and 1.21.6 and later show them, 1.16.5 to 1.21.5 do not.
- Volume Mixer does not make a sound louder than the game plays it.
- A sound of another mod is in a row of the page Main, such as Footsteps, only when its id is like those of the game. Every sound is on the page All.
- 1.8.9 has no subtitles. Its sounds have names from a table in the mod.
- Development and the automated tests run on Linux.

## Development

See [docs/](docs/) for architecture notes, build instructions and the test harness.

## License

Apache License 2.0. See [LICENSE](LICENSE).

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.
