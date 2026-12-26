# Barium 67

Barium 67 is a custom OpenGL rendering engine for **Minecraft: Java Edition 26.4.1** on **Fabric**.
The goal is stable frame times, lower CPU and memory overhead, and fewer unnecessary GPU operations.
It is not a settings-only optimization mod.

The mod icon is made from a vector source, [icon.svg](src/main/resources/assets/barium67/icon.svg), rendered to [icon.png](src/main/resources/assets/barium67/icon.png) at 128x128.

| Component | Version |
| --- | --- |
| Minecraft | 26.4.1 |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.170.1+26.4.1 |
| Fabric Loom | 1.20.2 |
| Gradle | 9.9.4 |
| Java | 25 (Temurin), release target 25 |
| Graphics API | OpenGL only |

## Current status: v0.1.3, custom OpenGL pipeline as an opt-in overlay

Barium 67 now contains a working custom rendering pipeline in code: world extraction, greedy meshing on worker threads, GLSL shaders, OpenGL VBO/EBO uploads, and raw OpenGL draw submission. The complete list:

- Fabric client mod with main and client entrypoints, Mixin configuration, and logging.
- Engine lifecycle (`CREATED` -> `RUNNING` -> `SHUTDOWN`) driven by Fabric API client lifecycle events.
- Runtime backend and OpenGL capability detection through Minecraft's existing context (RenderPearl `GpuDevice`).
- Frame-time, world-render-time, camera-state, and visible-section instrumentation.
- `BariumEngine` writes a session benchmark CSV to `benchmark-results/` at shutdown (frame timings, world-render timings, mesh and upload timings, heap, GC counts).
- World module: immutable 16x16x16 section snapshots with 1-block padding, frustum culling, and visibility tracking.
- Mesh module: face culling, greedy meshing, per-vertex ambient occlusion, solid/cutout/translucent layers, material and color keys, mesh validation, pooled scratch buffers, and a bounded async scheduler with priority by camera distance and generation IDs.
- Shader module: GLSL 330 terrain, cutout, translucent, and entity programs with include resolution, cached compilation, and reload on resource reload.
- GPU module: OpenGL buffer objects, a bounded upload queue with a per-frame time budget, state save/restore around draws, and an overlay renderer.
- Experimental terrain overlay: opt-in via `experimentalTerrainRenderer=true`. It extracts nearby full-cube sections with Minecraft 26.4.1 APIs, meshes them asynchronously, and draws them with Barium 67's own shaders and buffers **after the vanilla render pass**. Vanilla terrain stays enabled underneath. This is an end-to-end preview of the custom pipeline, not a replacement for vanilla terrain yet.
- Entity visibility preparation (`EntityVisibilityPreparer`) computes frustum and distance visibility of entity boxes on the CPU; entity drawing stays vanilla.
- Unit tests and GitHub Actions CI (Linux and Windows) plus a tag-based release workflow.

### Honest limitations

- **Experimental overlay only.** Vanilla terrain, entities, and block entities still render. Barium 67 does not replace vanilla terrain yet, so this release is not expected to be faster than vanilla and should not be benchmarked as a replacement renderer.
- **Full-cube blocks only.** Fluids, block entities, non-model render shapes, and non-cube shapes (stairs, slabs, fences, plants, doors) are classified `UNSUPPORTED` and stay on the vanilla path.
- **Approximate appearance.** Textures use the block's map color, not the real texture atlas. Lighting uses raw block brightness and directional vertex lighting, not vanilla's full light pipeline. Ambient occlusion is computed geometrically. Custom fog is simple distance fog.
- **Incremental rebuilds plus periodic refresh.** Client block changes mark the affected section (and border neighbor sections) dirty through a `LevelChunk` mixin, and dirty sections are re-extracted within the per-tick budget. In-range sections also refresh every 600 ticks as a safety net. Unloaded changes outside the candidate radius wait for entry into range.
- **Runtime verification pending.** The modules compile and pass unit tests. The overlay has not yet been visually verified on a GPU in this environment. Keep `experimentalTerrainRenderer=false` unless you are testing it.
- **No benchmark comparison against Vanilla or Sodium has been run.** See [docs/BENCHMARKING.md](docs/BENCHMARKING.md).
- **Do not test the overlay while Sodium or another renderer mod is installed.** Remove them first or use a separate game folder. Barium draws no terrain in companion mode.

## Compatibility with Sodium and other renderer mods

Barium 67 works alongside Sodium, Embeddium, Rubidium, Iris, Oculus, and OptiFine. It does not declare a loader conflict with them.

- **Companion mode:** when one of these mods is present, that mod keeps terrain rendering. Barium 67 turns off its overlay, mesh workers, and GPU buffers. It adds no duplicate terrain and no extra render work, so it does not lower the other mod's FPS. **Barium draws no terrain in this mode.** Setting `experimentalTerrainRenderer=true` does nothing while Sodium and friends are installed; the log shows a warning.
- **What Barium still does:** light frame statistics (`FRAME_STATS`) and the shutdown benchmark report stay active. You can turn them off with `frameInstrumentation=false` and `writeBenchmarkReport=false` for zero Barium work.
- **No FPS gain from Barium in companion mode:** Sodium and similar mods provide the FPS gain. Barium does not claim to make them faster. Do not run two terrain renderers at once.
- **Without other renderers:** `experimentalTerrainRenderer=true` enables Barium 67's own experimental overlay. It is off by default.
- **Iris/Oculus shader packs:** Barium's overlay never runs when Iris or Oculus is present, so shader packs are not disturbed.
- Other mods that only add blocks, items, or entities are allowed.
- See [docs/COMPATIBILITY.md](docs/COMPATIBILITY.md) for details.

