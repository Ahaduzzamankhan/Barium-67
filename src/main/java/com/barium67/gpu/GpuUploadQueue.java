package com.barium67.gpu;

import com.barium67.mesh.MeshBuildResult;
import com.barium67.world.SectionKey;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Bounded, render-thread-only queue of finished meshes waiting for GPU upload.
 *
 * <p>Stale generations are rejected on offer, duplicates for the same section are
 * replaced, and drain() respects a time budget so upload spikes do not stall a frame.</p>
 */
public final class GpuUploadQueue {
	private final ArrayDeque<MeshBuildResult> queue = new ArrayDeque<>();
	private final Map<SectionKey, Long> latestQueuedGeneration = new HashMap<>();
	private final int capacity;

	private long dropped;
	private long staleRejected;
	private long uploaded;
	private long uploadedBytes;
	private long totalUploadNanos;

	public GpuUploadQueue(int capacity) {
		if (capacity < 1) {
			throw new IllegalArgumentException("capacity must be at least 1");
		}
		this.capacity = capacity;
	}

	public boolean offer(MeshBuildResult result) {
		if (result == null || result.isEmpty()) {
			return false;
		}
		SectionKey key = result.sectionKey();
		Long latest = latestQueuedGeneration.get(key);
		if (latest != null && result.generation() < latest) {
			staleRejected++;
			return false;
		}

		// Replace an older queued result for the same section.
		Iterator<MeshBuildResult> iterator = queue.iterator();
		while (iterator.hasNext()) {
			MeshBuildResult queued = iterator.next();
			if (queued.sectionKey().equals(key)) {
				iterator.remove();
				break;
			}
		}

		if (queue.size() >= capacity) {
			dropped++;
			return false;
		}

		queue.addLast(result);
		latestQueuedGeneration.put(key, result.generation());
		return true;
	}

	/**
	 * Uploads queued meshes until the queue is empty, {@code maxItems} is reached, or
	 * the time budget is spent.
	 */
	public int drain(MeshUploadSink sink, long budgetNanos, int maxItems) {
		long start = System.nanoTime();
		int count = 0;
		while (count < maxItems && !queue.isEmpty()) {
			if (budgetNanos <= 0L || (System.nanoTime() - start) >= budgetNanos) {
				break;
			}
			MeshBuildResult result = queue.pollFirst();
			if (result == null) {
				break;
			}
			try {
				sink.upload(result.sectionKey(), result);
				uploaded++;
				uploadedBytes += result.byteSize();
			} catch (RuntimeException e) {
				// Keep old GPU mesh / vanilla fallback for this section.
				latestQueuedGeneration.remove(result.sectionKey());
			}
			count++;
		}
		totalUploadNanos += System.nanoTime() - start;
		return count;
	}

	public void forget(SectionKey key) {
		latestQueuedGeneration.remove(key);
		queue.removeIf(result -> result.sectionKey().equals(key));
	}

	public int size() {
		return queue.size();
	}

	public int capacity() {
		return capacity;
	}

	public boolean isEmpty() {
		return queue.isEmpty();
	}

	public long droppedCount() {
		return dropped;
	}

	public long staleRejectedCount() {
		return staleRejected;
	}

	public long uploadedCount() {
		return uploaded;
	}

	public long uploadedBytes() {
		return uploadedBytes;
	}

	public double averageUploadMillis() {
		if (uploaded == 0) {
			return 0.0;
		}
		return (totalUploadNanos / (double) uploaded) / 1_000_000.0;
	}

	public void clear() {
		queue.clear();
		latestQueuedGeneration.clear();
	}
}
