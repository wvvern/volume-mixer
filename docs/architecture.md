# Architecture

Volume Mixer multiplies the volume that the game gives a sound with a level of its own. It uses a ports-and-adapters layout: almost all logic lives in `core/` with no Minecraft dependencies, and each Minecraft era provides a thin adapter. For build and test instructions, see [development.md](development.md).

| Module | Contents |
|--------|----------|
| `core/` | Plain Java 8. The levels, the config file, the list of heard sounds, the immediate-mode settings UI (`ui/`), unit tests (`test/`), and the test harness (`src/harness/`). Compiled into every jar, except `src/harness/` (replaced by the no-op `DevMode` stub in `src/release/`). |
| `modern/` | Minecraft 1.16.5 through 26.3 on Fabric, NeoForge, and Forge (up to 1.20.4), Mojang mappings, managed with Stonecutter. `common/` holds the adapter and mixins; loader subprojects contain only the entrypoint and config screen hook. |
| `legacy/` | Minecraft 1.8.9 and 1.12.2 on Forge with MCP mappings. Shared adapter code lives in `legacy/src`; per-version folders in `legacy/versions/<mc>/` hold what differs. |

No single toolchain builds both 1.8.9 Forge and 26.x, so `modern/` and `legacy/` are separate Gradle builds. Both compile `core/src`.

## Ports

- `VolumeMixer.gain(id)` and `VolumeMixer.heard(id)` are what the sound hooks call. They may come from any thread: from 1.21.4 to 1.21.10 the game asks for the volume on the sound thread while music fades. The config that `gain` reads is immutable and held in a volatile field.
- `Platform` is the port to the game: config directory, logging, messages, keys, clipboard, settings screen, the ids and subtitles of the sounds, `refreshVolumes()` and the preview. `info` and `warn` may come from any thread, every other call from the client thread.
- `ui/Canvas` is the drawing port (`fill`, `text`, text width) of the settings screen in core; each version's screen class forwards draw and input events to `ui/SettingsEditor`.
- `DevHooks` is what a harness build plugs in (`tick`, `screenInput`). `DevMode.hookRan` counts the runs of a mixin hook for the harness. In release jars `DevMode` is a stub that does nothing.
- Each modern jar's mixin list is generated at build time from the compiled classes in the `mixin` package whose names end in `Mixin`, `Accessor`, or `Invoker`. Do not edit the list by hand or place other classes in that package. The legacy jars list the `*.java` files of the `mixin` folders the same way (`legacy/version.gradle.kts`).
- No loader API is required (including Fabric API). The client tick is a mixin at the end of `Minecraft.tick` (`runTick` on 1.8.9 and 1.12.2).

## Harness and mod

The harness calls the mod, and the mod never names the harness. A release jar has only what the release sources explain:

| Part | Where it lives | What keeps it out of a release jar |
|------|----------------|------------------------------------|
| Core harness | `core/src/harness/` | Release builds do not read the folder. They compile the no-op `DevMode` of `core/src/release/` in its place. |
| Adapter harness (the `harness/` packages, `FrameMixin`, `MouseGrabMixin`, the input invokers, the sound accessors) | Beside the adapter code, because it needs the same Stonecutter conditions | Release builds exclude the patterns of `harness-sources.txt`. Mod code that names an excluded class does not compile in a release build. |
| Dev-run mixin of Forge 1.16.5 | `modern/forge/dev-1.16.5/` | Only a `runClient` with `-Pharness` reads the folder. |
| Output of harness builds (`-Pharness`) | `build-harness/` of each node, with the Gradle state in `.gradle-harness/` | Both settings files stop a harness build that shares the Gradle state of release builds, because Gradle then leaves deleted classes in `build/`. |

`python -m tools check-jar`, which CI runs on each jar before a release, is the guard behind all of these:

- Each entry must have its source in `core/src/main`, `core/src/release`, or `src/main` of the adapter, less `harness-sources.txt`. The only other entries are the few that the build makes and the shaded Mixin runtime of the legacy jars (`MADE` and `LEGACY_MADE` in `tools/jar_check.py`). Run it in the checkout that built the jar.
- Each name of mod code in the jar, also inside a string or a metadata file, must be in the jar, and nothing may contain the word `harness`.

