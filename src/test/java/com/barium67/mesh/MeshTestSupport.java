package com.barium67.mesh;

import com.barium67.world.BlockKind;
import com.barium67.world.SectionKey;
import com.barium67.world.SectionSnapshot;
import com.barium67.world.SectionSnapshotBuilder;

import java.util.List;

final class MeshTestSupport {
	private MeshTestSupport() {
	}

	static SectionSnapshot snapshot(BlockKind kind, List<int[]> cells) {
		return snapshot(kind, cells, 1, 0xFF808080, 0xF0);
	}

	static SectionSnapshot snapshot(BlockKind kind, List<int[]> cells, int material, int argb, int packedLight) {
		SectionSnapshotBuilder builder = new SectionSnapshotBuilder();
		builder.reset(new SectionKey(0, 0, 0));
		for (int[] cell : cells) {
			builder.setPadded(cell[0], cell[1], cell[2], kind, material);
		}
		for (int[] cell : cells) {
			builder.setCenter(cell[0], cell[1], cell[2], argb, packedLight);
		}
		return builder.build();
	}

	static SectionSnapshotBuilder builder() {
		return new SectionSnapshotBuilder().reset(new SectionKey(0, 0, 0));
	}

	static void place(SectionSnapshotBuilder builder, BlockKind kind, int material, int x, int y, int z) {
		place(builder, kind, material, 0xFFFFFFFF, 0xF0, x, y, z);
	}

	static void place(SectionSnapshotBuilder builder, BlockKind kind, int material, int argb, int light,
			int x, int y, int z) {
		builder.setPadded(x, y, z, kind, material);
		if (x >= 0 && x < 16 && y >= 0 && y < 16 && z >= 0 && z < 16) {
			builder.setCenter(x, y, z, argb, light);
		}
	}
}
