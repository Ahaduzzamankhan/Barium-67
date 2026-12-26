package com.barium67.world;

/**
 * Immutable, worker-safe copy of one chunk section plus a one-block border from its
 * neighbors.
 *
 * <p>Kinds and materials cover the padded range [-1, 16] on each axis (18^3 cells).
 * Colors and packed light cover the center 16^3 cells. The render thread fills a
 * snapshot through {@link SectionSnapshotBuilder}; workers only read it.</p>
 */
public final class SectionSnapshot {
	public static final int SIZE = 16;
	public static final int MIN = -1;
	public static final int MAX = 16;
	public static final int PADDED = 18;
	public static final int PADDED_VOLUME = PADDED * PADDED * PADDED;
	public static final int CENTER_VOLUME = SIZE * SIZE * SIZE;

	private final SectionKey key;
	private final byte[] kinds;
	private final int[] materials;
	private final int[] colors;
	private final byte[] light;

	SectionSnapshot(SectionKey key, byte[] kinds, int[] materials, int[] colors, byte[] light) {
		this.key = key;
		this.kinds = kinds;
		this.materials = materials;
		this.colors = colors;
		this.light = light;
	}

	public SectionKey key() {
		return key;
	}

	public static int paddedIndex(int x, int y, int z) {
		return ((x + 1) * PADDED + (y + 1)) * PADDED + (z + 1);
	}

	public static int centerIndex(int x, int y, int z) {
		return (x * SIZE + y) * SIZE + z;
	}

	private static boolean inPadded(int x, int y, int z) {
		return x >= MIN && x <= MAX && y >= MIN && y <= MAX && z >= MIN && z <= MAX;
	}

	private static boolean inCenter(int x, int y, int z) {
		return x >= 0 && x < SIZE && y >= 0 && y < SIZE && z >= 0 && z < SIZE;
	}

	/**
	 * Kind for section-local coordinates in [-1, 16]. Returns AIR outside the snapshot.
	 */
	public BlockKind kindAt(int x, int y, int z) {
		if (!inPadded(x, y, z)) {
			return BlockKind.AIR;
		}
		return BlockKind.fromId(kinds[paddedIndex(x, y, z)]);
	}

	/**
	 * Material id for section-local coordinates in [-1, 16]. Returns 0 outside.
	 */
	public int materialAt(int x, int y, int z) {
		if (!inPadded(x, y, z)) {
			return 0;
		}
		return materials[paddedIndex(x, y, z)];
	}

	/**
	 * ARGB color for center coordinates [0, 15]. Returns opaque white outside.
	 */
	public int colorAt(int x, int y, int z) {
		if (!inCenter(x, y, z)) {
			return 0xFFFFFFFF;
		}
		return colors[centerIndex(x, y, z)];
	}

	/**
	 * Packed light (sky in high nibble, block in low nibble) for center coordinates.
	 */
	public int lightAt(int x, int y, int z) {
		if (!inCenter(x, y, z)) {
			return 0;
		}
		return light[centerIndex(x, y, z)] & 0xFF;
	}
}
