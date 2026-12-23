# What changed in which Minecraft version

| Boundary | Main API change |
|----------|-----------------|
| `1.17` | Forge extension points; harness: `InputConstants` codes |
| `1.18` | SLF4J logging; Forge `fmllegacy`/`fmlclient` packages renamed |
| `1.19` | `Component.literal`, `ConfigScreenHandler`; `SoundEngine.play` uses `calculateVolume(float, SoundSource)`; a `SimpleSoundInstance` takes a `RandomSource` |
| `1.19.3` | Harness only: `Registries`, `WorldOptions` and `WorldDataConfiguration` for a new world |
| `1.20.3` | Harness only: `WorldOpenFlows.createFreshLevel` takes the screen; `checkForBackupAndLoad` |
| `1.20.5` | NeoForge config screen factory and `@Mod` for the client; harness: `WorldOpenFlows.openWorld` |
| `1.21` | `ResourceLocation.parse` |
| `1.21.2` | Harness only: `NativeImage.getPixel` gives ARGB; `GameRules` take the enabled features |
| `1.21.5` | Harness only: `Screenshot.takeScreenshot` gives the image to a callback |
| `1.21.6` | `GuiGraphics.guiRenderState` accessor for the settings menu |
| `1.21.9` | Harness only: input event objects |
| `1.21.10` | Harness only: `grabOrReleaseMouse` takes a `Window` |
| `1.21.11` | `Identifier`; `SoundInstance.getIdentifier` |
| `26.1` | `LocalPlayer.sendOverlayMessage`, unobfuscated game |
| `26.2` | Harness only: `Gui.screen`, `Gui.setScreen`, `Gui.overlay`, `GameRenderer.mainRenderTarget` |
| `26.3` | NeoForge splits `SoundEngine.play` into `playWithoutEvent`; harness: SDL window and text input |
| `26.4` | Harness only: `KeyEvent` adds `repeat` flag |
