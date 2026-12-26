package com.barium67.mesh;

import com.barium67.memory.AllocationMonitor;
import com.barium67.memory.MeshScratchPool;
import com.barium67.world.SectionKey;
import com.barium67.world.SectionSnapshot;

import java.util.HashMap;
import java.util.List;
import java.util.TreeSet;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Bounded, priority-ordered asynchronous mesh scheduler.
 *
 * <ul>
 *   <li>Nearer sections are meshed first (distance from camera to section center).</li>
 *   <li>Each section has a monotonically increasing generation ID; stale worker
 *       results are rejected at poll time, so an old mesh can never overwrite a newer
 *       request.</li>
 *   <li>Re-submitting a queued section replaces its queued task instead of adding a
 *       duplicate.</li>
 *   <li>Queue and result buffer are bounded. Workers use pooled scratch objects.</li>
 * </ul>
 */
public final class MeshScheduler implements AutoCloseable {
	private static final long POLL_WAIT_MILLIS = 20L;

	private final Object lock = new Object();
	private final TreeSet<Task> queue = new TreeSet<>();
	private final HashMap<SectionKey, Task> pending = new HashMap<>();
	private final ConcurrentHashMap<SectionKey, Long> latestGeneration = new ConcurrentHashMap<>();
	private final ArrayBlockingQueue<MeshBuildResult> completed;
	private final GreedyMesher mesher = new GreedyMesher();
	private final MeshScratchPool scratchPool;
	private final int maxQueueSize;
	private final int workerCount;
	private final Thread[] workers;
	private final AtomicInteger activeWorkers = new AtomicInteger();

	private volatile boolean running = true;
	private long nextGeneration = 1L;

	private final AtomicLong submitted = new AtomicLong();
	private final AtomicLong rejected = new AtomicLong();
	private final AtomicLong staleDropped = new AtomicLong();
	private final AtomicLong completedBuilds = new AtomicLong();
	private final AtomicLong totalBuildNanos = new AtomicLong();
	private final AtomicLong totalQuads = new AtomicLong();

	public MeshScheduler(int workerCount, int maxQueueSize, int resultCapacity) {
		this(workerCount, maxQueueSize, resultCapacity, new MeshScratchPool(Math.max(1, workerCount * 2)), true);
	}

	MeshScheduler(int workerCount, int maxQueueSize, int resultCapacity, MeshScratchPool scratchPool, boolean autoStart) {
		if (workerCount < 1) {
			throw new IllegalArgumentException("workerCount must be at least 1");
		}
		if (maxQueueSize < 1) {
			throw new IllegalArgumentException("maxQueueSize must be at least 1");
		}
		if (resultCapacity < 1) {
			throw new IllegalArgumentException("resultCapacity must be at least 1");
		}
		this.workerCount = workerCount;
		this.maxQueueSize = maxQueueSize;
		this.completed = new ArrayBlockingQueue<>(resultCapacity);
		this.scratchPool = scratchPool;
		this.workers = new Thread[workerCount];
		for (int i = 0; i < workerCount; i++) {
			workers[i] = Thread.ofPlatform()
					.daemon()
					.name("barium67-mesh-" + i)
					.unstarted(this::workerLoop);
		}
		if (autoStart) {
			startWorkers();
		}
	}

	void startWorkers() {
		for (Thread worker : workers) {
			worker.start();
		}
	}

	/**
	 * Submits a snapshot for meshing. Returns the generation assigned, or -1 when the
	 * scheduler is closed or too full and the request is farther than every queued task.
	 */
	public long submit(SectionSnapshot snapshot, double cameraX, double cameraY, double cameraZ) {
		if (snapshot == null) {
			throw new IllegalArgumentException("snapshot must not be null");
		}
		SectionKey key = snapshot.key();
		double distanceSq = key.distanceSquared(cameraX, cameraY, cameraZ);

		synchronized (lock) {
			if (!running) {
				return -1L;
			}

			Task existing = pending.get(key);
			if (existing == null && pending.size() >= maxQueueSize) {
				Task worst = queue.last();
				if (worst != null && distanceSq >= worst.distanceSq) {
					rejected.incrementAndGet();
					return -1L;
				}
				if (worst != null) {
					queue.remove(worst);
					pending.remove(worst.key);
					rejected.incrementAndGet();
				}
			} else if (existing != null) {
				queue.remove(existing);
				pending.remove(key);
			}

			long generation = nextGeneration++;
			latestGeneration.put(key, generation);
			Task task = new Task(key, snapshot, generation, distanceSq);
			queue.add(task);
			pending.put(key, task);
			submitted.incrementAndGet();
			lock.notifyAll();
			return generation;
		}
	}

	/**
	 * Returns the next current result, skipping stale generations. Non-blocking.
	 */
	public MeshBuildResult pollResult() {
		MeshBuildResult result;
		while ((result = completed.poll()) != null) {
			if (isCurrent(result.sectionKey(), result.generation())) {
				return result;
			}
			staleDropped.incrementAndGet();
		}
		return null;
	}