## Important: OpenGL only

Minecraft 26.4 made **Vulkan the default graphics backend**, with OpenGL as a fallback when Vulkan 1.2 is not supported.
Barium 67 uses only OpenGL and needs Minecraft's existing OpenGL context.
If Minecraft runs on Vulkan, Barium 67 does not make OpenGL calls and does not change rendering.

To use the OpenGL path, set **Video Settings -> Graphics API -> OpenGL** and restart the game.
If OpenGL is not available on your system, Barium 67 stays in safe mode.

## Build

Requirements: JDK 25 and Git. The Gradle wrapper downloads Gradle into the user Gradle cache, outside the project.

```bash
./gradlew build
```

On Windows:

```bat
gradlew.bat build
```

Output: `build/libs/barium67-0.1.3.jar`.

Run the unit tests:

```bash
./gradlew test
```

Run the development client:

```bash
./gradlew runClient
```

The development client uses the `run/` directory (ignored by Git). The mod writes its config to `run/config/barium67.properties`.

## Install

1. Install Fabric Loader 0.20.1 for Minecraft 26.4.1.
2. Put Fabric API 0.170.0+26.4.1 or newer and `barium67-0.1.3.jar` into the mods folder. For Sodium to give its FPS gain, also put Sodium for 26.4.1 in the mods folder.
3. Start Minecraft, set Graphics API to OpenGL, and restart.

## Configuration

`config/barium67.properties` is created on first launch:

| Key | Default | Meaning |
| --- | --- | --- |
| `enabled` | `true` | Master switch for Barium 67 features. `false` keeps vanilla behavior. |
| `frameInstrumentation` | `true` | Record frame time, world render time, camera and visible sections. |
| `logIntervalSeconds` | `10` | Seconds between `FRAME_STATS` log lines (clamped to 1..3600). |
| `frameWindow` | `4096` | Number of samples in the rolling statistics window (clamped to 64..65536). |
| `experimentalTerrainRenderer` | `false` | Enable the experimental custom terrain overlay. Needs OpenGL backend and no other renderer mod. Ignored in companion mode. |
| `extractionRadius` | `2` | Chunk radius around the camera to extract (clamped to 1..8). |
| `extractionBudgetSections` | `2` | Maximum sections extracted per client tick (clamped to 1..64). |
| `writeBenchmarkReport` | `true` | Write a benchmark CSV at shutdown to `benchmark-results/`. |

Example log line:

```text
FRAME_STATS[interval] backend=OpenGL frames=4096 avg_fps=... low_1pct_fps=... avg_ms=... p99_ms=... max_ms=... world_render_avg_ms=... world_frames=... visible_sections=... camera=[x,y,z] rot=[pitch,yaw] mesh_avg_ms=... upload_avg_ms=... uploads=... live_gpu_kb=...
```

These lines are measurements of the current session. They are not a comparison against Vanilla or Sodium.

## Project layout

```text
src/main/java/com/barium67/
  Barium67.java              common entrypoint
  Barium67Client.java        client entrypoint, events, resource reload listener
  core/                      engine, config, capabilities, terrain integration
  world/                     section snapshots, Minecraft extractor, frustum, visibility
  mesh/                      greedy mesher, vertex format, validation, scheduler, pooling
  shader/                    GLSL loading, includes, compile/link cache
  gpu/                       OpenGL buffers, capability flags, state backup, upload queue, renderer
  memory/                    allocation monitor and scratch pool
  entity/                    entity visibility preparation
  benchmark/                 frame statistics and benchmark CSV report
  mixin/client/              instrumentation mixins (no visual changes)
src/main/resources/assets/barium67/shaders/  GLSL 330 shaders
src/test/java/com/barium67/ JUnit 6 unit tests
docs/                        architecture and compatibility notes
.github/workflows/           CI and release workflows
```

## Roadmap

| Phase | Scope | Status |
| --- | --- | --- |
| 1 | Foundation: Gradle, Loom, entrypoints, Mixin, logging, launch | Done (build verified) |
| 2 | Rendering integration: camera state, visible sections, frame timing, vanilla preserved | Done |
| 3 | Mesh engine: face culling, greedy meshing, vertex/index generation, tests | Done (unit tested) |
| 4 | OpenGL renderer: VBO/EBO, GLSL shaders, uploads, draw submission, fallback | Done as opt-in overlay |
| 5 | Performance: async meshing, priority scheduling, bounded queues, scratch pooling, memory monitoring | Done (incremental block-change rebuilds and profiler tuning remain) |
| 6 | Visual compatibility: AO, color, cutout, translucent, simple fog, resource reload, entity visibility prep | Partial; texture atlas, full lighting, entities/block entities not replaced |
| 7 | Benchmarks, leaks, reloads, v0.1 release | Partial; CSV report and FRAME_STATS exist, Sodium companion mode is implemented, full Vanilla/Sodium comparison and visual runtime verification pending |

## Documentation

- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)
- [docs/RENDERING.md](docs/RENDERING.md)
- [docs/MEMORY.md](docs/MEMORY.md)
- [docs/BENCHMARKING.md](docs/BENCHMARKING.md)
- [docs/COMPATIBILITY.md](docs/COMPATIBILITY.md)
- [CHANGELOG.md](CHANGELOG.md)

## License

MIT. See [LICENSE](LICENSE).
