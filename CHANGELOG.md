# Changelog

All notable changes to Barium 67 are recorded here.

## [0.1.3] - 2026-12-26

### Fixed

- Overlay no longer z-fights with vanilla terrain; a polygon offset makes the preview win the depth test, and the offset state is saved and restored.
- Removed unconditional depth-mask and blend resets after the overlay draw that could fight the restored OpenGL state.
- Overlay lighting now applies vertex ambient occlusion, uses a brighter minimum light so caves and night stay readable, and no longer goes near-black.
- Companion mode now logs a warning when `experimentalTerrainRenderer=true` is set while Sodium or another renderer mod is installed, so it is clear that Barium draws no terrain in that mode.

## [0.1.2] - 2026-12-26

### Changed

- Renderer coexistence is now **companion mode**. When Sodium, Embeddium, Rubidium, Iris, Oculus, OptiFine, or OptiFabric is loaded, Barium 67 keeps the other renderer active and does no custom terrain rendering: no overlay, no mesh workers, no GPU buffers, and no draw callbacks. This protects the other renderer's FPS.
- `experimentalTerrainRenderer=true` is ignored in companion mode.
- README and docs explain that Sodium and similar mods provide the FPS gain, while Barium only adds optional light statistics and benchmark reporting.

## [0.1.1] - 2026-12-26

### Added

- Mod icon: vector source `assets/barium67/icon.svg`, rendered to `assets/barium67/icon.png` (128x128) and declared in `fabric.mod.json`.
- Incremental terrain rebuilds: `LevelChunkMixin` marks the changed section and touched border neighbors dirty on client block changes.
- Renderer coexistence: `RendererCompatibility` detects Sodium, Embeddium, Rubidium, Iris, Oculus, OptiFine, and OptiFabric. Barium 67 declares no loader conflict, logs coexistence mode, keeps the other renderer active, and restores OpenGL state around uploads, removals, shader reloads, and draws.
- Unit tests for renderer-mod detection.

### Changed

- Fabric API dependency lowered to `>=0.170.0`, so it accepts `0.170.0+26.4.1` and newer without an incompatibility error.
- Documentation now describes coexistence with other renderer mods.

### Fixed

- `gradlew` executable bit in Git so the Linux CI job can run it.
- GL state is now saved and restored around GPU upload, removal, and shader reload operations, not only draw calls.

## [0.1.0] - 2026-12-26

### Added

- Fabric mod project for Minecraft 26.4.1 with Loom 1.20.2, Gradle 9.9.4, Java 25, Fabric Loader 0.20.1, and Fabric API 0.170.1+26.4.1.
- Common and client entrypoints with SLF4J logging.
- Mixin configuration for client-side instrumentation.
- `BariumEngine` lifecycle with Fabric API `CLIENT_STARTED` and `CLIENT_STOPPING` hooks.
- Runtime backend/capability detection using `RenderSystem.tryGetDevice()`, `DeviceInfo.backendName()`, and LWJGL OpenGL queries (render thread and OpenGL backend only).
- Safe fallback that disables custom rendering on Vulkan without touching vanilla behavior.
- Frame-time and world-render-time instrumentation through mixins on `Minecraft.runTick(Z)V` and `LevelRenderer.render(...)V`.
- Camera state capture from vanilla `CameraRenderState` and visible section counting via `LevelRenderer.visibleSections()`.
- Bounded `FrameTimeTracker` with average FPS, 1% low FPS, p99 and max frame time; no per-frame allocation.
- `barium67.properties` configuration with clamped values, including experimental terrain options.
- World module: `SectionKey`, `SectionSnapshot`, `SectionSnapshotBuilder`, `Frustum`, `VisibilityTracker`, and `MinecraftSectionExtractor` using real 26.4.1 world APIs.
- Mesh module: `GreedyMesher` with face culling, greedy merging, per-corner AO, material/color/light keys and SOLID/CUTOUT/TRANSLUCENT layers; 16-byte `VertexFormat`; `MeshValidator`; bounded `MeshScheduler` with camera-distance priority, generation IDs, and worker threads; `MeshScratchPool` and `AllocationMonitor`.
- Shader module: GLSL 330 terrain, cutout, translucent, and entity shaders; include resolver; compile/link cache; lazy reload on resource reload; fallback on failure.
- GPU module: `GlCapabilities`, `GlStateBackup`, `GlChunkBuffer` (VBO/EBO), `GpuUploadQueue` (bounded, time-budgeted), `GlTerrainRenderer` (upload, generation checks, state save/restore, per-layer draw).
- `TerrainIntegration`: opt-in experimental custom terrain overlay via `experimentalTerrainRenderer=true`, using `ClientTickEvents.END_CLIENT_TICK`, Fabric `LevelRenderEvents.AFTER_RENDER_PASS`, and a resource reload listener. Vanilla terrain remains enabled.
- Entity visibility preparation (`EntityVisibilityPreparer`) with tests; entity drawing stays vanilla.
- Benchmark CSV session report written at shutdown (`benchmark-results/`) with frame, world-render, mesh, upload, GPU-memory, heap, and GC data; `FRAME_STATS` extended with mesh/upload/GPU fields.
- JUnit 6 unit tests for frame statistics, config, backend classification, section keys/snapshots, frustum, visibility, greedy meshing, vertex format, mesh validation, scheduler, upload queue, benchmark report writer, shader include resolver, and entity visibility preparation.
- GitHub Actions CI for Linux and Windows, plus tag-based release workflow.
- Architecture, rendering, memory, benchmarking, and compatibility documentation.

### Known limitations

- Custom terrain rendering is an experimental opt-in overlay after the vanilla pass; it does not replace vanilla terrain and may show double geometry or z-fighting.
- Appearance is approximate: map colors instead of textures, simplified lighting, geometric AO, and simple fog.
- Only full-cube model blocks are meshed; fluids, block entities, and non-cube shapes stay vanilla.
- No block-change incremental rebuild; in-range sections refresh every 600 ticks.
- No controlled Vanilla/Sodium benchmark comparison has been run.
- Runtime visual behavior of the overlay has not yet been verified in a running client on a GPU in the development environment.
- OpenGL backend only; Minecraft 26.4 defaults to Vulkan.
