package com.barium67.mesh;

/**
 * Reusable per-worker scratch data for greedy meshing: one builder, one 16x16 mask
 * (key and auxiliary arrays). The mask arrays are fixed size and never grow.
 */
public final class MeshScratch {
	public final ChunkMeshBuilder builder = new ChunkMeshBuilder();
	public final long[] maskKey = new long[256];
	public final int[] maskAux = new int[256];
}
