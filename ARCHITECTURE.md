# Architecture

Volume Mixer scales Minecraft's calculated sound volume by a user-configured gain multiplier without canceling sound events.

| Folder | Contents |
|--------|----------|
| `core/` | All core logic in plain Java 8, with no Minecraft, loader, or Mixin imports |
| `modern/` | Fabric, Forge, and NeoForge adapters for 1.16.5 to 26.4, built with Stonecutter |
| `legacy/` | Forge adapter for 1.8.9 and 1.12.2 |
| `tools/` | Build, lint, and in-game test harness (`python -m tools`) |

`modern/` and `legacy/` are separate Gradle builds because no single toolchain supports both 1.8.9 and 26.x. Both compile `core/` directly into their jars. Each adapter intercepts sound calls with mixins, delegates decisions to `core/`, and implements `Platform`.

## Sound gain flow

```mermaid
flowchart LR
    A[Game plays sound] --> B[SoundEngineMixin / SoundManagerMixin] --> C[VolumeMixer.gain] --> D[Levels]
    B --> E[VolumeMixer.heard -> Recent list]
```

The most specific matching rule wins: exact sound ID, then family (`#footsteps`), glob groups (`entity.zombie.*`), Main page group (`#page.blocks`), then `*`. Muting any level silences matching sounds unless overridden by a more specific exception.

Edits take effect immediately; the next client tick persists the config and updates currently playing sounds.

## Where to look

| Area | Location |
|------|----------|
| Config and file codec | `core/config`, `ConfigCodec` |
| Gain resolution | `Levels`, `SoundSets` |
| Sound families and groups | `sound-sets.json` |
| Slider and mute updates | `core/sounds/Mix` |
| Catalog and search | `Catalog`, `SoundNames` |
| Settings pages | `core/menu`, starting at `SoundPages` |
| Shared settings UI | `settingsui/`, synced from [settings-ui](https://github.com/wvvern/settings-ui) |
| In-game harness tests | `core/src/harness`, `tools/harness/suites` |

## Good to know

- `VolumeMixer.gain` may run on the audio thread, so the config it reads is immutable.
- Sound mixins are optional (`require = 0`) and defer to other mods where possible; if an injection misses, vanilla volume is preserved.
- `SoundEngineMixin` captures a local variable by index; verify the slot index on every new Minecraft version.
- Harness code in `core/src/harness` is excluded from release jars; release builds compile the no-op `DevMode` in `core/src/release` instead.
