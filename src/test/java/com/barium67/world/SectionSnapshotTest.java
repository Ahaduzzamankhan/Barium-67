package com.barium67.world;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SectionSnapshotTest {
	@Test
	void readsPaddedKindsAndMaterials() {
		SectionKey key = new SectionKey(2, -1, 4);
		SectionSnapshotBuilder builder = new SectionSnapshotBuilder().reset(key);
		builder.setPadded(0, 5, 15, BlockKind.SOLID, 42);
		builder.setPadded(-1, 0, 0, BlockKind.CUTOUT, 7);
		builder.setPadded(16, 16, 16, BlockKind.TRANSLUCENT, 9);
		builder.setCenter(0, 5, 15, 0xFF010203, 0xF0);
		SectionSnapshot snapshot = builder.build();

		assertEquals(key, snapshot.key());
		assertEquals(BlockKind.SOLID, snapshot.kindAt(0, 5, 15));
		assertEquals(42, snapshot.materialAt(0, 5, 15));
		assertEquals(BlockKind.CUTOUT, snapshot.kindAt(-1, 0, 0));
		assertEquals(7, snapshot.materialAt(-1, 0, 0));
		assertEquals(BlockKind.TRANSLUCENT, snapshot.kindAt(16, 16, 16));
		assertEquals(0xF0, snapshot.lightAt(0, 5, 15));
		assertEquals(0xFF010203, snapshot.colorAt(0, 5, 15));
	}

	@Test
	void outOfBoundsReadsReturnSafeDefaults() {
		SectionSnapshot snapshot = new SectionSnapshotBuilder().reset(new SectionKey(0, 0, 0)).build();
		assertEquals(BlockKind.AIR, snapshot.kindAt(-2, 0, 0));
		assertEquals(BlockKind.AIR, snapshot.kindAt(17, 0, 0));
		assertEquals(0, snapshot.materialAt(99, 0, 0));
		assertEquals(0xFFFFFFFF, snapshot.colorAt(16, 0, 0));
		assertEquals(0, snapshot.lightAt(-1, 0, 0));
	}

	@Test
	void builderResetDoesNotMutateBuiltSnapshot() {
		SectionSnapshotBuilder builder = new SectionSnapshotBuilder().reset(new SectionKey(0, 0, 0));
		builder.setPadded(1, 1, 1, BlockKind.SOLID, 3);
		SectionSnapshot first = builder.build();
		builder.reset(new SectionKey(0, 0, 0));
		SectionSnapshot second = builder.build();

		assertEquals(BlockKind.SOLID, first.kindAt(1, 1, 1));
		assertEquals(BlockKind.AIR, second.kindAt(1, 1, 1));
	}
}
