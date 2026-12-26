# Compatibility

## Verified target versions

Checked on 2026-12-26 against Fabric meta, Maven metadata, the Fabric example mod `26.4.1` branch, and Minecraft 26.4.1 JAR metadata:

| Item | Version / value |
| --- | --- |
| Minecraft Java Edition | 26.4.1 (released 2026-12-17, data version 5141, resource pack format 104.0) |
| Required Java | Java SE 25; mod compiled with `--release 25` |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.170.1+26.4.1 |
| Fabric Loom | 1.20.2 (`net.fabricmc.fabric-loom`) |
| Gradle wrapper | 9.9.4 |
| Mappings | None; Minecraft 26.x ships unobfuscated and uses Mojang names. No Yarn build exists for 26.4.1. |
| Mixin compatibility level | `JAVA_25` |

Yarn metadata for 26.4.1 returned an empty list, and Fabric's 26.4 notes confirm the move to Mojang names. A `mappings` dependency must not be added.

## Minecraft 26.4 rendering compatibility facts

- **Vulkan is the default backend in 26.4.** OpenGL remains as a fallback when Vulkan 1.2 is unavailable. Barium 67 supports only OpenGL and disables custom rendering when Vulkan is active.
- Raw OpenGL must run on the render thread with Minecraft's OpenGL context active.
- `GlStateManager` is per-device rather than static. Barium 67 uses raw LWJGL calls and its own `GlStateBackup`, not removed static patterns.
- `RenderPipeline` moved to `com.mojang.blaze3d.pipeline`; pipeline compilation goes through RenderPearl.
- Block entity, entity, and menu screen registries moved to `BuiltInClientRegistries`. Fabric removed `BlockEntityRendererRegistry`, `EntityRendererRegistry`, and `PoiHelper` in 26.4. Barium 67 does not register these.
- `SoundType` was removed in 26.4; not used by Barium 67.
- Fabric API's `LevelRenderEvents` separates extraction and drawing, and drawing callbacks document OpenGL support. Barium 67 uses `AFTER_RENDER_PASS`.

## Client compatibility

- **Environment:** client only. The mod does not add server-side rendering behavior.
- **Resource packs:** vanilla rendering is untouched by default. Barium 67's own shaders are loaded from mod resources; a client resource reload sets a flag that clears the shader cache on the render thread. Packs cannot currently override Barium 67 shaders.
- **Modded block models and geometry:** not supported by the overlay. Modded blocks that are not full cubes with `RenderShape.MODEL` are classified `UNSUPPORTED` and stay on the vanilla path. Modded full cubes with custom baked geometry are approximated as cubes.
- **Sodium and other renderer mods:** Barium 67 works alongside Sodium, Embeddium, Rubidium, Iris, Oculus, and OptiFine. It declares no loader conflict. At startup it detects these mod IDs and enters **companion mode**: the other renderer keeps terrain rendering, and Barium 67 disables its terrain overlay, mesh workers, GPU buffers, and draw callbacks. Barium 67 therefore adds no duplicate geometry and no render-thread work beyond light frame timing and optional shutdown reporting. `experimentalTerrainRenderer=true` is ignored in companion mode. Iris/Oculus shader packs are not disturbed. For clean benchmarks, run each renderer in its own setup.
- **World edits:** client block changes mark the changed section and touched border neighbor sections dirty, and they rebuild within the extraction budget. In-range sections also refresh every 600 ticks. Edits outside the extraction radius are picked up when the section enters range.
- **World changes:** scheduler, upload queue, GPU buffers, and candidate lists are cleared and rebuilt when the client level changes.

## Known limitations

- Custom rendering exists only on the OpenGL backend and is off by default (`experimentalTerrainRenderer=false`).
- The custom renderer is an overlay after the vanilla pass; vanilla terrain still renders.
- Fluids, block entities, non-cube shapes, and non-MODEL render shapes are unsupported by the custom overlay.
- Entity visibility preparation is CPU-only; entity rendering is vanilla.
- The mixins target exact 26.4.1 descriptors; other Minecraft versions are unsupported.
- The mod builds and unit tests pass. Runtime visual behavior of the experimental overlay has not been verified on a GPU in the development environment.
