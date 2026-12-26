package com.barium67.mesh;

import com.barium67.world.BlockKind;
import com.barium67.world.SectionKey;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MeshValidatorTest {
	@Test
	void acceptsMeshFromMesher() {
		GreedyMesher mesher = new GreedyMesher();
		MeshBuildResult result = mesher.mesh(MeshTestSupport.snapshot(BlockKind.SOLID, List.of(new int[] { 1, 2, 3 })), 1L);
		assertTrue(MeshValidator.validate(result.solid()).valid());
	}

	@Test
	void rejectsNullAndEmptyMesh() {
		assertFalse(MeshValidator.validate(null).valid());
		ChunkMesh empty = new ChunkMesh(new SectionKey(0, 0, 0), 1L, MeshLayer.SOLID, new int[0], new int[0], 0, 0);
		assertFalse(MeshValidator.validate(empty).valid());
	}

	@Test
	void rejectsOutOfRangeIndex() {
		ChunkMesh mesh = new ChunkMesh(new SectionKey(0, 0, 0), 1L, MeshLayer.SOLID,
				new int[16], new int[] { 0, 1, 2, 0, 2, 99 }, 4, 1);
		MeshValidator.Result result = MeshValidator.validate(mesh);
		assertFalse(result.valid());
		assertTrue(result.message().contains("out of range"));
	}

	@Test
	void rejectsMismatchedArrayLengths() {
		ChunkMesh mesh = new ChunkMesh(new SectionKey(0, 0, 0), 1L, MeshLayer.SOLID,
				new int[8], new int[] { 0, 1, 2, 0, 2, 3 }, 4, 1);
		assertFalse(MeshValidator.validate(mesh).valid());
	}

	@Test
	void rejectsInvalidNormalOrdinal() {
		int badPosition = VertexFormat.packPosition(0, 0, 0, 7, 3);
		int[] vertices = new int[16];
		vertices[0] = badPosition;
		ChunkMesh mesh = new ChunkMesh(new SectionKey(0, 0, 0), 1L, MeshLayer.SOLID,
				vertices, new int[] { 0, 1, 2, 0, 2, 3 }, 4, 1);
		assertFalse(MeshValidator.validate(mesh).valid());
	}
}
