package com.barium67.benchmark;

import java.util.Arrays;

/**
 * Fixed-size ring buffer of frame durations.
 *
 * <p>The hot path ({@link #addFrame(long)}) performs no allocation. Sorting and
 * percentile computation happen only in {@link #snapshot()}, which is called at the
 * reporting interval.</p>
 */
public final class FrameTimeTracker {
	private final long[] samplesNanos;
	private int writeIndex;
	private int size;

	public FrameTimeTracker(int capacity) {
		if (capacity < 1) {
			throw new IllegalArgumentException("capacity must be at least 1");
		}
		this.samplesNanos = new long[capacity];
	}

	public void addFrame(long durationNanos) {
		if (durationNanos <= 0L) {
			return;
		}
		samplesNanos[writeIndex] = durationNanos;
		writeIndex = (writeIndex + 1) % samplesNanos.length;
		if (size < samplesNanos.length) {
			size++;
		}
	}

	public void reset() {
		writeIndex = 0;
		size = 0;
	}

	public int size() {
		return size;
	}

	public int capacity() {
		return samplesNanos.length;
	}

	public FrameStats snapshot() {
		if (size == 0) {
			return FrameStats.EMPTY;
		}

		long[] sorted = Arrays.copyOf(samplesNanos, size);
		Arrays.sort(sorted);

		double total = 0.0;
		for (long sample : sorted) {
			total += sample;
		}
		double average = total / size;

		int worstCount = Math.max(1, (int) Math.ceil(size * 0.01));
		double worstTotal = 0.0;
		for (int i = size - worstCount; i < size; i++) {
			worstTotal += sorted[i];
		}
		double worstAverage = worstTotal / worstCount;

		long p99 = sorted[Math.min(size - 1, (int) Math.ceil(size * 0.99) - 1)];

		return new FrameStats(size, average, sorted[0], sorted[size - 1], p99, worstAverage);
	}
}