## Levels

A `Level` is a volume from 0 to 100 and a mute switch. `Levels` maps keys to levels. A key is the short id of a sound (without `minecraft:`) a group: `entity.zombie.*`, `create:*`, or `*`, or a set: a family such as `#footsteps`, or a page of the menu such as `#page.blocks`.

- The nearest entry counts alone; levels are not multiplied. `SoundId.wider` gives the next larger group: `entity.zombie.hurt`, `entity.zombie.hurt.*`, `entity.zombie.*`, `entity.*`, `*`, and for a mod its `name:*` before `*`.
- `SoundSets` reads the sets from `sound-sets.json`, as patterns for the names since 1.9 and for those of 1.8.9. Both always count, because they match no name of the other time, and a server pack can have old names. A sound that a later version adds is in its sets without a change of the settings. `SoundSets.around` gives the keys of a sound in the order in which they count: the sound, its family, its groups, its page, `*`.
- The key of a set did not raise the format number: the first release takes it for a sound that its game does not have, so it plays the family at the level of its groups and keeps the entry.
- `Catalog` holds the sounds of this game: the names (`SoundNames`), the sounds of each key, and the rows of a page. A name is the subtitle, with words of the id when several sounds have the same one; blocks and sounds without a subtitle get English words from the id. `names.json` has the names of 1.8.9, which has no subtitles. A group has a row on a page only when all its sounds are on that page, because its level counts for all of them.
- `Mix` is what the menu does with the levels. A volume of a family, a page, a group or of all sounds counts for the sounds in it without an own volume, and the row says that they are mixed. A mute silences every sound in its key and is one entry. It changes no other entry, so all levels are back when it is taken off.
- Such a mute has `forced` in the file, and no volume unless the player set one. `Levels.level` takes the volume and the mute from the nearest entry, and then a forced entry further out can still silence it. `forced` without `muted` is an exception: the key plays although a wider one is muted. It ends with that mute. An entry without `forced`, as in the files of the first release, only counts as the nearest, so a sound with an own entry plays in a muted group there.
- `forced` did not raise the format number either. The first release does not know it: sounds with an own level play there although their family or group is muted, and its next save leaves `forced` out.
- `Levels.with` drops an entry that gives a changed key the level that the key has without it. It leaves the other entries alone, so an entry can stay that changes nothing at the moment.
- A muted sound has the gain 0. The mod never cancels a sound, because the game skips a silent one itself, and a sound that plays can come back.
- Nothing goes above 100. The game limits the gain of a source to 1 on every version, so more would do nothing for most sounds.

## Config

`config/volumemixer/config.json` holds the `Config`: an `enabled` switch, the levels, and the two key names (`ConfigCodec` is the format reference).

- `VolumeMixer.apply` (the settings screen, the toggle key, the harness) changes the config in memory, where it counts at once. The next client tick saves it and calls `Platform.refreshVolumes()`, once for all changes of a tick, so the drag of a slider writes at most 20 times a second.
- The mod looks at the modification time of the file every 20 client ticks and before each save. An edit of the file wins over a change that is not saved yet.
- `config.json` is written to `config.json.part` and moved into place with an atomic move (symbolic links are followed, the permissions of the old file are kept). When no part file can be made or moved, the file is written in place. There is no fsync before the move.
- What this version does not understand (a key, a value, the name of a key) does not stop the file from loading. It takes its default, the log names its place once, and `kept` in the immutable config types carries it into the next save, until the player changes that setting or removes its object. `kept` counts in `equals`, so an edit of only such a setting loads too; an entry of `levels` with such a setting stays until the player resets it, also at the level that it has without the entry.
- `format` is the number of the file format and is left out while it is 1 (`ConfigCodec.FORMAT`). Before the first save over a file with a higher number, the file is copied to `config.format-<number>.json`.
- A file that is not JSON, nests deeper than 64 levels or is over 16 MiB does not load: the settings in memory stay (defaults at start), and the next save first copies it to `config.invalid.json`. Copies never replace each other (`-2`, `-3`). Without its copy the file is not saved over, and the settings screen says "Not saved", as after every save that fails. The JSON reader accepts `//` comments and a byte order mark.
- Key names (`settings`, `toggle`) come from `Keys`; `NONE` turns a key off. The defaults are `F10` and `NONE`.

