# Languages (语言)

[EN/English](https://lyuwenhan.github.io/extensions/minecraft-java/seedgen/README/README.html)|[ZH-CN/简体中文](https://lyuwenhan.github.io/extensions/minecraft-java/seedgen/README/README_ZH-CN.html)

# Seedgen

A client-side Fabric mod that locally generates vanilla terrain from a known world seed without asking the server to load or generate every source chunk.

Supported mods: [Voxy](https://modrinth.com/mod/voxy), [Xaero's World Map](https://modrinth.com/mod/xaeros-world-map), [JourneyMap](https://modrinth.com/plugin/journeymap).

> [!IMPORTANT]
> Multiplayer generation requires the exact world seed. A wrong seed produces terrain that does not match the server. Due to [MC-55596](https://bugs.mojang.com/browse/MC/issues/MC-55596), generated features such as trees may be inconsistent with the server even when the seed is correct.

## Commands

Omit an optional argument to read the current value.

| Command | Description |
| --- | --- |
| `/seedgen status` | Show generation status for the current world. |
| `/seedgen enable [true\|false\|toggle]` | Enable or disable generation for this server or singleplayer save. |
| `/seedgen isolation [true\|false\|toggle]` | Control seed isolation on this multiplayer server. |
| `/seedgen allowmismatchedseed [true\|false\|toggle]` | Globally allow generation with a seed that mismatches the server hash. Defaults to off. |
| `/seedgen seed [seed]` | View the current seed or set it in multiplayer. Supports numeric and text seeds. |
| `/seedgen seed unset` | Clear the stored server seed and, with isolation enabled, the current hash's seed. Preserves other generation options and other hash entries. |
| `/seedgen world info` | Show the current world generation settings. |
| `/seedgen world type [type]` | View or set the multiplayer world preset. Omit the argument or press Tab after a space to see the supported types. |
| `/seedgen world structures [true\|false\|toggle]` | View or control structure generation. |
| `/seedgen world generator` | Show the current generator settings JSON. |
| `/seedgen world generator set <json>` | Store a JSON object as a compact string. |
| `/seedgen world generator reset` | Restore the generator settings to `{}`. |
| `/seedgen world reset` | Reset all generation settings and clear the seed. |
| `/seedgen radius [value]` | Control the radius in chunks. Defaults to `64`, with a minimum of `1`. |
| `/seedgen threads [value]` | Set the worker count between `1` and `256`. Defaults to `32`. |
| `/seedgen progress [true\|false\|toggle]` | Control the progress boss bar. Defaults to off. |
| `/seedgen generateforfreecam [true\|false\|toggle]` | Generate around the current camera. Defaults to off. |
| `/seedgen generateforworldmapcenter [true\|false\|toggle]` | Generate around the center of the open Xaero or JourneyMap full-screen map. Defaults to off. |

The global `allowMismatchedSeed` option defaults to `false`. A mismatch blocks generation and shows a red error with instructions. When the option is enabled, a yellow warning recommends changing the seed and generation can continue. Seed isolation still requires a configured seed for the current hash.

## Supported Versions

- Minecraft 26.3
- Fabric Loader 0.19.5+
- Fabric API 0.160.5+
- Java 25
- Voxy (Optional)
- Xaero's World Map (Optional)
- JourneyMap (Optional)

## License

MIT
