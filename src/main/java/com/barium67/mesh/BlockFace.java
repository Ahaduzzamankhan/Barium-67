package com.barium67.mesh;

import com.barium67.world.BlockKind;

/**
 * Face definitions for the greedy mesher.
 *
 * <p>For each face, {@code du x dv = normal}. This makes the quad corner order
 * (0,0) -> (u1,0) -> (u1,v1) -> (0,v1) counter-clockwise when viewed from outside.</p>
 */
public enum BlockFace {
	// ordinal order must match the normal table in terrain.vert / VertexFormat docs
	DOWN(0, -1, 0, 0.5f, 0, 2),
	UP(0, 1, 0, 1.0f, 2, 0),
	NORTH(0, 0, -1, 0.8f, 1, 0),
	SOUTH(0, 0, 1, 0.8f, 0, 1),
	WEST(-1, 0, 0, 0.6f, 2, 1),
	EAST(1, 0, 0, 0.6f, 1, 2);

	public final int normalX;
	public final int normalY;
	public final int normalZ;
	public final float shade;
	public final int normalAxis;
	public final int duAxis;
	public final int dvAxis;
	public final boolean positive;

	BlockFace(int normalX, int normalY, int normalZ, float shade, int duAxis, int dvAxis) {
		this.normalX = normalX;
		this.normalY = normalY;
		this.normalZ = normalZ;
		this.shade = shade;
		this.normalAxis = normalX != 0 ? 0 : (normalY != 0 ? 1 : 2);
		this.duAxis = duAxis;
		this.dvAxis = dvAxis;
		this.positive = (normalAxis == 0 ? normalX : normalAxis == 1 ? normalY : normalZ) > 0;
	}

	public static BlockFace[] all() {
		return values();
	}

	/**
	 * Cell coordinate on the requested axis for a face at slice {@code n}, in-plane
	 * coordinates {@code iu}, {@code iv}.
	 */
	public int cellCoord(int axis, int iu, int iv, int n) {
		if (axis == normalAxis) {
			return n;
		}
		if (axis == duAxis) {
			return iu;
		}
		return iv;
	}

	/**
	 * Plane coordinate (0..16) on the requested axis for a quad corner at grid coordinate
	 * {@code uu}, {@code vv}, slice {@code n}.
	 */
	public int planeCoord(int axis, int uu, int vv, int n) {
		if (axis == normalAxis) {
			return n + (positive ? 1 : 0);
		}
		if (axis == duAxis) {
			return uu;
		}
		return vv;
	}

	/**
	 * Visibility test for a face of {@code kind} with {@code material} next to a
	 * neighbor with {@code neighborKind}/{@code neighborMaterial}.
	 */
	public static boolean isFaceVisible(BlockKind kind, int material, BlockKind neighborKind, int neighborMaterial) {
		if (kind == BlockKind.SOLID) {
			return neighborKind != BlockKind.SOLID;
		}
		if (kind == BlockKind.CUTOUT || kind == BlockKind.TRANSLUCENT) {
			if (neighborKind == BlockKind.SOLID) {
				return false;
			}
			return !(neighborKind == kind && neighborMaterial == material);
		}
		return false;
	}
}
