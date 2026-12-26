# Barium 67 Architecture

## Scope

Barium 67 is a client-only Fabric mod for Minecraft 26.4.1. It uses OpenGL only and reuses Minecraft's existing OpenGL context and window. No native libraries, JNI, Vulkan, or DirectX code are part of Barium 67.

## Current implementation (v0.1.0)

The project is one Fabric Loom module. Packages separate responsibilities, and a single JAR is built. This was chosen instead of Gradle subprojects because Loom attaches Minecraft once per project; splitting into subprojects would add setup complexity without runtime benefit at this stage.

| Package | Responsibility | Current state |
| --- | --- | --- |
| `com.barium67` | Entrypoints, mod id, logger | Implemented |
| `com.barium67.core` | Engine lifecycle, configuration, capability detection, renderer compatibility, terrain integration, resource reload listener | Implemented |
| `com.barium67.benchmark` | Frame-time sampling, statistics, CSV session report | Implemented |
| `com.barium67.mixin.client` | Minecraft integration | Frame/world-render instrumentation and block-change notifications |
| `com.barium67.world` | Section keys/snapshots, Minecraft extractor, frustum, visibility tracker | Implemented; full-cube blocks only |
| `com.barium67.mesh` | Face culling, greedy meshing, vertex format, validation, async scheduler | Implemented |
| `com.barium67.gpu` | OpenGL buffers, upload queue, capability flags, state backup, overlay renderer | Implemented; opt-in experimental overlay |
| `com.barium67.shader` | GLSL compilation, linking, caching, include resolution, reload | Implemented |
| `com.barium67.memory` | Allocation monitor, bounded scratch pool | Implemented |
| `com.barium67.entity` | Entity visibility preparation (CPU boxes only) | Implemented; drawing stays vanilla |

## Lifecycle

```text
Fabric Loader
  -> Barium67.onInitialize()                    common entrypoint, logger
  -> Barium67Client.onInitializeClient()
       -> BariumConfig.loadOrCreate(config)      config/barium67.properties
       -> BariumEngine.create(config)            state = CREATED
       -> TerrainIntegration created
       -> register CLIENT_STARTED / CLIENT_STOPPING
       -> register ClientTickEvents.END_CLIENT_TICK
       -> register LevelRenderEvents.AFTER_RENDER_PASS
       -> register resource reload listener

Client startup (render thread)
  -> BariumEngine.onClientStarted()              capabilities probe, optional GlCapabilities
  -> TerrainIntegration.onClientStarted()        creates workers/GL objects only when
                                                 experimentalTerrainRenderer=true and OpenGL active
  -> state = RUNNING

Tick / render (render thread)
  -> Minecraft.runTick(boolean) HEAD/RETURN      frame start/end, FRAME_STATS
  -> END_CLIENT_TICK                             bounded section extraction + result polling
  -> LevelRenderer.render(...) HEAD/RETURN       camera state, world render timing, visible sections
  -> LevelRenderEvents.AFTER_RENDER_PASS         budgeted uploads + raw OpenGL overlay draw

Client stop
  -> TerrainIntegration.shutdown()               close scheduler, GPU buffers, shader programs
  -> BariumEngine.shutdown()                     final stats, CSV report, state = SHUTDOWN
```

`BariumEngine.customRenderingAllowed()` is true only when the engine is running, enabled in config, and Minecraft's active backend is OpenGL. All custom GL work is gated on this flag so vanilla stays the fallback on Vulkan or after a failure.

## Rendering pipeline (experimental overlay)

```text
Minecraft ClientLevel (render thread)
  -> MinecraftSectionExtractor.extract()         padded 18x18x18 immutable snapshot
  -> MeshScheduler.submit()                      bounded priority queue, generation IDs
  -> worker threads                              GreedyMesher + pooled MeshScratch
  -> MeshScheduler.pollResult()                  render thread, stale results dropped
  -> GpuUploadQueue.offer() / drain()            bounded, time-budgeted uploads
  -> GlTerrainRenderer.upload()                  validates mesh, creates VBO/EBO, swaps atomically
  -> GlTerrainRenderer.draw()                    after vanilla pass, state saved/restored
  -> Barium 67 GLSL shaders                      terrain, cutout, translucent
```

