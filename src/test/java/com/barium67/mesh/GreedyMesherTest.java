package com.barium67.mesh;

import com.barium67.world.BlockKind;
import com.barium67.world.SectionSnapshot;
import com.barium67.world.SectionSnapshotBuilder;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GreedyMesherTest {
	private final GreedyMesher mesher = new GreedyMesher();

	@Test
	void singleSolidBlockProducesSixValidQuads() {
		SectionSnapshot snapshot = MeshTestSupport.snapshot(BlockKind.SOLID, List.of(new int[] { 5, 5, 5 }), 7, 0xFF112233, 0xF0);
		MeshBuildResult result = mesher.mesh(snapshot, 42L);

		assertNotNull(result.solid());
		assertNull(result.cutout());
		assertNull(result.translucent());
		assertEquals(6, result.solid().quadCount());
		assertEquals(24, result.solid().vertexCount());
		assertEquals(36, result.solid().indexCount());
		assertEquals(42L, result.solid().generation());
		assertEquals(MeshLayer.SOLID, result.solid().layer());
		assertTrue(MeshValidator.validate(result.solid()).valid(), MeshValidator.validate(result.solid()).message());

		ChunkMesh mesh = result.solid();
		boolean foundEastFace = false;
		for (int v = 0; v < mesh.vertexCount(); v++) {
			int base = v * VertexFormat.INTS_PER_VERTEX;
			int pos = mesh.vertexData()[base];
			if (VertexFormat.unpackNormal(pos) == BlockFace.EAST.ordinal()) {
				foundEastFace = true;
				assertEquals(6 * 16, VertexFormat.unpackX(pos));
				assertEquals(0xFF112233, mesh.vertexData()[base + 2]);
				assertEquals(7, VertexFormat.unpackTile(mesh.vertexData()[base + 1]));
				assertEquals(15, VertexFormat.unpackLight(mesh.vertexData()[base + 3]) >>> 4);
				assertEquals(3, VertexFormat.unpackAo(pos));
			}
		}
		assertTrue(foundEastFace);
	}

	@Test
	void twoAdjacentSolidBlocksCullAndMerge() {
		SectionSnapshot snapshot = MeshTestSupport.snapshot(BlockKind.SOLID,
				List.of(new int[] { 5, 5, 5 }, new int[] { 6, 5, 5 }));
		MeshBuildResult result = mesher.mesh(snapshot, 1L);

		assertNotNull(result.solid());
		// 4 long sides merge into 2x1 quads; the two ends stay 1x1.
		assertEquals(6, result.solid().quadCount());
		assertEquals(24, result.solid().vertexCount());
		assertEquals(36, result.solid().indexCount());
		assertTrue(MeshValidator.validate(result.solid()).valid());

		int maxU = 0;
		for (int v = 0; v < result.solid().vertexCount(); v++) {
			int uv = result.solid().vertexData()[v * VertexFormat.INTS_PER_VERTEX + 1];
			maxU = Math.max(maxU, VertexFormat.unpackU(uv));
		}
		assertEquals(32, maxU);
	}

	@Test
	void twoByTwoByTwoCubeMergesEachOuterFace() {
		SectionSnapshotBuilder builder = MeshTestSupport.builder();
		for (int x = 4; x < 6; x++) {
			for (int y = 4; y < 6; y++) {
				for (int z = 4; z < 6; z++) {
					MeshTestSupport.place(builder, BlockKind.SOLID, 1, x, y, z);
				}
			}
		}
		MeshBuildResult result = mesher.mesh(builder.build(), 1L);

		assertEquals(6, result.solid().quadCount());
		assertEquals(24, result.solid().vertexCount());
		assertTrue(MeshValidator.validate(result.solid()).valid());
	}

	@Test
	void differentMaterialsDoNotMerge() {
		SectionSnapshotBuilder builder = MeshTestSupport.builder();
		MeshTestSupport.place(builder, BlockKind.SOLID, 1, 5, 5, 5);
		MeshTestSupport.place(builder, BlockKind.SOLID, 2, 6, 5, 5);
		MeshBuildResult result = mesher.mesh(builder.build(), 1L);

		// Same as two adjacent blocks (6), except the differing material splits
		// top, bottom, north and south into two quads each (+4).
		assertEquals(10, result.solid().quadCount());
		assertTrue(MeshValidator.validate(result.solid()).valid());
	}

	@Test
	void differentLightDoesNotMerge() {
		SectionSnapshotBuilder builder = MeshTestSupport.builder();
		MeshTestSupport.place(builder, BlockKind.SOLID, 1, 0xFF808080, 0x10, 5, 5, 5);
		MeshTestSupport.place(builder, BlockKind.SOLID, 1, 0xFF808080, 0xE0, 6, 5, 5);
		MeshBuildResult result = mesher.mesh(builder.build(), 1L);

		assertEquals(10, result.solid().quadCount());
	}

	@Test
	void cutoutAndSolidAreSeparateAndCullAgainstSolid() {
		SectionSnapshotBuilder builder = MeshTestSupport.builder();
		MeshTestSupport.place(builder, BlockKind.CUTOUT, 1, 5, 5, 5);
		MeshTestSupport.place(builder, BlockKind.SOLID, 2, 6, 5, 5);
		MeshBuildResult result = mesher.mesh(builder.build(), 1L);

		assertNotNull(result.solid());
		assertNotNull(result.cutout());
		assertNull(result.translucent());
		// Cutout block touches the solid block on its east face -> 5 cutout faces.
		assertEquals(5, result.cutout().quadCount());
		// Solid block has 6 faces: its west face is visible because cutout is not opaque.
		assertEquals(6, result.solid().quadCount());
		assertTrue(MeshValidator.validate(result.cutout()).valid());
		assertTrue(MeshValidator.validate(result.solid()).valid());
	}

	@Test
	void sameCutoutMaterialNeighborsCullSharedFace() {
		SectionSnapshotBuilder builder = MeshTestSupport.builder();
		MeshTestSupport.place(builder, BlockKind.CUTOUT, 1, 5, 5, 5);
		MeshTestSupport.place(builder, BlockKind.CUTOUT, 1, 6, 5, 5);
		MeshBuildResult result = mesher.mesh(builder.build(), 1L);

		assertEquals(6, result.cutout().quadCount());
		assertNull(result.solid());
	}

	@Test
	void translucentUsesSeparateLayerWithReducedAlpha() {
		SectionSnapshot snapshot = MeshTestSupport.snapshot(BlockKind.TRANSLUCENT,
				List.of(new int[] { 5, 5, 5 }), 3, 0xFF3366CC, 0xC0);
		MeshBuildResult result = mesher.mesh(snapshot, 1L);

		assertNotNull(result.translucent());
		assertNull(result.solid());
		assertNull(result.cutout());
		assertEquals(6, result.translucent().quadCount());
		int color = result.translucent().vertexData()[2];
		assertEquals(0xB4, (color >>> 24) & 0xFF);
		assertEquals(0x3366CC, color & 0xFFFFFF);
	}

	@Test
	void ambientOcclusionPreventsMerging() {
		SectionSnapshotBuilder builder = MeshTestSupport.builder();
		MeshTestSupport.place(builder, BlockKind.SOLID, 1, 5, 5, 5);
		MeshTestSupport.place(builder, BlockKind.SOLID, 1, 6, 5, 5);
		// Block at (4,6,5) occludes one corner of the top face of (5,5,5).
		MeshTestSupport.place(builder, BlockKind.SOLID, 1, 4, 6, 5);
		MeshBuildResult result = mesher.mesh(builder.build(), 1L);

		assertNotNull(result.solid());
		// The two base blocks contribute 7 quads (top split in 2), and the occluding
		// block contributes its 6 faces.
		assertEquals(13, result.solid().quadCount());
		assertTrue(MeshValidator.validate(result.solid()).valid());

		boolean foundVariedAo = false;
		for (int quad = 0; quad < result.solid().quadCount(); quad++) {
			int v0 = result.solid().vertexData()[quad * 4 * VertexFormat.INTS_PER_VERTEX];
			int v1 = result.solid().vertexData()[(quad * 4 + 1) * VertexFormat.INTS_PER_VERTEX];
			int v2 = result.solid().vertexData()[(quad * 4 + 2) * VertexFormat.INTS_PER_VERTEX];
			int v3 = result.solid().vertexData()[(quad * 4 + 3) * VertexFormat.INTS_PER_VERTEX];
			int a0 = VertexFormat.unpackAo(v0);
			int a1 = VertexFormat.unpackAo(v1);
			int a2 = VertexFormat.unpackAo(v2);
			int a3 = VertexFormat.unpackAo(v3);
			if (!(a0 == a1 && a1 == a2 && a2 == a3)) {
				foundVariedAo = true;
			}
		}
		assertTrue(foundVariedAo, "Expected one face with varying per-vertex AO");
	}

	@Test
	void unsupportedBlocksProduceNoGeometry() {
		SectionSnapshot snapshot = MeshTestSupport.snapshot(BlockKind.UNSUPPORTED, List.of(new int[] { 5, 5, 5 }));
		MeshBuildResult result = mesher.mesh(snapshot, 1L);

		assertTrue(result.isEmpty());
		assertEquals(0, result.quadCount());
		assertEquals(0, result.byteSize());
	}

	@Test
	void solidFaceNextToUnsupportedIsStillEmitted() {
		SectionSnapshotBuilder builder = MeshTestSupport.builder();
		MeshTestSupport.place(builder, BlockKind.SOLID, 1, 5, 5, 5);
		MeshTestSupport.place(builder, BlockKind.UNSUPPORTED, 2, 6, 5, 5);
		MeshBuildResult result = mesher.mesh(builder.build(), 1L);

		assertNotNull(result.solid());
		// The solid face toward the unsupported block must stay visible.
		assertEquals(6, result.solid().quadCount());
	}

	@Test
	void emptySectionProducesNoMeshes() {
		MeshBuildResult result = mesher.mesh(MeshTestSupport.builder().build(), 1L);
		assertTrue(result.isEmpty());
	}

	@Test
	void unusedPaddedNeighborDataDoesNotLeakIntoMesh() {
		SectionSnapshotBuilder builder = MeshTestSupport.builder();
		// Neighbor border block at x=-1 must affect nothing by itself.
		MeshTestSupport.place(builder, BlockKind.SOLID, 9, -1, 5, 5);
		MeshBuildResult result = mesher.mesh(builder.build(), 1L);
		assertTrue(result.isEmpty());
		assertFalse(result.solid() != null);
	}
}
