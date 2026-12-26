# Benchmarking

Performance must be measured, not guessed. Barium 67 does not publish fabricated results.

## Comparisons

| Setup | Purpose |
| --- | --- |
| Minecraft Vanilla 26.4.1 | Baseline |
| Sodium (version matched to 26.4.x) | Competitive reference |
| Barium 67 | Candidate |

Barium 67 can load alongside Sodium, Embeddium, Rubidium, Iris, Oculus, and OptiFine in companion mode. In companion mode Barium 67 draws no terrain and starts no mesh workers, so the other renderer keeps its own FPS. Barium's frame statistics still measure the combined game, which is useful for checking that companion mode adds no slowdown. For renderer comparisons, run each terrain renderer in its own setup.

**Important:** in v0.1.0 the Barium 67 custom pipeline is an experimental **overlay**. Vanilla terrain still renders underneath, so current numbers measure instrumentation overhead plus optional overlay cost. They must not be presented as a replacement-renderer speedup. Meaningful comparisons need a release that replaces vanilla terrain.

## Controlled conditions

Keep these identical for every run:

- Minecraft version (26.4.1), world seed and world files, camera position and rotation.
- Render distance, simulation distance, graphics preset, max framerate, vsync, GUI scale.
- Resource packs, mod list (only the renderer under test differs), Java runtime and JVM flags.
- Test hardware, power plan, background load, and display resolution.

## Metrics

| Metric | Source | Notes |
| --- | --- | --- |
| Average FPS | Frame-time tracker | From total frame durations |
| 1% low FPS | Frame-time tracker | Reciprocal of the mean of the worst 1% of frame durations in the window |
| Frame time avg / p99 / max | Frame-time tracker | Milliseconds |
| World render time | Mixin around `LevelRenderer.render` | CPU submission plus backend work inside the call; not a pure GPU timer |
| Mesh build time | `MeshScheduler` | Meshing only, worker threads |
| GPU upload time | `GpuUploadQueue` | Render-thread upload path, now included in `FRAME_STATS` and CSV reports |
| Heap used / max | JVM `Runtime` | Snapshot at shutdown |
| GC count / time | `GarbageCollectorMXBean` | Snapshot at shutdown |
| GPU memory held by Barium buffers | `GlTerrainRenderer.liveGpuBytes()` | Sum of live VBO/EBO byte sizes |
| GPU timer queries | Not implemented | Would need optional timer query support |

## Session report

`BariumEngine` writes a CSV at shutdown when `writeBenchmarkReport=true` (default):

`benchmark-results/barium67-<timestamp>.csv` under the game directory (`run/benchmark-results/` in development).

The report contains mod version, backend, device, uptime, frame and world-render stats, mesh builds and average mesh time, uploads/bytes/live GPU bytes, heap used/max, and GC count/time. These are session measurements only.

## Scenarios

1. Superflat world.
2. Forest.
3. Village.
4. Mountainous terrain.
5. High chunk-loading activity.
6. Entity-heavy area.
7. Resource reload.
8. Rapid player movement.

## Procedure

1. Start with the same options and a fixed seed; warm up for at least 60 seconds in each scenario.
2. Capture at least 3 runs per setup per scenario; report median and range, not a single best run.
3. Save the full log and report the hardware, Java version, renderer versions, and settings with the result.
4. Treat differences within run-to-run variance as noise.
5. Verify visual correctness before trusting any FPS number.

## Current baseline status

No controlled Vanilla/Sodium/Barium comparison has been run yet. The `FRAME_STATS` log output and shutdown CSV report are the raw inputs for that work.

The development machine used for the initial smoke test is:

- CPU: Intel Core i5-6500 (4 cores, 3.20 GHz)
- GPU: Intel HD Graphics 530 (integrated, shared memory)
- RAM: 8 GB
- OS: Windows, Git Bash

This is a low-end integrated-GPU system, so it is useful for checking memory pressure, upload overhead, and frame-time stability rather than peak dedicated-GPU throughput.

No benchmark numbers are recorded here until an actual controlled run is completed and saved.