## Settings menu

- `settingsui/` is a copy of the library settings-ui, which draws the menu and handles the mouse, the keyboard, Undo and the shared key. Its `tools/sync.py` writes the copy and `settings-ui.lock`. Do not edit the copy: the lint compares it with the lock file. To update it, run `python3 <settings-ui>/tools/sync.py . <commit>`.
- `menu/SoundMenu` is the mod on the home page, `menu/SoundPages` its pages. The pages describe their rows again after every change; all state is in `Config`. Long lists make a row only when it is drawn.
- Every change goes through `VolumeMixer.store()`, so that Undo knows it. The store saves at the end of a click or drag. A save that fails shows "Not saved", and the next change tries again.
- `Catalog` is built once when the menu opens, and Recent keeps its order until then, so that no row moves under the pointer.
- The words are in `assets/volumemixer/lang/en_us.json`. Names of sounds are not: they are the subtitle in the language of the player, or English from `sounds/names.json`.
- `SoundPagesTest` uses the menu without a game and writes a picture of each page to `core/build/pictures/`.

## Settings screen

The screen of the first release. The settings menu replaces it.

- `SoundTree` is built once when the screen opens, from `Platform.soundIds()`: every sound that the loaded resource packs, the game and its mods define. A mod can play a sound that is not in this list; its level counts all the same, and the hooks add it to the heard sounds. A group in which only one child has something to show gives its row to that child.
- `SoundBrowser` has the three pages. The rows of Changed and Heard stay as they were when the page opened, so that no row moves under the pointer. Changed lists again when its levels change from outside the screen.
- The row "All N results" of a search holds the keys of all found sounds, and its slider, mute and reset change each of them. A group of which the search found only a part is a heading without widgets, because its level would also count for the sounds that were not found.
- `Ui.confirmButton` asks for a second click within 3 seconds. `Reset all` on the page Changed uses it.
- `SoundRow` draws a row. The ids of its widgets are `row.<index>.<part>`, and a row of the list is one step of the arrow keys.
- A preview plays at full volume without a distance, through the game, so the hooks give it its level. It is not added to the heard sounds.

## Hooks

All hooks on the sounds are optional (`require = 0`): when another mod takes a target away, the game keeps its own volume. The two that multiply the volume redirect the last call inside the method of the game, and no callback of them ends the method, so the factor of another mod at the return counts too. Of two mods that redirect the same call, Mixin takes only one, and it stops the game when a redirect that is required loses. So the mixins of the sounds have the priority 1 and always lose: the game starts, and the other mod sets the volume without the level of this one. One case still stops the game: on 1.19 and later with Mixin 0.8.5 (Forge up to 1.20.4 and old Fabric Loaders), a required `@ModifyArg` of another mod with a fixed `index` on the same `calculateVolume(float, SoundSource)` call. Mixin applies the redirect first, whose handler takes the `SoundEngine` as its first argument, and the index no longer fits. Without an index, and with the Mixin of newer Fabric Loaders, it works. Below 1.19 and on legacy the redirected call is static, so no argument moves. The handlers call `DevMode.hookRan(name)`, the harness command `hooks` writes the counters to its log, and the verdict fails a run when a counter is missing that `REQUIRED_HOOKS` in `tools/harness/verdict.py`, the only list of them, asks for.

### Modern (1.16.5 to 26.3)

`SoundEngineMixin` has three handlers:

| Handler | Where | Why |
|---------|-------|-----|
| `volumemixer$gain` | `SoundEngine.calculateVolume(SoundInstance)`, its call of `calculateVolume(float, SoundSource)`, or of `Mth.clamp` below 1.19 | The volume of a sound that plays: ticking sounds, the sliders of the game, the fades of the music. Below 1.19 also that of a new sound. |
| `volumemixer$start` | `SoundEngine.play`, after the volume of the new sound is stored in local 8 | The volume of a new sound from 1.19 on, where the game uses another overload. It also records the sound as heard, before the game skips a silent one. |
| `volumemixer$refresh` | head of `SoundEngine.tick(boolean)` | After a change, sets the volume of each channel again. The game ticks its sounds also while it is paused. |

