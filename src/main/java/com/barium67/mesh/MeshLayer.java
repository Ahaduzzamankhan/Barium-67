package com.barium67.mesh;

import com.barium67.world.BlockKind;

/**
 * Render layer of a custom chunk mesh. The order matches the planned OpenGL draw order.
 */
public enum MeshLayer {
	SOLID,
	CUTOUT,
	TRANSLUCENT;

	public static MeshLayer forKind(BlockKind kind) {
		return switch (kind) {
			case SOLID -> SOLID;
			case CUTOUT -> CUTOUT;
			case TRANSLUCENT -> TRANSLUCENT;
			default -> null;
		};
	}

	public boolean hasBlending() {
		return this == TRANSLUCENT;
	}
}
