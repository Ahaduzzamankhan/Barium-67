# Rendering Notes (Minecraft 26.4.1)

These findings come from inspecting the actual Minecraft 26.4.1 merged JAR, Fabric API 0.170.1+26.4.1, and the Barium 67 implementation.

## Graphics backend

- Minecraft 26.4 made **Vulkan the default backend** and keeps **OpenGL as a fallback** when Vulkan 1.2 is not supported.
- Minecraft's renderer uses `com.mojang.renderpearl` instead of direct static OpenGL wrappers.
- Backends implement `com.mojang.renderpearl.api.device.GpuBackend`:
  - `GlBackend` returns backend name `"OpenGL"`.
  - `VulkanBackend` is the Vulkan implementation.
- `RenderSystem.tryGetDevice()` returns the active `GpuDevice`; `getDeviceInfo()` gives `backendName()`, `name()`, `vendorName()`, `driverInfo()`, and `type()`.
- `GlDevice` checks for OpenGL 3.3 minimum and detects ARB extensions such as `GL_ARB_buffer_storage`, `GL_ARB_direct_state_access`, `GL_ARB_draw_indirect`, `GL_ARB_multi_draw_indirect`, and `GL_ARB_base_instance`.

### Barium 67 rule

Barium 67 is OpenGL-only. Capability probing checks `backendName` first and calls LWJGL `GL11` queries only when `DeviceInfo.backendName()` equals `"OpenGL"` (case-insensitive) and execution is on the render thread.

On any other backend, Barium 67 records the backend, logs a warning, keeps `customRenderingAllowed()` false, and leaves vanilla rendering untouched.

## Render extraction architecture

Minecraft 26.4 separates extraction from drawing:

- `GameRenderer.extract(...)` and `LevelRenderer.render(GraphicsResourceAllocator, boolean, CameraRenderState, GpuBufferSlice, boolean)`.
- `LevelRenderState` holds `cameraRenderState` and other extracted state.
- `CameraRenderState` contains `pos`, `xRot`, `yRot`, `initialized`, `projectionMatrix`, `viewRotationMatrix`, `fogData`, `depthFar`, and the cull frustum.
- `LevelRenderer.visibleSections()` returns current visible sections.

## Fabric API rendering events

Fabric API 0.170.1+26.4.1 exposes `net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents` with extraction and drawing callbacks. Drawing callbacks support OpenGL calls.

Barium 67 uses `AFTER_RENDER_PASS` with `LevelTerrainRenderContext` to draw the experimental custom overlay after the vanilla pass. Camera matrices come from `levelState().cameraRenderState`.

## Barium 67 shaders and buffers

Resources under `src/main/resources/assets/barium67/shaders/`:

- `terrain.vert` + `terrain.frag` (solid)
- `terrain.vert` + `cutout.frag`
- `terrain.vert` + `translucent.frag`
- `entity.vert` + `entity.frag` (compiled on demand; entity drawing is not replaced yet)
- `common/lighting.glsl`, `common/fog.glsl`, `common/materials.glsl`

`ShaderIncludeResolver` resolves `#include "common/..."` lines. `ShaderProgram` compiles/links GLSL 330 core with explicit attribute locations. `ShaderManager` caches one program per variant, refuses to compile off the render thread or on non-OpenGL backends, and clears the cache on a resource reload flag (applied on the render thread).

Vertex format is 16 bytes per vertex: packed position and normal/AO, UV and tile/material index, ARGB color, and light/shade/flags. Meshes carry per-layer vertex and index arrays. `GlChunkBuffer` uploads them as VBO/EBO pairs and draws indexed triangles.

`GlTerrainRenderer` validates every mesh before upload, keeps the previous GPU mesh if a new upload fails, rejects older generations, and saves/restores a conservative set of GL state around draws (`GlStateBackup`).

## Mesh pipeline

`MinecraftSectionExtractor` copies loaded chunks into a padded 18x18x18 `SectionSnapshot` (16x16x16 center plus a 1-block border). Classification:

| Block state | Kind | Handled by custom overlay |
| --- | --- | --- |
| Air | AIR | No geometry |
| Block entity, fluid, non-MODEL render shape, non-full-cube shape | UNSUPPORTED | No; vanilla only |
| `isSolidRender()` full cube | SOLID | Yes |
| `HalfTransparentBlock` full cube | TRANSLUCENT | Yes, blended |
| Other model full cube | CUTOUT | Yes, alpha-tested |

`GreedyMesher` culls faces against opaque neighbors, merges coplanar faces with matching material, color, light, and AO, writes vertices with per-corner ambient occlusion, and splits output into SOLID, CUTOUT, and TRANSLUCENT layers.

## Known limitations in this release

- The overlay does not replace vanilla terrain; both draw, so double geometry and z-fighting can appear.
- Appearance is approximate: map colors instead of textures, raw block brightness/directional lighting, geometric AO, simple distance fog.
- Block-change rebuilds come from a `LevelChunk.setBlockState` mixin. In-range sections also refresh every 600 ticks. Work outside `extractionRadius` is ignored until the section enters range.
- No texture atlas binding, biome tinting, or vanilla-compatible lighting model yet.
- Entities, block entities, particles, sky, and weather stay vanilla. `EntityVisibilityPreparer` only prepares CPU visibility boxes.
- OpenGL capability flags are queried, but optional fast paths (persistent mapping, indirect/multi-draw) are not used yet.
- Visual behavior of the overlay has not yet been verified in a running client on a GPU. The default safe mode has been verified to start on an OpenGL client; only compilation and unit tests cover the overlay path.
