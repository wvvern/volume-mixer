# Architecture

Volume Mixer multiplies the volume that the game gives a sound with one of its own. It never cancels a sound.

| Folder | What is in it |
|--------|---------------|
| `core/` | Nearly all of the logic, in Java 8, without a class of the game |
| `modern/` | The adapter for 1.16.5 to 26.3. Stonecutter builds all versions from one source |
| `legacy/` | The adapter for Forge 1.8.9 and 1.12.2 |
| `tools/` | Build, checks and tests in the game, as `python -m tools` |

`modern/` and `legacy/` are two Gradle builds, because no toolchain can build both. Each compiles `core/` into its jars. An adapter catches calls of the game with mixins, asks `core/` what to do, and implements `Platform`, through which `core/` reaches the game.

## From a sound to its volume

```mermaid
flowchart LR
    A[Game plays a sound] --> B[SoundEngineMixin or SoundManagerMixin] --> C[VolumeMixer.gain] --> D[Levels]
    B --> E[VolumeMixer.heard: the list Recent]
```

The nearest volume counts alone: that of the sound, then its family (`#footsteps`), its groups (`entity.zombie.*`), its group on the page Main (`#page.blocks`), then `*`. A mute of any of them silences the sound, unless it has an exception.

A change counts at once. The next client tick saves it and updates the sounds that play.

## Where to look

| For | Open |
|-----|------|
| Settings and the file format | `core/config`, `ConfigCodec` |
| Which volume counts | `Levels`, `SoundSets` |
| The families and groups | `sound-sets.json` |
| What a slider or a mute changes | `core/sounds/Mix` |
| Names and search | `Catalog`, `SoundNames` |
| Pages of the menu | `core/menu`, from `SoundPages` |
| The menu itself | `settingsui/`, a copy of [settings-ui](https://github.com/wvvern/settings-ui) |
| Tests in the game | `core/src/harness`, `tools/harness/suites` |

## Good to know

- `VolumeMixer.gain` can be called from the sound thread, so the config that it reads is immutable.
- The hooks on sounds are optional and, with one exception in `SoundEngineMixin`, give way to those of other mods. If one is lost, the game keeps its own volume.
- `SoundEngineMixin` reads a local variable of the game by its number. Check it for each new Minecraft version.
- The test code in `core/src/harness` is never in a release jar; `core/src/release` has an empty `DevMode` in its place.
