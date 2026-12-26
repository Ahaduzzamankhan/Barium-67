package com.barium67.benchmark;

/**
 * Immutable statistics over a window of frame durations. All values are derived from
 * nanoseconds; FPS values are computed on demand.
 */
public record FrameStats(
		int frameCount,
		double averageNanos,
		long minNanos,
		long maxNanos,
		long p99Nanos,
		double worstOnePercentAverageNanos
) {
	public static final FrameStats EMPTY = new FrameStats(0, 0.0, 0, 0, 0, 0.0);

	public double averageFps() {
		return averageNanos <= 0.0 ? 0.0 : 1_000_000_000.0 / averageNanos;
	}

	public double onePercentLowFps() {
		return worstOnePercentAverageNanos <= 0.0 ? 0.0 : 1_000_000_000.0 / worstOnePercentAverageNanos;
	}

	public double averageMillis() {
		return averageNanos / 1_000_000.0;
	}

	public double p99Millis() {
		return p99Nanos / 1_000_000.0;
	}

	public double maxMillis() {
		return maxNanos / 1_000_000.0;
	}

	public boolean isEmpty() {
		return frameCount == 0;
	}
}
