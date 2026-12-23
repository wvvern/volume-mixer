# Changelog

## 0.1.2+mc26.4

Compatibility release for Minecraft 26.4 and 26.4.1 on Fabric and NeoForge. Older Minecraft versions are unchanged from `v0.1.2`.

- compat: Support Minecraft 26.4 and 26.4.1 on Fabric and NeoForge (Vulkan and OpenGL)

## 0.1.2

- fix: Replace JMX cross-mod menu sharing with Fabric `ObjectShare`, Mixin `IGlobalPropertyService`, and legacy `Launch.blackboard`, remove reflective `GuiGraphics` field lookup in favor of a Mixin accessor, store the bundled settings-ui font table uncompressed, and align `26.1+` mixin compatibility level to `JAVA_25`
- refactor: Simplify mix lookup, catalog, key matching, config, and JSON helpers with zero behavior changes

## 0.1.1

- feat: Refresh the in-game settings menu with Frosted Studio Glass styling across all six themes, brighter top borders, and proportional slider knobs
- feat: Use a dedicated stop icon for the active sound preview stop button
- fix: Harden settings menu keyboard navigation, text selection/clipboard/undo editing, popup focus handling, and disabled control state

## 0.1.0

First release.

- feat: Set the volume of any sound from 0% to 100%, or mute it, across vanilla, mods, resource packs, and servers
- feat: Adjust whole sound groups such as footsteps or music while keeping per-sound overrides
- feat: Browse the last 100 played sounds or search all sounds by ID, name, or subtitle
- feat: Preview any sound directly from the menu
- feat: Open settings with `F9`, Mod Menu, or the mods list; changes apply immediately to playing sounds
- feat: Toggle Volume Mixer on and off with a configurable keybind
- feat: Configure wildcard groups such as `entity.zombie.*` or `create:*` in `config/volumemixer/config.json`, hot-reloaded within a second
- compat: Supports the Minecraft versions and loaders listed in the README with no loader API required
