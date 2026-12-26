package com.barium67.mesh;

import com.barium67.world.SectionKey;

/**
 * Result of meshing one section. Empty layers are null.
 */
public record MeshBuildResult(
		SectionKey sectionKey,
		long generation,
		ChunkMesh solid,
		ChunkMesh cutout,
		ChunkMesh translucent,
		long buildNanos
) {
	public ChunkMesh mesh(MeshLayer layer) {
		return switch (layer) {
			case SOLID -> solid;
			case CUTOUT -> cutout;
			case TRANSLUCENT -> translucent;
		};
	}

	public boolean isEmpty() {
		return solid == null && cutout == null && translucent == null;
	}

	public int quadCount() {
		return (solid == null ? 0 : solid.quadCount())
				+ (cutout == null ? 0 : cutout.quadCount())
				+ (translucent == null ? 0 : translucent.quadCount());
	}

	public long byteSize() {
		return (solid == null ? 0 : solid.byteSize())
				+ (cutout == null ? 0 : cutout.byteSize())
				+ (translucent == null ? 0 : translucent.byteSize());
	}
}
