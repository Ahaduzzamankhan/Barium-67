package com.barium67.memory;

import com.barium67.mesh.MeshScratch;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Bounded pool of per-worker mesh scratch objects. A worker borrows one object per
 * mesh task. The pool never grows beyond its capacity; extra objects are left to GC.
 */
public final class MeshScratchPool {
	private final ArrayBlockingQueue<MeshScratch> pool;
	private final AtomicLong allocations = new AtomicLong();
	private final AtomicLong reuses = new AtomicLong();

	public MeshScratchPool(int maxRetained) {
		if (maxRetained < 1) {
			throw new IllegalArgumentException("maxRetained must be at least 1");
		}
		this.pool = new ArrayBlockingQueue<>(maxRetained);
	}

	public MeshScratch borrow() {
		MeshScratch scratch = pool.poll();
		if (scratch != null) {
			reuses.incrementAndGet();
			return scratch;
		}
		allocations.incrementAndGet();
		return new MeshScratch();
	}

	public void release(MeshScratch scratch) {
		if (scratch != null && !pool.offer(scratch)) {
			// Pool is full: let GC reclaim it instead of retaining unbounded memory.
		}
	}

	public int retained() {
		return pool.size();
	}

	public long allocations() {
		return allocations.get();
	}

	public long reuses() {
		return reuses.get();
	}

	public void clear() {
		pool.clear();
	}
}
