# Architecture

Volume Mixer scales Minecraft's calculated sound volume by a user-configured gain multiplier without canceling sound events.

The repository is split into a plain Java 8 `core/` module (no Minecraft, loader, or Mixin imports) and two separate Gradle builds because no single toolchain covers both 1.8.9 and 26.x: `modern/` (Fabric, Forge, and NeoForge for 1.16.5 to 26.4 via Stonecutter) and `legacy/` (Forge 1.8.9 and 1.12.2). Both adapters compile `core/` directly into their jars, intercept sound calls with mixins, and implement `Platform`.

When the game plays a sound, `SoundEngineMixin` or `SoundManagerMixin` records it for the Recent list and multiplies its volume by `VolumeMixer.gain`. Gain resolution picks the most specific matching rule: exact sound ID, family (`#footsteps`), glob group (`entity.zombie.*`), Main page group (`#page.blocks`), then `*`. Edits apply immediately, and the next client tick persists config and updates playing sounds.

## Notes

- `VolumeMixer.gain` can run on the audio thread, so the config snapshot it reads is immutable.
- Sound mixins use `require = 0` so missed injections leave vanilla volume intact.
- `SoundEngineMixin` captures a local variable by slot index, which must be verified on new Minecraft versions.
- The settings UI in `settingsui/` is vendored from [settings-ui](https://github.com/wvvern/settings-ui).
- Test harness code in `core/src/harness` is excluded from release builds, which compile the no-op `DevMode` in `core/src/release` instead.
