package com.barium67.world;

import com.barium67.memory.AllocationMonitor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.material.MapColor;

import java.util.HashMap;

/**
 * Render-thread extraction of Minecraft chunk sections into immutable, worker-safe
 * {@link SectionSnapshot}s.
 *
 * <p>Minecraft world objects are never stored in a snapshot. Only primitive arrays,
 * section coordinates, and an integer material id are copied. Sections that need
 * unloaded neighbor chunks return null and are retried later.</p>
 *
 * <p>Scope of the custom classifier: full-cube blocks with standard block models and no
 * fluid or block entity. Everything else is UNSUPPORTED and stays on the vanilla path.
 * Biome colors and true texture-atlas sampling are not reproduced in this phase; the
 * extracted color is the block's map color.</p>
 */
public final class MinecraftSectionExtractor {
	private final SectionSnapshotBuilder builder = new SectionSnapshotBuilder();
	private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
	private final HashMap<BlockState, StateInfo> stateCache = new HashMap<>();
	private final LevelChunk[] chunkGrid = new LevelChunk[9];

	private record StateInfo(BlockKind kind, int material, int color) {
	}

	public SectionSnapshot extract(ClientLevel level, SectionKey key) {
		if (level == null || key == null) {
			return null;
		}

		// A padded snapshot needs the center chunk and all 8 neighbors to be loaded.
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				LevelChunk chunk = level.getChunkSource().getChunkNow(key.x() + dx, key.z() + dz);
				if (chunk == null) {
					return null;
				}
				chunkGrid[(dx + 1) * 3 + (dz + 1)] = chunk;
			}
		}

		builder.reset(key);
		int originX = key.originX();
		int originY = key.originY();
		int originZ = key.originZ();
		int minY = level.getMinY();
		int maxY = level.getMaxY();

		for (int x = SectionSnapshot.MIN; x <= SectionSnapshot.MAX; x++) {
			int dx = x < 0 ? -1 : (x >= SectionSnapshot.SIZE ? 1 : 0);
			int blockX = originX + x;
			int localX = blockX & 15;

			for (int z = SectionSnapshot.MIN; z <= SectionSnapshot.MAX; z++) {
				int dz = z < 0 ? -1 : (z >= SectionSnapshot.SIZE ? 1 : 0);
				int blockZ = originZ + z;
				int localZ = blockZ & 15;
				LevelChunk chunk = chunkGrid[(dx + 1) * 3 + (dz + 1)];
				LevelChunkSection[] sections = chunk.getSections();

				for (int y = SectionSnapshot.MIN; y <= SectionSnapshot.MAX; y++) {
					int blockY = originY + y;
					BlockKind kind = BlockKind.AIR;
					int material = 0;

					if (blockY >= minY && blockY < maxY) {
						int sectionIndex = chunk.getSectionIndex(blockY);
						if (sectionIndex >= 0 && sectionIndex < sections.length) {
							LevelChunkSection section = sections[sectionIndex];
							if (section != null && !section.hasOnlyAir()) {
								BlockState state = section.getBlockState(localX, blockY & 15, localZ);
								if (!state.isAir()) {
									StateInfo info = stateCache.get(state);
									if (info == null) {
										info = classify(level, state, blockX, blockY, blockZ);
										stateCache.put(state, info);
									}
									kind = info.kind();
									material = info.material();

									if (x >= 0 && x < SectionSnapshot.SIZE
											&& y >= 0 && y < SectionSnapshot.SIZE
											&& z >= 0 && z < SectionSnapshot.SIZE) {
										cursor.set(blockX, blockY, blockZ);
										int light = level.getRawBrightness(cursor, 0) & 15;
										int packedLight = (light << 4) | light;
										builder.setCenter(x, y, z, info.color(), packedLight);
									}
								}
							}
						}
					}

					builder.setPadded(x, y, z, kind, material);
				}
			}
		}

		AllocationMonitor.get().recordSectionExtracted();
		return builder.build();
	}

	private StateInfo classify(ClientLevel level, BlockState state, int blockX, int blockY, int blockZ) {
		cursor.set(blockX, blockY, blockZ);
		BlockKind kind;
		if (state.isAir()) {
			kind = BlockKind.AIR;
		} else if (state.hasBlockEntity()) {
			kind = BlockKind.UNSUPPORTED;
		} else if (!state.getFluidState().isEmpty()) {
			// Fluids have custom height and rendering rules; keep them on the vanilla path.
			kind = BlockKind.UNSUPPORTED;
		} else if (state.getRenderShape() != RenderShape.MODEL) {
			kind = BlockKind.UNSUPPORTED;
		} else if (!Block.isShapeFullBlock(state.getShape(level, cursor))) {
			// Stairs, slabs, fences, plants, doors, and other non-cube shapes.
			kind = BlockKind.UNSUPPORTED;
		} else if (state.isSolidRender()) {
			kind = BlockKind.SOLID;
		} else if (state.getBlock() instanceof HalfTransparentBlock) {
			kind = BlockKind.TRANSLUCENT;
		} else {
			kind = BlockKind.CUTOUT;
		}

		int color = 0xFF808080;
		try {
			MapColor mapColor = state.getMapColor(level, cursor);
			if (mapColor != null && mapColor.col != 0) {
				color = 0xFF000000 | mapColor.col;
			}
		} catch (RuntimeException ignored) {
			// Keep the fallback color if a modded block cannot supply a map color.
		}

		int material = Block.getId(state) & 0x7FFFFFFF;
		return new StateInfo(kind, material, color);
	}

	public void clearCache() {
		stateCache.clear();
	}
}
