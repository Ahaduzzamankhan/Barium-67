package com.barium67.memory;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Lightweight counters for engine-side allocation and transfer activity. Values are
 * diagnostics, not a replacement for a profiler or JVM GC logs.
 */
public final class AllocationMonitor {
	private static final AllocationMonitor INSTANCE = new AllocationMonitor();

	private final AtomicLong sectionsExtracted = new AtomicLong();
	private final AtomicLong meshBuilds = new AtomicLong();
	private final AtomicLong uploads = new AtomicLong();
	private final AtomicLong bytesUploaded = new AtomicLong();
	private final AtomicLong gpuBuffersCreated = new AtomicLong();
	private final AtomicLong gpuBuffersDestroyed = new AtomicLong();
	private final AtomicLong gpuBytesAllocated = new AtomicLong();
	private final AtomicLong gpuBytesReleased = new AtomicLong();
	private final AtomicLong droppedResults = new AtomicLong();

	public static AllocationMonitor get() {
		return INSTANCE;
	}

	public void recordSectionExtracted() {
		sectionsExtracted.incrementAndGet();
	}

	public void recordMeshBuild() {
		meshBuilds.incrementAndGet();
	}

	public void recordUpload(long bytes) {
		uploads.incrementAndGet();
		bytesUploaded.addAndGet(bytes);
	}

	public void recordGpuBufferCreated(long bytes) {
		gpuBuffersCreated.incrementAndGet();
		gpuBytesAllocated.addAndGet(bytes);
	}

	public void recordGpuBufferDestroyed(long bytes) {
		gpuBuffersDestroyed.incrementAndGet();
		gpuBytesReleased.addAndGet(bytes);
	}

	public void recordDroppedResult() {
		droppedResults.incrementAndGet();
	}

	public Snapshot snapshot() {
		return new Snapshot(
				sectionsExtracted.get(),
				meshBuilds.get(),
				uploads.get(),
				bytesUploaded.get(),
				gpuBuffersCreated.get(),
				gpuBuffersDestroyed.get(),
				gpuBytesAllocated.get(),
				gpuBytesReleased.get(),
				droppedResults.get());
	}

	public record Snapshot(
			long sectionsExtracted,
			long meshBuilds,
			long uploads,
			long bytesUploaded,
			long gpuBuffersCreated,
			long gpuBuffersDestroyed,
			long gpuBytesAllocated,
			long gpuBytesReleased,
			long droppedResults
	) {
		public long liveGpuBytes() {
			return gpuBytesAllocated - gpuBytesReleased;
		}
	}
}
