package com.barium67.mesh;

import com.barium67.world.SectionKey;

import java.util.Arrays;

/**
 * Immutable CPU-side mesh for one section and one render layer. The vertex and index
 * arrays are owned by this mesh and must not be modified by callers.
 */
public final class ChunkMesh {
	private final SectionKey sectionKey;
	private final long generation;
	private final MeshLayer layer;
	private final int[] vertexData;
	private final int[] indices;
	private final int vertexCount;
	private final int quadCount;

	public ChunkMesh(SectionKey sectionKey, long generation, MeshLayer layer,
			int[] vertexData, int[] indices, int vertexCount, int quadCount) {
		this.sectionKey = sectionKey;
		this.generation = generation;
		this.layer = layer;
		this.vertexData = vertexData;
		this.indices = indices;
		this.vertexCount = vertexCount;
		this.quadCount = quadCount;
	}

	public SectionKey sectionKey() {
		return sectionKey;
	}

	public long generation() {
		return generation;
	}

	public MeshLayer layer() {
		return layer;
	}

	public int[] vertexData() {
		return vertexData;
	}

	public int[] indices() {
		return indices;
	}

	public int vertexCount() {
		return vertexCount;
	}

	public int indexCount() {
		return indices.length;
	}

	public int quadCount() {
		return quadCount;
	}

	public boolean isEmpty() {
		return vertexCount == 0 || indices.length == 0;
	}

	public int vertexIntCount() {
		return vertexCount * VertexFormat.INTS_PER_VERTEX;
	}

	public long byteSize() {
		return (long) vertexIntCount() * Integer.BYTES + (long) indexCount() * Integer.BYTES;
	}

	@Override
	public String toString() {
		return "ChunkMesh[" + sectionKey + ", gen=" + generation + ", layer=" + layer
				+ ", vertices=" + vertexCount + ", quads=" + quadCount
				+ ", indices=" + indices.length + ", bytes=" + byteSize() + "]";
	}

	@Override
	public boolean equals(Object other) {
		if (this == other) {
			return true;
		}
		if (!(other instanceof ChunkMesh mesh)) {
			return false;
		}
		return generation == mesh.generation
				&& vertexCount == mesh.vertexCount
				&& quadCount == mesh.quadCount
				&& sectionKey.equals(mesh.sectionKey)
				&& layer == mesh.layer
				&& Arrays.equals(vertexData, mesh.vertexData)
				&& Arrays.equals(indices, mesh.indices);
	}

	@Override
	public int hashCode() {
		int result = sectionKey.hashCode();
		result = 31 * result + Long.hashCode(generation);
		result = 31 * result + layer.hashCode();
		result = 31 * result + vertexCount;
		result = 31 * result + quadCount;
		result = 31 * result + Arrays.hashCode(vertexData);
		result = 31 * result + Arrays.hashCode(indices);
		return result;
	}
}
