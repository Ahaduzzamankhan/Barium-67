package com.barium67.world;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Maintains the list of sections that pass frustum culling for the current frame.
 * The output list is reused between frames to avoid per-frame allocations.
 */
public final class VisibilityTracker {
	private final ArrayList<SectionKey> visible = new ArrayList<>();
	private final List<SectionKey> readOnlyVisible = Collections.unmodifiableList(visible);

	public int update(Frustum frustum, Iterable<SectionKey> candidates) {
		visible.clear();
		if (frustum == null) {
			return 0;
		}

		for (SectionKey key : candidates) {
			if (key == null) {
				continue;
			}
			float minX = key.originX();
			float minY = key.originY();
			float minZ = key.originZ();
			if (frustum.isBoxVisible(minX, minY, minZ, minX + SectionKey.SIZE, minY + SectionKey.SIZE, minZ + SectionKey.SIZE)) {
				visible.add(key);
			}
		}
		return visible.size();
	}

	public List<SectionKey> visibleKeys() {
		return readOnlyVisible;
	}

	public int visibleCount() {
		return visible.size();
	}

	public void clear() {
		visible.clear();
	}
}