Vanilla terrain still draws first and stays enabled. The custom overlay draws on top, so early builds can show double geometry or z-fighting. This is expected for the experimental stage and is documented in the README.

Sections outside `extractionRadius` are removed from the scheduler, upload queue, and GPU. Client block changes mark the changed section and any touched border neighbor sections dirty, and those sections are re-extracted within the per-tick budget. Sections in range also refresh every 600 ticks as a safety net. When another renderer mod (Sodium, Embeddium, Rubidium, Iris, Oculus, OptiFine) is loaded, Barium 67 enters companion mode: it creates no mesh workers, extractor, upload queue, shaders, or GPU buffers, and keeps its overlay off. The other renderer keeps terrain rendering and its FPS. Frame timing and the shutdown benchmark report stay active.

## Threading rules

- **Render thread (client thread):** all Minecraft access, mixin callbacks, capability probing, extraction, queue polling, GL calls, buffer uploads, and draw submission.
- **Worker threads:** CPU meshing from immutable snapshots only. They never read `Level`, `BlockState`, world containers, or GL state.
- **Game state extraction:** copies blocks into primitive arrays plus a small string-free key (section coordinates and material id).
- **Result handoff:** lock-protected priority queue for work, bounded `ArrayBlockingQueue` for results, generation IDs to drop stale results.

## Integration points verified in 26.4.1

| Target | Descriptor / API | Use |
| --- | --- | --- |
| `net.minecraft.client.Minecraft#runTick` | `(Z)V` | Frame boundary on the render thread |
| `net.minecraft.client.renderer.LevelRenderer#render` | `(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;ZLnet/minecraft/client/renderer/state/level/CameraRenderState;Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;Z)V` | World render timing and camera capture |
| `LevelRenderer.visibleSections()` | visible section list | Visible section count |
| `ClientLifecycleEvents.CLIENT_STARTED` | `onClientStarted(Minecraft)` | Engine start, backend probe, integration start |
| `ClientLifecycleEvents.CLIENT_STOPPING` | `onClientStopping(Minecraft)` | Cleanup, final stats, report |
| `ClientTickEvents.END_CLIENT_TICK` | `onEndTick(Minecraft)` | Budgeted extraction and result polling |
| `LevelRenderEvents.AFTER_RENDER_PASS` | `LevelTerrainRenderContext` | Custom overlay draw after vanilla pass |
| `ResourceManagerHelper` reload listener | `IdentifiableResourceReloadListener` | Sets shader reload flag only |
| `LevelChunk#setBlockState(BlockPos, BlockState, int)` | return-level mixin | Marks the affected section and border neighbors dirty for rebuild |
| `ClientLevel.getChunkSource().getChunkNow(cx,cz)` | `ChunkSource` | Loaded chunk lookup for extraction |
| `ChunkAccess.getSections()`, `LevelChunkSection.getBlockState` | chunk section storage | Block state reads |
| `Block.isShapeFullBlock`, `BlockState.getRenderShape`, `Block.getId`, `BlockState.getMapColor`, `Level.getRawBrightness` | world APIs | Block classification and primitive attributes |

Mixin configuration: `src/main/resources/barium67.client.mixins.json`, compatibility level `JAVA_25`, `defaultRequire = 1`.

## Design decisions

- **No multi-backend abstraction.** OpenGL is the only target. Backend identification exists only to refuse unsafe GL calls when Minecraft runs Vulkan.
- **No mappings.** Minecraft 26.x is unobfuscated, so no `mappings` dependency is declared.
- **No extra libraries.** Config uses `java.util.Properties`; logging uses SLF4J from Fabric Loader; tests use JUnit 6; OpenGL uses LWJGL from Minecraft.
- **Renderer coexistence.** `RendererCompatibility` detects Sodium, Embeddium, Rubidium, Iris, Oculus, and OptiFine. Barium 67 adds no loader conflict. In companion mode it does no custom rendering, so the other renderer is unaffected. Inside Barium's own overlay path, OpenGL state is still saved and restored around uploads, removals, shader reloads, and draws.
- **Fallback first.** Failed shader compile, failed mesh validation, stale generation, missing chunks, or a GL exception leaves the vanilla path active.
- **No fabricated verification.** Build and unit tests pass; visual runtime verification and controlled benchmarks are still pending.
