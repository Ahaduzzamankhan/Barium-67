# Memory and CPU Notes

## Priorities

1. Correctness.
2. Stable frame times.
3. Low steady-state allocation rate.
4. Bounded memory use.
5. Only add pooling when measurement shows a benefit.

## Current memory behavior (v0.1.0)

- **Config:** loaded once at client entrypoint from `config/barium67.properties`; saved only when the file does not exist.
- **Frame tracker:** `FrameTimeTracker` owns one `long[]` ring buffer per tracked series (`frameWindow` samples, default 4096). `addFrame(long)` writes into the array and performs no allocation. Two series exist: frame time and world-render time.
- **Reporting:** `snapshot()` allocates a copy of the window for sorting, but it runs only once per `logIntervalSeconds` (default 10 seconds) and at shutdown, not per frame.
- **Capabilities:** one immutable `BariumCapabilities` record created at client start.
- **Engine state:** no per-frame collections; camera position/rotation are stored in primitive fields.
- **Mixin hooks:** call existing methods and read fields; they do not allocate containers.
- **Section snapshots:** each `SectionSnapshot` is a padded 18x18x18 `BlockKind[]` plus material `int[]` (about 2.6 KiB), plus 16x16x16 color and light arrays (about 2 KiB) and a key. Workers only receive these immutable arrays. Finished results are held in a bounded result queue.
- **Mesh scheduler:** pending queue capped at 512 tasks, result queue at 1024 results. Workers share a `MeshScratchPool` (2 scratch buffers per worker) to reuse greedy-mask and vertex/index builders.
- **Upload queue:** capped at 256 finished meshes. Uploads run with a 2 ms per-frame budget and at most 8 uploads per frame.
- **GPU buffers:** one VBO/EBO pair per non-empty layer per loaded section. Buffers are freed on section removal, world change, and shutdown on the render thread.
- **Overlay world data:** at most sections inside `extractionRadius` (default 2 chunks, 5x5x3 = 75 sections max at default settings) are tracked. `lastExtractedTick` is bounded by that set and pruned every second.
- **Allocation monitor:** lock-free counters only; no allocation on hot paths.
- **Benchmark report:** built once at shutdown; allocates small objects and the CSV string at that point only.

Estimated steady-state overhead from instrumentation is two ring buffers of `8 * frameWindow` bytes each (64 KiB total at the default 4096 samples), plus report-time temporary arrays. The experimental overlay adds bounded scheduler/upload buffers and GPU buffer memory proportional to loaded sections in radius.

## Rules

- Do not retain section data after unload; GPU buffers are removed when a section leaves the candidate radius and on world change.
- Do not grow queues without bound; scheduler, result, and upload queues have fixed capacities.
- Do not allocate on the render thread per frame in steady state. The overlay currently creates one small `TerrainRenderParams` record per draw frame; this is a known minor allocation to remove later.
- Do not claim allocation or memory improvements without measurements. No performance measurements against Vanilla or Sodium have been published for v0.1.0.