- Local 8 needs the local variable table of `play`. The game's jars have it on every version, also as Forge and NeoForge patch them.
- A sound at 0 is skipped by `play`, except one that may start silent, such as a minecart. Music from 1.21.6 on plays silently and comes back at once.
- From 1.21.4 to 1.21.10 the factor of a music fade is not part of `calculateVolume`, and the game sends it only while it changes. A change of a level while the game holds its music lower sets the music to its level without that factor until then.
- Up to 1.21.5 the game stops the sounds at 0 when the player moves a volume slider of the game. A loop that the mod muted then ends until the game starts it again.

### Legacy (1.8.9 and 1.12.2)

`SoundManagerMixin`, one per version, has two handlers on both versions: `volumemixer$gain` on the clamp inside the method that gives each sound its volume (`getNormalizedVolume` on 1.8.9, `getClampedVolume` on 1.12.2), and `volumemixer$start` on the call of that method in `playSound`, which records the sound as heard.

- 1.8.9 takes the category of a sound from `sounds.json`, so a preview cannot ask for `MASTER`. `volumemixer$category` there leaves the slider of the category out of the volume of a preview.
- The hook of the volume is on the result and not on the volume of the `ISound`, because the game limits the result to 1 and takes the hearing distance from the volume of the `ISound`.
- `Platform.refreshVolumes()` gives each source of `SoundManager.playingSounds` its volume again, also 0. The game's own way, `setSoundLevel` of a category, stops each sound at 0, such as the loop of a minecart that stands still, and it leaves out the sounds of `MASTER`. The game still does that when the player moves one of its volume sliders.
- `SoundManager.sndSystem` has a type that is private to the package of the game, so no mixin can name it, and `Game.soundSystem` reads it by reflection.
- `SoundHandlerAccessor` reads the registry of the game for the ids, and the `SoundManager`.

## Version conditions (modern)

Stonecutter `//? if` conditions are allowed only in `modern/`, never in `core/`. Every version literal used in a Stonecutter condition must appear in the boundary table below (enforced by `python -m tools lint`).

| Boundary | Main API change |
|----------|-----------------|
| `1.17` | `InputConstants` key codes; Forge extension points |
| `1.18` | SLF4J logging; Forge `fmllegacy`/`fmlclient` packages renamed |
| `1.19` | `Component.literal`, `ConfigScreenHandler`; `SoundEngine.play` uses `calculateVolume(float, SoundSource)`; a `SimpleSoundInstance` takes a `RandomSource` |
| `1.19.3` | Harness only: `Registries`, `WorldOptions` and `WorldDataConfiguration` for a new world |
| `1.20` | `GuiGraphics` |
| `1.20.2` | `mouseScrolled` with 4 numbers; `Screen.render` draws the background |
| `1.20.3` | Harness only: `WorldOpenFlows.createFreshLevel` takes the screen; `checkForBackupAndLoad` |
| `1.20.5` | NeoForge config screen factory and `@Mod` for the client; harness: `WorldOpenFlows.openWorld` |
| `1.21` | `ResourceLocation.parse` |
| `1.21.2` | Harness only: `NativeImage.getPixel` gives ARGB; `GameRules` take the enabled features |
| `1.21.5` | Harness only: `Screenshot.takeScreenshot` gives the image to a callback |
| `1.21.9` | Input event objects; `isKeyDown` takes a `Window` |
| `1.21.10` | Harness only: `grabOrReleaseMouse` takes a `Window` |
| `1.21.11` | `Identifier`; `SoundInstance.getIdentifier` |
| `26.1` | `GuiGraphicsExtractor`, unobfuscated game |
| `26.2` | `Gui.screen`, `Gui.setScreen`; harness: `Gui.overlay`, `GameRenderer.mainRenderTarget` |
| `26.3` | SDL window and text input |