	public int pollResults(List<MeshBuildResult> out, int max) {
		int added = 0;
		while (added < max) {
			MeshBuildResult result = pollResult();
			if (result == null) {
				break;
			}
			out.add(result);
			added++;
		}
		return added;
	}

	/**
	 * Blocks up to {@code timeoutMillis} for at least one current result.
	 */
	public MeshBuildResult awaitResult(long timeoutMillis) throws InterruptedException {
		long deadline = System.nanoTime() + timeoutMillis * 1_000_000L;
		while (true) {
			MeshBuildResult result = pollResult();
			if (result != null) {
				return result;
			}
			if (System.nanoTime() >= deadline) {
				return null;
			}
			Thread.sleep(POLL_WAIT_MILLIS);
		}
	}

	/**
	 * Drops any queued work and the latest generation for a section (for example when
	 * the section leaves the extraction radius or the world changes).
	 */
	public void forget(SectionKey key) {
		if (key == null) {
			return;
		}
		synchronized (lock) {
			Task existing = pending.remove(key);
			if (existing != null) {
				queue.remove(existing);
			}
			latestGeneration.remove(key);
		}
	}

	public boolean isCurrent(SectionKey key, long generation) {
		Long latest = latestGeneration.get(key);
		return latest != null && latest == generation;
	}

	public int pendingCount() {
		synchronized (lock) {
			return pending.size();
		}
	}

	public int pendingQueueSize() {
		synchronized (lock) {
			return queue.size();
		}
	}

	public int completedQueueSize() {
		return completed.size();
	}

	public long rejectedCount() {
		return rejected.get();
	}

	public long staleDroppedCount() {
		return staleDropped.get();
	}

	public long submittedCount() {
		return submitted.get();
	}

	public long completedBuildCount() {
		return completedBuilds.get();
	}

	public long totalQuads() {
		return totalQuads.get();
	}

	public double averageBuildMillis() {
		long count = completedBuilds.get();
		return count == 0 ? 0.0 : (totalBuildNanos.get() / (double) count) / 1_000_000.0;
	}

	public int workerCount() {
		return workerCount;
	}

	public MeshScratchPool scratchPool() {
		return scratchPool;
	}

	/** Visible for tests: returns the key of the next task in priority order, or null. */
	SectionKey peekNextPendingKey() {
		synchronized (lock) {
			Task first = queue.isEmpty() ? null : queue.first();
			return first == null ? null : first.key;
		}
	}

	private void workerLoop() {
		activeWorkers.incrementAndGet();
		try {
			while (true) {
				Task task;
				synchronized (lock) {
					while (running && queue.isEmpty()) {
						lock.wait();
					}
					if (queue.isEmpty()) {
						if (!running) {
							return;
						}
						continue;
					}
					task = queue.pollFirst();
					pending.remove(task.key);
				}

				MeshScratch scratch = scratchPool.borrow();
				try {
					MeshBuildResult result = mesher.mesh(task.snapshot, task.generation, scratch);
					completedBuilds.incrementAndGet();
					totalBuildNanos.addAndGet(result.buildNanos());
					totalQuads.addAndGet(result.quadCount());
					AllocationMonitor.get().recordMeshBuild();
					if (!completed.offer(result)) {
						AllocationMonitor.get().recordDroppedResult();
					}
				} catch (RuntimeException e) {
					// Keep workers alive; the caller still has the previous valid mesh or vanilla.
					if (isCurrent(task.key, task.generation)) {
						latestGeneration.remove(task.key, task.generation);
					}
				} finally {
					scratchPool.release(scratch);
				}
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} finally {
			activeWorkers.decrementAndGet();
		}
	}

	@Override
	public void close() {
		synchronized (lock) {
			if (!running) {
				return;
			}
			running = false;
			queue.clear();
			pending.clear();
			lock.notifyAll();
		}
		for (Thread worker : workers) {
			worker.interrupt();
		}
		for (Thread worker : workers) {
			try {
				worker.join(1000L);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				break;
			}
		}
		completed.clear();
		scratchPool.clear();
	}

	private static final class Task implements Comparable<Task> {
		final SectionKey key;
		final SectionSnapshot snapshot;
		final long generation;
		final double distanceSq;
		final long sequence;

		Task(SectionKey key, SectionSnapshot snapshot, long generation, double distanceSq) {
			this.key = key;
			this.snapshot = snapshot;
			this.generation = generation;
			this.distanceSq = distanceSq;
			this.sequence = generation;
		}

		@Override
		public int compareTo(Task other) {
			int cmp = Double.compare(distanceSq, other.distanceSq);
			if (cmp != 0) {
				return cmp;
			}
			return Long.compare(sequence, other.sequence);
		}
	}
}
