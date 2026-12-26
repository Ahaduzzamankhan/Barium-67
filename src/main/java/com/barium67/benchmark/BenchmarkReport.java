package com.barium67.benchmark;

/**
 * Data captured at the end of a session for benchmark reporting.
 */
public record BenchmarkReport(
		String modVersion,
		String backend,
		String device,
		long uptimeSeconds,
		FrameStats frames,
		FrameStats worldRender,
		long meshBuilds,
		double averageMeshMillis,
		long uploads,
		long uploadedBytes,
		long liveGpuBytes,
		long heapUsedBytes,
		long heapMaxBytes,
		long gcCount,
		long gcTimeMillis
) {
}
