package com.barium67.mesh;

/**
 * Compact vertex layout: 4 ints = 16 bytes per vertex.
 *
 * <pre>
 * int 0 (position): x[0..8] | y[9..17] | z[18..26] | normal[27..29] | ao[30..31]
 *      x, y, z are section-local in 1/16-block units (0..256 covers 0..16 blocks);
 *      divide by 16.0 in the shader. normal is the BlockFace ordinal (0..5).
 * int 1 (uv): tile[0..7] | u[8..19] | v[20..31]
 *      u and v are in 1/16-block units (0..256 for a 16-block greedy quad); tile is a
 *      material index. Atlas sampling maps tile to texture coordinates later.
 * int 2 (color): ARGB tint (A[24..31], R[16..23], G[8..15], B[0..7]).
 * int 3 (light): light[0..7] | shade[8..15] | flags[16..23]
 *      light = sky[4..7] | block[0..3]; shade = directional face brightness 0..255;
 *      flags bit 0..1 = layer ordinal, bit 2 = cutout/translucent alpha test hint.
 * </pre>
 */
public final class VertexFormat {
	public static final int INTS_PER_VERTEX = 4;
	public static final int BYTES_PER_VERTEX = 16;
	public static final int VERTICES_PER_QUAD = 4;
	public static final int INDICES_PER_QUAD = 6;

	public static final int POSITION_BITS = 9;
	public static final int POSITION_MASK = 0x1FF;
	public static final int POSITION_UNITS_PER_BLOCK = 16;
	public static final int NORMAL_SHIFT = 27;
	public static final int NORMAL_MASK = 0x7;
	public static final int AO_SHIFT = 30;
	public static final int AO_MASK = 0x3;

	public static final int UV_TILE_MASK = 0xFF;
	public static final int UV_COORD_MASK = 0xFFF;
	public static final int UV_U_SHIFT = 8;
	public static final int UV_V_SHIFT = 20;

	public static final int LIGHT_SHIFT = 0;
	public static final int SHADE_SHIFT = 8;
	public static final int FLAGS_SHIFT = 16;

	/** Maximum packed coordinate value: 16 blocks * 16 units/block. */
	public static final int MAX_POSITION_UNIT = 256;

	private VertexFormat() {
	}

	public static int packPosition(int x16, int y16, int z16, int normal, int ao) {
		if (x16 < 0 || x16 > MAX_POSITION_UNIT || y16 < 0 || y16 > MAX_POSITION_UNIT || z16 < 0 || z16 > MAX_POSITION_UNIT) {
			throw new IllegalArgumentException("Position out of range: " + x16 + "," + y16 + "," + z16);
		}
		if (normal < 0 || normal > 7) {
			throw new IllegalArgumentException("Normal ordinal out of range: " + normal);
		}
		return x16
				| (y16 << POSITION_BITS)
				| (z16 << (POSITION_BITS * 2))
				| ((normal & NORMAL_MASK) << NORMAL_SHIFT)
				| ((ao & AO_MASK) << AO_SHIFT);
	}

	public static int unpackX(int packed) {
		return packed & POSITION_MASK;
	}

	public static int unpackY(int packed) {
		return (packed >>> POSITION_BITS) & POSITION_MASK;
	}

	public static int unpackZ(int packed) {
		return (packed >>> (POSITION_BITS * 2)) & POSITION_MASK;
	}

	public static int unpackNormal(int packed) {
		return (packed >>> NORMAL_SHIFT) & NORMAL_MASK;
	}

	public static int unpackAo(int packed) {
		return (packed >>> AO_SHIFT) & AO_MASK;
	}

	public static int packUv(int tile, int u16, int v16) {
		if (u16 < 0 || u16 > UV_COORD_MASK || v16 < 0 || v16 > UV_COORD_MASK) {
			throw new IllegalArgumentException("UV out of range: " + u16 + "," + v16);
		}
		return (tile & UV_TILE_MASK) | ((u16 & UV_COORD_MASK) << UV_U_SHIFT) | ((v16 & UV_COORD_MASK) << UV_V_SHIFT);
	}

	public static int unpackTile(int packed) {
		return packed & UV_TILE_MASK;
	}

	public static int unpackU(int packed) {
		return (packed >>> UV_U_SHIFT) & UV_COORD_MASK;
	}

	public static int unpackV(int packed) {
		return (packed >>> UV_V_SHIFT) & UV_COORD_MASK;
	}

	public static int packLight(int packedLight, int shade, int flags) {
		return ((packedLight & 0xFF) << LIGHT_SHIFT)
				| ((shade & 0xFF) << SHADE_SHIFT)
				| ((flags & 0xFF) << FLAGS_SHIFT);
	}

	public static int unpackLight(int packed) {
		return (packed >>> LIGHT_SHIFT) & 0xFF;
	}

	public static int unpackShade(int packed) {
		return (packed >>> SHADE_SHIFT) & 0xFF;
	}

	public static int unpackFlags(int packed) {
		return (packed >>> FLAGS_SHIFT) & 0xFF;
	}
}
