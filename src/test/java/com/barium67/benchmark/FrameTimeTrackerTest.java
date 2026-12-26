package com.barium67.benchmark;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FrameTimeTrackerTest {
	private static final long MS = 1_000_000L;

	@Test
	void emptyTrackerReturnsEmptyStats() {
		FrameTimeTracker tracker = new FrameTimeTracker(8);

		assertEquals(0, tracker.size());
		assertTrue(tracker.snapshot().isEmpty());
		assertEquals(FrameStats.EMPTY, tracker.snapshot());
	}

	@Test
	void computesAverageMinMaxAndFps() {
		FrameTimeTracker tracker = new FrameTimeTracker(8);
		tracker.addFrame(10 * MS);
		tracker.addFrame(20 * MS);

		FrameStats stats = tracker.snapshot();

		assertEquals(2, stats.frameCount());
		assertEquals(15.0 * MS, stats.averageNanos(), 0.001);
		assertEquals(10 * MS, stats.minNanos());
		assertEquals(20 * MS, stats.maxNanos());
		assertEquals(20 * MS, stats.p99Nanos());
		// For two samples, ceil(2 * 0.01) = 1, so the 1% low is the worst frame.
		assertEquals(20.0, stats.worstOnePercentAverageNanos() / MS, 0.001);
		assertEquals(1000.0 / 15.0, stats.averageFps(), 0.001);
		assertEquals(1000.0 / 20.0, stats.onePercentLowFps(), 0.001);
	}

	@Test
	void onePercentLowUsesWorstOnePercentOfSamples() {
		FrameTimeTracker tracker = new FrameTimeTracker(200);

		for (int i = 0; i < 198; i++) {
			tracker.addFrame(10 * MS);
		}
		tracker.addFrame(100 * MS);
		tracker.addFrame(120 * MS);

		FrameStats stats = tracker.snapshot();

		assertEquals(200, stats.frameCount());
		// 1% of 200 = 2 frames, so the low is the mean of the 100 ms and 120 ms frames.
		assertEquals(110.0, stats.worstOnePercentAverageNanos() / MS, 0.001);
		assertEquals(1000.0 / 110.0, stats.onePercentLowFps(), 0.001);
		// Nearest-rank p99 of 200 samples: sorted index ceil(198) - 1 = 197, still a 10 ms frame.
		assertEquals(10 * MS, stats.p99Nanos());

		double expectedAverageMs = (198 * 10.0 + 100.0 + 120.0) / 200.0;
		assertEquals(expectedAverageMs, stats.averageMillis(), 0.0001);
	}

	@Test
	void singleWorstSampleDrivesOnePercentLowForSmallWindows() {
		FrameTimeTracker tracker = new FrameTimeTracker(16);
		for (int i = 0; i < 99; i++) {
			tracker.addFrame(10 * MS);
		}
		tracker.addFrame(50 * MS);

		FrameStats stats = tracker.snapshot();

		// ceil(100 * 0.01) = 1, so the worst frame alone is the 1% low.
		assertEquals(50.0, stats.worstOnePercentAverageNanos() / MS, 0.001);
		assertEquals(20.0, stats.onePercentLowFps(), 0.001);
	}

	@Test
	void ringBufferKeepsMostRecentSamples() {
		FrameTimeTracker tracker = new FrameTimeTracker(3);
		tracker.addFrame(1 * MS);
		tracker.addFrame(2 * MS);
		tracker.addFrame(3 * MS);
		tracker.addFrame(4 * MS);

		FrameStats stats = tracker.snapshot();

		assertEquals(3, stats.frameCount());
		assertEquals(3.0, stats.averageMillis(), 0.001);
		assertEquals(2 * MS, stats.minNanos());
		assertEquals(4 * MS, stats.maxNanos());
	}

	@Test
	void ignoresNonPositiveSamples() {
		FrameTimeTracker tracker = new FrameTimeTracker(4);
		tracker.addFrame(0);
		tracker.addFrame(-5 * MS);

		assertEquals(0, tracker.size());
		assertFalse(tracker.snapshot().frameCount() > 0);
	}

	@Test
	void resetClearsSamples() {
		FrameTimeTracker tracker = new FrameTimeTracker(4);
		tracker.addFrame(10 * MS);
		tracker.reset();

		assertEquals(0, tracker.size());
		assertTrue(tracker.snapshot().isEmpty());
	}

	@Test
	void rejectsInvalidCapacity() {
		assertThrows(IllegalArgumentException.class, () -> new FrameTimeTracker(0));
		assertThrows(IllegalArgumentException.class, () -> new FrameTimeTracker(-1));
	}

	@Test
	void millisecondConversionsAreCorrect() {
		FrameStats stats = new FrameStats(1, 16_666_666.0, 16_666_666L, 16_666_666L, 16_666_666L, 16_666_666.0);
		assertEquals(16.666666, stats.averageMillis(), 0.000001);
		assertEquals(16.666666, stats.p99Millis(), 0.000001);
		assertEquals(16.666666, stats.maxMillis(), 0.000001);
	}
}
