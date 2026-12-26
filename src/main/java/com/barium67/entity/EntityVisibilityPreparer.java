package com.barium67.entity;

import com.barium67.world.Frustum;

/**
 * CPU-side visibility preparation for entities. It only decides which entity boxes
 * would be visible; entity rendering itself remains vanilla in this phase.
 */
public final class EntityVisibilityPreparer {
	public record EntityBox(int id, float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
		public boolean isValid() {
			return maxX >= minX && maxY >= minY && maxZ >= minZ;
		}
	}

	private int[] visibleIds = new int[256];
	private int count;

	/**
	 * Selects entity boxes that are inside the frustum and within the distance limit.
	 * Reuses the output array between calls.
	 */
	public int selectVisible(Frustum frustum, Iterable<EntityBox> entities,
			double cameraX, double cameraY, double cameraZ, double maxDistanceSquared) {
		count = 0;
		if (frustum == null || entities == null) {
			return 0;
		}

		for (EntityBox box : entities) {
			if (box == null || !box.isValid()) {
				continue;
			}
			double cx = (box.minX() + box.maxX()) * 0.5 - cameraX;
			double cy = (box.minY() + box.maxY()) * 0.5 - cameraY;
			double cz = (box.minZ() + box.maxZ()) * 0.5 - cameraZ;
			if (cx * cx + cy * cy + cz * cz > maxDistanceSquared) {
				continue;
			}
			if (!frustum.isBoxVisible(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
				continue;
			}
			if (count == visibleIds.length) {
				int[] grown = new int[visibleIds.length * 2];
				System.arraycopy(visibleIds, 0, grown, 0, visibleIds.length);
				visibleIds = grown;
			}
			visibleIds[count++] = box.id();
		}
		return count;
	}

	public int visibleCount() {
		return count;
	}

	public int visibleId(int index) {
		if (index < 0 || index >= count) {
			throw new IndexOutOfBoundsException(index);
		}
		return visibleIds[index];
	}

	public void clear() {
		count = 0;
	}
}
