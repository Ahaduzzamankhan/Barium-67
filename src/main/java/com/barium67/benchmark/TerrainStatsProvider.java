package com.barium67.benchmark;

/**
 * Optional runtime statistics supplied by the terrain integration to the benchmark
 * report.
 */
public interface TerrainStatsProvider {
	long meshBuilds();

	double averageMeshMillis();

	default double averageUploadMillis() {
		return 0.0;
	}

	long uploads();

	long uploadedBytes();

	long liveGpuBytes();
}
