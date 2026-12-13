# <img src="core/src/main/resources/volumemixer-icon.png" alt="" width="40" height="40" align="absmiddle"> Volume Mixer

[![CI](https://github.com/wvvern/volume-mixer/actions/workflows/ci.yml/badge.svg?branch=master)](https://github.com/wvvern/volume-mixer/actions/workflows/ci.yml)
[![Modrinth version](https://img.shields.io/modrinth/v/volume-mixer?logo=modrinth&label=modrinth)](https://modrinth.com/mod/volume-mixer)
[![Modrinth downloads](https://img.shields.io/modrinth/dt/volume-mixer?logo=modrinth&label=downloads)](https://modrinth.com/mod/volume-mixer)

Volume Mixer is a client-side Minecraft mod that sets the volume of each sound on its own. Turn down the sound that annoys you, mute it, or do the same for a whole group: all zombies, all footsteps, or everything of one mod.

It works with every sound of the game, of other mods, of resource packs and of servers, and it changes nothing but the volume that you hear.

## Features

- **A volume for each sound:** From 0% to 100% of what the game plays, with a mute button that keeps the volume.
- **Groups:** Set `entity.zombie` once for all its sounds, then one of them apart. The nearest setting counts alone.
- **Search:** Find sounds by their id or by their subtitle (1.8.9 has no subtitles), and set all results at once, such as every `step`.
- **Heard:** A list of the last sounds that played, the newest first, to find the one that you just heard.
- **Preview:** Play a sound from the list at its level.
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

Press `F10` to open the settings screen. You can also open it from the mods list: Mod Menu on Fabric, and the Config button of the mod on Forge and NeoForge.

- **Enabled:** Off, and all sounds play as the game sets them. Your settings stay.
- **All:** Every sound as a tree of groups. Click a group to open it. `+3` beside a group means that 3 entries inside have their own level.
- **Changed:** The sounds and groups with their own level. `Reset all` removes every entry after a second click.
- **Heard:** The last 100 different sounds, also the muted ones. Click the tab again to update it. Click a name on the pages Changed and Heard to show it in the tree.
- **Search:** The words can be parts of the id or of the subtitle, in any order. The first row sets every result. A group of which only a part was found is a plain heading.

Each row has a slider, a mute button and, when it has its own level, a button that resets it. A sound also has a button that plays it. The keyboard works too: Tab and Up or Down move, Left and Right change a slider, Enter presses a button. The search takes what you type as soon as the screen opens. Esc in the search empties it; otherwise Esc closes the screen.

The key that opens the settings, and an optional key that switches the mod on and off, are set in the config file (`keys`). By default only `F10` is bound. Both keys do nothing while a screen is open.

## Configuration

Settings are stored in `config/volumemixer/config.json`. Changes on disk are checked once a second, and the file may hold `//` comments. If a file cannot be read, the settings in memory stay, the log tells why, and the next save first copies the file to `config.invalid.json`. A setting that this version does not know has no effect, is named in the log, and stays in the file.

```json
{
  "enabled": true,
  "levels": {
    "create:*": { "volume": 50, "muted": false },
    "entity.zombie.*": { "volume": 40, "muted": false },
    "entity.zombie.ambient": { "volume": 100, "muted": true }
  },
  "keys": { "settings": "F10", "toggle": "NONE" }
}
```

- `levels`: the key is the id of a sound, or a group: the start of an id and `.*`, the name of a mod and `:*`, or `*` for all sounds. A name with `#` is a family of sounds, such as `#footsteps`, or a page of the menu, such as `#page.blocks` ([all names](core/src/main/resources/dev/volumemixer/core/config/sound-sets.json)). The own volume of a sound counts first, then its family, its groups, its page, and `*`. Sounds of the game have no `minecraft:`. Names that this version does not have do nothing, so one file can serve many versions.
- `volume`: a whole number from 0 to 100. `muted`: true or false. A missing field takes its default, 100 and false. With `"forced": true`, a mute also counts for the sounds of the group or family that have an own level, and `"muted": false` lets a sound play although its family is muted; the volume can then be missing.
- `keys`: a key name such as `F10`, `A`, `KP_1` or `RIGHT_ALT`, or `NONE`.

## Known limitations

- The volume sliders of the game still count: Volume Mixer lowers what they leave.
- A sound that is muted from the start is not played at all. When you unmute it, a song or a loop, such as rain or the wind of an elytra, comes back when the game starts it again (music from 1.21.6 on comes back at once).
- Up to 1.21.5, the game stops the sounds that are at 0 when you move one of its own volume sliders. A song that you muted while it played does not come back after that.
- Subtitles of muted sounds stay as each Minecraft version handles silent sounds: 1.12.2 and 1.21.6 and later show them, 1.16.5 to 1.21.5 do not.
- Volume Mixer does not make a sound louder than the game plays it.
- Development and the automated tests run on Linux.

## Development

See [docs/](docs/) for architecture notes, build instructions and the test harness.

## License

Apache License 2.0. See [LICENSE](LICENSE).
