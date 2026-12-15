# Changelog

## 2026.12.1 (Forge 26.4 and NeoForge 26.4 only)

- New builds for Minecraft 26.4 on Forge 67.0.4 and NeoForge 26.4.0.19-beta. Same features and screens as 26.3; the other ten builds are unchanged.
- 26.4 changes handled: screens draw with `extractRenderState(graphics)` (the mouse position and frame time come from the graphics object, not arguments), the fluid sprite is drawn with `GuiPipeline.TEXTURED`, and the NeoForge overlay layer registers through `RegisterHudLayersEvent`.
- The `smwti-api` jars for 26.4 publish with the release like the other versions.


## 2026.11.7 (all ten builds)

- Everything that is a setting now lives in the loader's own config. The choices for the settings other mods add, and the list of blocks and entities you hid, moved from `config/smwti-options.json` and `config/smwti-hidden.json` to `config/smwti-options.toml` (Forge and NeoForge config, with comments). Their number is not known when the loader builds the config, so each choice is one `"namespace:path=value"` line in a list.
- Migration: the first time `smwti-options.toml` does not exist and `smwti-options.json` does, the old values are imported exactly (renamed keys do not exist, every release wrote the same format; unknown ids are kept). The new file is written and read back first; then `smwti-options.json` is moved to `smwti-options.json.back` (a first line says where and why it migrated, then the exact original bytes; `.back2`, `.back3` if one exists, never overwritten) and the original is removed only after the backup is checked. A broken or partly readable file stays where it is with no backup: the readable values are imported, the rest use their defaults, and the log says why. `smwti-hidden.json` is read once and never changed. `smwti-client.toml` is unchanged.
- No setting or screen was added or changed.

## 2026.11.6 (all ten builds)

- Removed the hint text. The position screen no longer draws "Drag the panel where you want it" (`smwti.position.hint`), and the hidden-things screen no longer draws "Nothing is hidden." when the list is empty (`smwti.hidden.none`). The code that drew them and the language keys are gone. Overlay lines, settings names and key names are unchanged.
- ModJS client scripts get an optional `SMWTI` global: add a line to a block or entity (`addBlockLine`, `addEntityLine`), rename (`renameBlock`, `renameEntity`), hide (`hideBlock`, `hideEntity`) and read the lines for what the crosshair is on (`lookedAtLines`). Nothing loads without ModJS. See `docs/scripting.md`.

## 2026.11.5 (Forge and NeoForge 26.3 only)

- Fixed: dragging the overlay panel in the position screen did nothing on Minecraft 26.3. Minecraft 26.3 renumbered the mouse buttons (left is now 1, middle 2, right 3), and the mod still compared clicks against 0 and 1. The other eight builds are unchanged.

## 2026.11.4 (NeoForge 1.20.1 only)

Fixes the NeoForge 1.20.1 jar, which crashed a real game. The other nine builds are unchanged (Forge 1.20.1 stays at 2026.11.2).

- NeoForge 1.20.1: the jar was built with NeoGradle 7, which leaves Minecraft's development names in the jar. A development run hides that, but a real Forge or NeoForge 1.20.1 game only knows Forge's own names and would stop with `NoSuchFieldError` or `NoSuchMethodError`. The module now builds with ForgeGradle against Forge 47.1.47 and reobfuscates the jar to those names (467 Forge-name references in the class files, none before). The mod class has the plain Forge 47 constructor.
- Loaded in a real Forge 47.4.28 install and a real NeoForge 47.1.106 install: `Show Me What This Is loaded (Forge 1.20.1)` and the main menu was reached with no linkage errors.

## 2026.11.3

Adds Minecraft 26.2 and 26.3 for Forge and NeoForge, so SMWTI now comes for 26.3, 26.2, 26.1.2, 1.21.1 and 1.20.1. The six older builds are unchanged and stay at 2026.11.2. Each new build was run in a client and checked on a block, an entity, a fluid and a dropped item.

- 26.2 and 26.3 renamed several client calls (screen, toasts, chat, HUD hiding, flat world presets); 26.3 also changed key types, sign text access and the NeoForge config types. SMWTI follows them.

## 2026.11.2

Adds NeoForge builds and Forge 1.20.1 and NeoForge 1.20.1, so SMWTI now comes for Forge and NeoForge on 26.1.2, 1.21.1 and 1.20.1. Every build was run in a client and checked on a block, an entity, a fluid and a dropped item.

- Dropped items now show in the overlay (name, enchantments, attack lines); the game never lets the crosshair pick them, so SMWTI looks for them along the look ray. Item frames show their item's enchantments too.
- The block id, block state and entity id lines are readable now (they were dark gray on the dark panel and the colon in `minecraft:stone` disappeared).
- A line position this version does not know (from a mod built for a newer SMWTI) falls back to the body instead of breaking the whole reply.
- NeoForge 1.21.1: the fluid name now comes from the supported call.
- Unit tests for the line codec and the tooltip API.

## 2026.11.1

First version, for Forge 26.1.2 and 1.21.1 (the 1.21.1 build has no shelf lines, and paintings take their title and artist from the game's language file).

- The overlay: the icon, name and mod of the block or entity you look at, with lines from mods and from SMWTI itself, a tool badge beside the name (a green check when you hold the right tool, a red cross when the block gives no drops without it), item stacks as icons with counts, bars, and the long form while sneaking.
- Vanilla lines for plant growth, redstone power, composters, cauldrons, hives, furnaces, brewing stands, spawners, beacons, jukeboxes, lecterns, signs, shelves, heads, campfires, enchanting power, locked hoppers, unstable TNT, waxed blocks, armor, effects, riders, horses, villagers, pets, young animals and eggs, item frames, paintings, display entities, dropped items, and the inventory, tanks and energy of any block that exposes them.
- Themes (dark, light, vanilla, clear, modern), opacity, size, drag-and-drop placement with snapping, hold-to-show, compact mode, a hide key and list, fluids as targets.
- A plugin system (`@SmwtiPlugin`) and a public API for other mods; resource packs can add themes and hide, rename or add lines; a server config for reach, private inventories and a blacklist.
