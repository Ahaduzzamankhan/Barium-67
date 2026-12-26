package com.barium67.world;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SectionKeyTest {
	@Test
	void computesOriginsForPositiveAndNegativeBlocks() {
		SectionKey positive = SectionKey.fromBlock(31, 16, 0);
		assertEquals(new SectionKey(1, 1, 0), positive);
		assertEquals(16, positive.originX());
		assertEquals(16, positive.originY());
		assertEquals(0, positive.originZ());

		SectionKey negative = SectionKey.fromBlock(-1, -17, -33);
		assertEquals(new SectionKey(-1, -2, -3), negative);
		assertEquals(-16, negative.originX());
		assertEquals(-32, negative.originY());
		assertEquals(-48, negative.originZ());
	}

	@Test
	void packsAndUnpacksLongKey() {
		SectionKey[] keys = {
				new SectionKey(0, 0, 0),
				new SectionKey(15, -4, -12),
				new SectionKey(-123_456, 511, 222_222),
				new SectionKey(-1, -1, -1)
		};
		for (SectionKey key : keys) {
			assertEquals(key, SectionKey.fromLong(key.asLong()));
		}
	}

	@Test
	void distanceUsesSectionCenter() {
		SectionKey key = new SectionKey(0, 0, 0);
		assertEquals(0.0, key.distanceSquared(8.0, 8.0, 8.0), 0.0001);
		assertEquals(64.0, key.distanceSquared(0.0, 8.0, 8.0), 0.0001);
	}

	@Test
	void compareToIsDeterministic() {
		SectionKey a = new SectionKey(0, 0, 0);
		SectionKey b = new SectionKey(0, 0, 1);
		SectionKey c = new SectionKey(1, 0, 0);
		assertTrue(a.compareTo(b) < 0);
		assertTrue(b.compareTo(c) < 0);
		assertEquals(0, a.compareTo(new SectionKey(0, 0, 0)));
	}
}
