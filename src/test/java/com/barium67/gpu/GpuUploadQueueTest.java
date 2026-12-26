package com.barium67.gpu;

import com.barium67.mesh.ChunkMesh;
import com.barium67.mesh.MeshBuildResult;
import com.barium67.mesh.MeshLayer;
import com.barium67.mesh.VertexFormat;
import com.barium67.world.SectionKey;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GpuUploadQueueTest {
	private static MeshBuildResult result(int sx, int sy, int sz, long generation) {
		SectionKey key = new SectionKey(sx, sy, sz);
		int[] vertices = new int[4 * VertexFormat.INTS_PER_VERTEX];
		vertices[0] = VertexFormat.packPosition(0, 0, 0, 0, 3);
		ChunkMesh mesh = new ChunkMesh(key, generation, MeshLayer.SOLID, vertices, new int[] { 0, 1, 2, 0, 2, 3 }, 4, 1);
		return new MeshBuildResult(key, generation, mesh, null, null, 1000L);
	}

	@Test
	void drainsIntoUploadSink() {
		GpuUploadQueue queue = new GpuUploadQueue(4);
		List<SectionKey> uploaded = new ArrayList<>();
		MeshUploadSink sink = (key, result) -> uploaded.add(key);

		assertTrue(queue.offer(result(0, 0, 0, 1)));
		assertTrue(queue.offer(result(1, 0, 0, 1)));
		assertEquals(2, queue.size());

		int count = queue.drain(sink, Long.MAX_VALUE, 10);

		assertEquals(2, count);
		assertEquals(2, uploaded.size());
		assertTrue(queue.isEmpty());
		assertEquals(2, queue.uploadedCount());
		assertTrue(queue.uploadedBytes() > 0);
	}

	@Test
	void rejectsStaleGenerationAndReplacesDuplicate() {
		GpuUploadQueue queue = new GpuUploadQueue(4);
		assertTrue(queue.offer(result(0, 0, 0, 5)));
		assertFalse(queue.offer(result(0, 0, 0, 4)));
		assertEquals(1, queue.staleRejectedCount());
		assertEquals(1, queue.size());

		assertTrue(queue.offer(result(0, 0, 0, 6)));
		assertEquals(1, queue.size(), "newer generation for same section replaces queued result");
	}

	@Test
	void respectsCapacityAndItemLimit() {
		GpuUploadQueue queue = new GpuUploadQueue(2);
		assertTrue(queue.offer(result(0, 0, 0, 1)));
		assertTrue(queue.offer(result(1, 0, 0, 1)));
		assertFalse(queue.offer(result(2, 0, 0, 1)));
		assertEquals(1, queue.droppedCount());

		List<SectionKey> uploaded = new ArrayList<>();
		int count = queue.drain((key, result) -> uploaded.add(key), Long.MAX_VALUE, 1);
		assertEquals(1, count);
		assertEquals(1, queue.size());
	}

	@Test
	void zeroBudgetUploadsNothing() {
		GpuUploadQueue queue = new GpuUploadQueue(4);
		queue.offer(result(0, 0, 0, 1));
		assertEquals(0, queue.drain((key, result) -> { }, 0L, 10));
		assertEquals(1, queue.size());
	}

	@Test
	void emptyAndNullResultsAreIgnored() {
		GpuUploadQueue queue = new GpuUploadQueue(2);
		assertFalse(queue.offer(null));
		MeshBuildResult empty = new MeshBuildResult(new SectionKey(0, 0, 0), 1L, null, null, null, 0L);
		assertFalse(queue.offer(empty));
		assertTrue(queue.isEmpty());
	}

	@Test
	void forgetRemovesQueuedSection() {
		GpuUploadQueue queue = new GpuUploadQueue(4);
		SectionKey key = new SectionKey(0, 0, 0);
		queue.offer(result(0, 0, 0, 1));
		queue.forget(key);
		assertTrue(queue.isEmpty());
		assertTrue(queue.offer(result(0, 0, 0, 1)));
	}
}
