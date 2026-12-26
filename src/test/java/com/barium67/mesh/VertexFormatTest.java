package com.barium67.mesh;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class VertexFormatTest {
	@Test
	void packsAndUnpacksPosition() {
		int packed = VertexFormat.packPosition(256, 128, 16, BlockFace.EAST.ordinal(), 2);
		assertEquals(256, VertexFormat.unpackX(packed));
		assertEquals(128, VertexFormat.unpackY(packed));
		assertEquals(16, VertexFormat.unpackZ(packed));
		assertEquals(BlockFace.EAST.ordinal(), VertexFormat.unpackNormal(packed));
		assertEquals(2, VertexFormat.unpackAo(packed));
	}

	@Test
	void packsAndUnpacksUv() {
		int packed = VertexFormat.packUv(7, 32, 256);
		assertEquals(7, VertexFormat.unpackTile(packed));
		assertEquals(32, VertexFormat.unpackU(packed));
		assertEquals(256, VertexFormat.unpackV(packed));
	}

	@Test
	void packsAndUnpacksLightAndFlags() {
		int packed = VertexFormat.packLight(0xF0, 204, 5);
		assertEquals(0xF0, VertexFormat.unpackLight(packed));
		assertEquals(204, VertexFormat.unpackShade(packed));
		assertEquals(5, VertexFormat.unpackFlags(packed));
	}

	@Test
	void rejectsOutOfRangePosition() {
		assertThrows(IllegalArgumentException.class, () -> VertexFormat.packPosition(-1, 0, 0, 0, 0));
		assertThrows(IllegalArgumentException.class, () -> VertexFormat.packPosition(257, 0, 0, 0, 0));
	}

	@Test
	void rejectsOutOfRangeUv() {
		assertThrows(IllegalArgumentException.class, () -> VertexFormat.packUv(0, -1, 0));
		assertThrows(IllegalArgumentException.class, () -> VertexFormat.packUv(0, 0, 4096));
	}

	@Test
	void vertexSizeIsSixteenBytes() {
		assertEquals(16, VertexFormat.BYTES_PER_VERTEX);
		assertEquals(4, VertexFormat.INTS_PER_VERTEX);
		assertEquals(4 * Integer.BYTES, VertexFormat.BYTES_PER_VERTEX);
	}
}
