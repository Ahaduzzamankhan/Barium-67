package com.barium67.world;

/**
 * Coordinates of a 16x16x16 chunk section. Immutable and safe to share with workers.
 */
public record SectionKey(int x, int y, int z) implements Comparable<SectionKey> {
	public static final int SIZE = 16;

	public static SectionKey fromBlock(int blockX, int blockY, int blockZ) {
		return new SectionKey(Math.floorDiv(blockX, SIZE), Math.floorDiv(blockY, SIZE), Math.floorDiv(blockZ, SIZE));
	}

	public int originX() {
		return x << 4;
	}

	public int originY() {
		return y << 4;
	}

	public int originZ() {
		return z << 4;
	}

	public double distanceSquared(double centerX, double centerY, double centerZ) {
		double dx = (originX() + 8.0) - centerX;
		double dy = (originY() + 8.0) - centerY;
		double dz = (originZ() + 8.0) - centerZ;
		return dx * dx + dy * dy + dz * dz;
	}

	public long asLong() {
		return (((long) (x & 0x3FFFFFF)) << 38) | (((long) (z & 0x3FFFFFF)) << 12) | (y & 0xFFF);
	}

	public static SectionKey fromLong(long packed) {
		int x = (int) (packed >> 38);
		int z = (int) (packed << 26 >> 38);
		int y = (int) (packed << 52 >> 52);
		return new SectionKey(x, y, z);
	}

	@Override
	public int compareTo(SectionKey other) {
		int cmp = Integer.compare(x, other.x);
		if (cmp != 0) {
			return cmp;
		}
		cmp = Integer.compare(y, other.y);
		if (cmp != 0) {
			return cmp;
		}
		return Integer.compare(z, other.z);
	}
}
