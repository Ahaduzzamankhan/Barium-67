package com.barium67.mesh;

import com.barium67.world.SectionKey;

import java.util.Arrays;

/**
 * Reusable mesh builder. Backing arrays grow during use and are trimmed to a bounded
 * retained size after {@link #finish(SectionKey, long)}, so workers do not repeatedly
 * allocate while large one-off sections do not pin memory.
 */
public final class ChunkMeshBuilder {
	private static final int INITIAL_VERTICES = 256;
	private static final int INITIAL_INDICES = 384;
	private static final int SHRINK_CHECK_VERTEX_INTS = 65_536;
	private static final int SHRINK_CHECK_INDICES = 98_304;

	private int[] vertices = new int[INITIAL_VERTICES * VertexFormat.INTS_PER_VERTEX];
	private int[] indices = new int[INITIAL_INDICES];
	private int vertexCount;
	private int indexCount;
	private int quadCount;
	private MeshLayer layer = MeshLayer.SOLID;

	public void begin(MeshLayer layer) {
		this.layer = layer;
		this.vertexCount = 0;
		this.indexCount = 0;
		this.quadCount = 0;
	}

	public void addVertex(int packedPosition, int packedUv, int argbColor, int packedLight) {
		int needed = (vertexCount + 1) * VertexFormat.INTS_PER_VERTEX;
		if (needed > vertices.length) {
			int grown = Math.max(needed, vertices.length * 2);
			vertices = Arrays.copyOf(vertices, grown);
		}
		int base = vertexCount * VertexFormat.INTS_PER_VERTEX;
		vertices[base] = packedPosition;
		vertices[base + 1] = packedUv;
		vertices[base + 2] = argbColor;
		vertices[base + 3] = packedLight;
		vertexCount++;
	}

	/**
	 * Adds the six indices for the four most recently added vertices.
	 */
	public void addQuadIndices() {
		int needed = indexCount + VertexFormat.INDICES_PER_QUAD;
		if (needed > indices.length) {
			int grown = Math.max(needed, indices.length * 2);
			indices = Arrays.copyOf(indices, grown);
		}
		int base = vertexCount - VertexFormat.VERTICES_PER_QUAD;
		indices[indexCount++] = base;
		indices[indexCount++] = base + 1;
		indices[indexCount++] = base + 2;
		indices[indexCount++] = base;
		indices[indexCount++] = base + 2;
		indices[indexCount++] = base + 3;
		quadCount++;
	}

	public int vertexCount() {
		return vertexCount;
	}

	public int indexCount() {
		return indexCount;
	}

	public int quadCount() {
		return quadCount;
	}

	public boolean isEmpty() {
		return vertexCount == 0;
	}

	/**
	 * Copies the used part of the builder into an immutable mesh and resets counters.
	 * The builder's arrays remain available for reuse.
	 */
	public ChunkMesh finish(SectionKey key, long generation) {
		ChunkMesh mesh = new ChunkMesh(key, generation, layer,
				Arrays.copyOf(vertices, vertexCount * VertexFormat.INTS_PER_VERTEX),
				Arrays.copyOf(indices, indexCount),
				vertexCount, quadCount);
		shrinkRetainedArrays();
		vertexCount = 0;
		indexCount = 0;
		quadCount = 0;
		return mesh;
	}

	private void shrinkRetainedArrays() {
		int usedVertices = vertexCount * VertexFormat.INTS_PER_VERTEX;
		if (vertices.length > SHRINK_CHECK_VERTEX_INTS && usedVertices * 4 < vertices.length) {
			int target = Math.max(INITIAL_VERTICES * VertexFormat.INTS_PER_VERTEX, Integer.highestOneBit(Math.max(1, usedVertices)) * 2);
			vertices = Arrays.copyOf(vertices, Math.min(target, vertices.length));
		}
		if (indices.length > SHRINK_CHECK_INDICES && indexCount * 4 < indices.length) {
			int target = Math.max(INITIAL_INDICES, Integer.highestOneBit(Math.max(1, indexCount)) * 2);
			indices = Arrays.copyOf(indices, Math.min(target, indices.length));
		}
	}
}
