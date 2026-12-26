package com.barium67.world;

import java.util.Arrays;

/**
 * Mutable builder for {@link SectionSnapshot}. Owned by the render thread; builds an
 * immutable copy so the builder's arrays can be reused.
 */
public final class SectionSnapshotBuilder {
	private final byte[] kinds = new byte[SectionSnapshot.PADDED_VOLUME];
	private final int[] materials = new int[SectionSnapshot.PADDED_VOLUME];
	private final int[] colors = new int[SectionSnapshot.CENTER_VOLUME];
	private final byte[] light = new byte[SectionSnapshot.CENTER_VOLUME];
	private SectionKey key;

	public SectionSnapshotBuilder reset(SectionKey key) {
		this.key = key;
		Arrays.fill(kinds, (byte) BlockKind.AIR.ordinal());
		Arrays.fill(materials, 0);
		Arrays.fill(colors, 0xFFFFFFFF);
		Arrays.fill(light, (byte) 0);
		return this;
	}

	public void setPadded(int x, int y, int z, BlockKind kind, int material) {
		int index = SectionSnapshot.paddedIndex(x, y, z);
		kinds[index] = (byte) kind.ordinal();
		materials[index] = material;
	}

	public void setCenter(int x, int y, int z, int argbColor, int packedLight) {
		int index = SectionSnapshot.centerIndex(x, y, z);
		colors[index] = argbColor;
		light[index] = (byte) (packedLight & 0xFF);
	}

	public SectionSnapshot build() {
		if (key == null) {
			throw new IllegalStateException("Key not set");
		}
		return new SectionSnapshot(key,
				Arrays.copyOf(kinds, kinds.length),
				Arrays.copyOf(materials, materials.length),
				Arrays.copyOf(colors, colors.length),
				Arrays.copyOf(light, light.length));
	}
}
