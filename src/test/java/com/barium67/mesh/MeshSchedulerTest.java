package com.barium67.mesh;

import com.barium67.memory.MeshScratchPool;
import com.barium67.world.BlockKind;
import com.barium67.world.SectionKey;
import com.barium67.world.SectionSnapshot;
import com.barium67.world.SectionSnapshotBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MeshSchedulerTest {
	private static SectionSnapshot singleBlockSnapshot(int sx, int sy, int sz) {
		SectionSnapshotBuilder builder = new SectionSnapshotBuilder().reset(new SectionKey(sx, sy, sz));
		builder.setPadded(5, 5, 5, BlockKind.SOLID, 1);
		builder.setCenter(5, 5, 5, 0xFFFFFFFF, 0xF0);
		return builder.build();
	}

	@Test
	void pendingQueueIsOrderedNearestFirstAndBounded() {
		MeshScheduler scheduler = new MeshScheduler(1, 2, 8, new MeshScratchPool(2), false);
		try {
			// Camera at origin; sections at increasing X distance.
			SectionSnapshot far = singleBlockSnapshot(10, 0, 0);
			SectionSnapshot near = singleBlockSnapshot(1, 0, 0);
			SectionSnapshot farther = singleBlockSnapshot(20, 0, 0);

			assertTrue(scheduler.submit(far, 0, 0, 0) > 0);
			assertTrue(scheduler.submit(near, 0, 0, 0) > 0);
			assertEquals(2, scheduler.pendingCount());
			assertEquals(near.key(), scheduler.peekNextPendingKey());

			// Queue is full: a request farther than the worst queued task is rejected.
			assertEquals(-1L, scheduler.submit(farther, 0, 0, 0));
			assertEquals(1, scheduler.rejectedCount());
			assertEquals(2, scheduler.pendingQueueSize());

			// Re-submitting a queued section coalesces instead of growing the queue.
			long newGeneration = scheduler.submit(near, 0, 0, 0);
			assertTrue(newGeneration > 0);
			assertEquals(2, scheduler.pendingCount());
			assertEquals(2, scheduler.pendingQueueSize());
		} finally {
			scheduler.close();
		}
	}

	@Test
	void newestGenerationReplacesQueuedRequest() {
		MeshScheduler scheduler = new MeshScheduler(1, 8, 8, new MeshScratchPool(2), false);
		try {
			SectionSnapshot first = singleBlockSnapshot(0, 0, 0);
			SectionSnapshot second = singleBlockSnapshot(0, 0, 0);
			long gen1 = scheduler.submit(first, 0, 0, 0);
			long gen2 = scheduler.submit(second, 0, 0, 0);

			assertTrue(gen2 > gen1);
			assertEquals(1, scheduler.pendingCount());
			assertFalse(scheduler.isCurrent(first.key(), gen1));
			assertTrue(scheduler.isCurrent(second.key(), gen2));
		} finally {
			scheduler.close();
		}
	}

	@Test
	@Timeout(15)
	void generatesMeshAsynchronously() throws InterruptedException {
		MeshScheduler scheduler = new MeshScheduler(2, 8, 8);
		try {
			SectionSnapshot snapshot = singleBlockSnapshot(0, 0, 0);
			long generation = scheduler.submit(snapshot, 8, 8, 8);
			assertTrue(generation > 0);

			MeshBuildResult result = scheduler.awaitResult(5000);
			assertNotNull(result);
			assertEquals(snapshot.key(), result.sectionKey());
			assertEquals(generation, result.generation());
			assertNotNull(result.solid());
			assertEquals(6, result.solid().quadCount());
			assertTrue(MeshValidator.validate(result.solid()).valid());
			assertTrue(scheduler.isCurrent(snapshot.key(), generation));
			assertTrue(scheduler.completedBuildCount() >= 1);
			assertTrue(scheduler.totalQuads() >= 6);
			assertTrue(scheduler.averageBuildMillis() >= 0.0);
		} finally {
			scheduler.close();
		}
	}

	@Test
	@Timeout(15)
	void staleResultsAreNotReturned() throws InterruptedException {
		MeshScheduler scheduler = new MeshScheduler(2, 8, 16);
		try {
			SectionSnapshot snapshot = singleBlockSnapshot(0, 0, 0);
			long gen1 = scheduler.submit(snapshot, 0, 0, 0);
			long gen2 = scheduler.submit(snapshot, 0, 0, 0);

			MeshBuildResult result = scheduler.awaitResult(5000);
			assertNotNull(result);
			assertEquals(gen2, result.generation());
			assertTrue(result.generation() != gen1 || gen1 != gen2);
			assertFalse(scheduler.isCurrent(snapshot.key(), gen1));
		} finally {
			scheduler.close();
		}
	}

	@Test
	void closedSchedulerRejectsWork() {
		MeshScheduler scheduler = new MeshScheduler(1, 4, 4);
		scheduler.close();
		assertEquals(-1L, scheduler.submit(singleBlockSnapshot(0, 0, 0), 0, 0, 0));
		assertEquals(0, scheduler.pendingCount());
	}

	@Test
	void reusePoolBoundsRetention() {
		MeshScratchPool pool = new MeshScratchPool(2);
		MeshScratch a = pool.borrow();
		MeshScratch b = pool.borrow();
		MeshScratch c = pool.borrow();
		assertEquals(3, pool.allocations());
		pool.release(a);
		pool.release(b);
		pool.release(c);
		assertEquals(2, pool.retained());

		MeshScratch reused = pool.borrow();
		assertTrue(reused == a || reused == b);
		assertEquals(1, pool.reuses());
	}

	@Test
	void pollResultsFillsAtMostRequestedNumber() throws InterruptedException {
		MeshScheduler scheduler = new MeshScheduler(2, 16, 16);
		try {
			for (int x = 0; x < 3; x++) {
				scheduler.submit(singleBlockSnapshot(x, 0, 0), 0, 0, 0);
			}
			long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
			List<MeshBuildResult> out = new java.util.ArrayList<>();
			while (out.size() < 3 && System.nanoTime() < deadline) {
				scheduler.pollResults(out, 10);
				if (out.size() < 3) {
					Thread.sleep(10);
				}
			}
			assertEquals(3, out.size());
		} finally {
			scheduler.close();
		}
	}
}
