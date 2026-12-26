package com.barium67.world;

/**
 * Simplified block classification used by the custom mesh path.
 *
 * <p>Only full-cube blocks with standard block models are handled by Barium 67's
 * custom mesher. Everything else is UNSUPPORTED and must be drawn by the vanilla
 * fallback path.</p>
 */
public enum BlockKind {
	AIR,
	SOLID,
	CUTOUT,
	TRANSLUCENT,
	UNSUPPORTED;

	private static final BlockKind[] VALUES = values();

	public static BlockKind fromId(int id) {
		if (id < 0 || id >= VALUES.length) {
			return UNSUPPORTED;
		}
		return VALUES[id];
	}

	public boolean isOpaqueCube() {
		return this == SOLID;
	}

	public boolean isCustomRenderable() {
		return this == SOLID || this == CUTOUT || this == TRANSLUCENT;
	}
}
