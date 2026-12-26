package com.barium67.mesh;

import com.barium67.world.BlockKind;
import com.barium67.world.SectionKey;
import com.barium67.world.SectionSnapshot;

import java.util.Arrays;
import java.util.function.Supplier;

/**
 * Face-culling greedy mesher for full-cube blocks.
 *
 * <p>Faces are merged only when layer, material, color, light, face shade and AO are
 * identical across the rectangle. AO that varies inside a face prevents merging so the
 * per-vertex ambient occlusion stays correct. Unsupported blocks and fluids produce no
 * geometry; callers must keep the vanilla fallback for them.</p>
 */
public final class GreedyMesher {
	public static final long EMPTY_SLOT = Long.MIN_VALUE;
	public static final int AUX_AO_MASK = 0xFF;
	public static final int AUX_MERGEABLE = 1 << 8;

	private final Supplier<MeshScratch> scratchSupplier;

	public GreedyMesher() {
		this(MeshScratch::new);
	}

	public GreedyMesher(Supplier<MeshScratch> scratchSupplier) {
		this.scratchSupplier = scratchSupplier;
	}

	public MeshBuildResult mesh(SectionSnapshot snapshot, long generation) {
		return mesh(snapshot, generation, scratchSupplier.get());
	}

	/**
	 * Meshes with caller-provided reusable scratch data. Workers use this so no builder
	 * or mask array is allocated per task.
	 */
	public MeshBuildResult mesh(SectionSnapshot snapshot, long generation, MeshScratch scratch) {
		long start = System.nanoTime();
		ChunkMesh solid = buildLayer(snapshot, generation, MeshLayer.SOLID, scratch);
		ChunkMesh cutout = buildLayer(snapshot, generation, MeshLayer.CUTOUT, scratch);
		ChunkMesh translucent = buildLayer(snapshot, generation, MeshLayer.TRANSLUCENT, scratch);
		return new MeshBuildResult(snapshot.key(), generation, solid, cutout, translucent, System.nanoTime() - start);
	}

	private ChunkMesh buildLayer(SectionSnapshot snapshot, long generation, MeshLayer layer, MeshScratch scratch) {
		ChunkMeshBuilder builder = scratch.builder;
		builder.begin(layer);

		for (BlockFace face : BlockFace.values()) {
			for (int slice = 0; slice < SectionSnapshot.SIZE; slice++) {
				fillMask(snapshot, face, slice, layer, scratch);
				emitMask(scratch, builder, face, slice, layer);
			}
		}

		if (builder.isEmpty()) {
			// Reset the builder counters without allocating a mesh.
			builder.begin(layer);
			return null;
		}
		return builder.finish(snapshot.key(), generation);
	}

	private void fillMask(SectionSnapshot snapshot, BlockFace face, int slice, MeshLayer layer, MeshScratch scratch) {
		long[] maskKey = scratch.maskKey;
		int[] maskAux = scratch.maskAux;
		Arrays.fill(maskKey, EMPTY_SLOT);
		Arrays.fill(maskAux, 0);

		for (int iv = 0; iv < SectionSnapshot.SIZE; iv++) {
			for (int iu = 0; iu < SectionSnapshot.SIZE; iu++) {
				int x = face.cellCoord(0, iu, iv, slice);
				int y = face.cellCoord(1, iu, iv, slice);
				int z = face.cellCoord(2, iu, iv, slice);

				BlockKind kind = snapshot.kindAt(x, y, z);
				if (MeshLayer.forKind(kind) != layer) {
					continue;
				}

				int material = snapshot.materialAt(x, y, z);
				int nx = x + face.normalX;
				int ny = y + face.normalY;
				int nz = z + face.normalZ;
				BlockKind neighborKind = snapshot.kindAt(nx, ny, nz);
				int neighborMaterial = snapshot.materialAt(nx, ny, nz);
				if (!BlockFace.isFaceVisible(kind, material, neighborKind, neighborMaterial)) {
					continue;
				}

				int color = snapshot.colorAt(x, y, z);
				int light = snapshot.lightAt(x, y, z);
				int aoPacked = computeAo(snapshot, face, x, y, z, nx, ny, nz);
				boolean mergeable = isUniformAo(aoPacked);

				int index = (iv << 4) | iu;
				maskKey[index] = packKey(material, color, light);
				maskAux[index] = aoPacked | (mergeable ? AUX_MERGEABLE : 0);
			}
		}
	}

	private static long packKey(int material, int color, int light) {
		long rgb = color & 0x00FFFFFFL;
		return (material & 0xFFFFFFFFL) | (rgb << 32) | ((long) (light & 0xFF) << 56);
	}

	private static int unpackMaterial(long key) {
		return (int) key;
	}

	private static int unpackColor(long key) {
		return 0xFF000000 | (int) ((key >>> 32) & 0x00FFFFFFL);
	}

	private static int unpackLight(long key) {
		return (int) ((key >>> 56) & 0xFFL);
	}

	private static int computeAo(SectionSnapshot snapshot, BlockFace face, int x, int y, int z,
			int nx, int ny, int nz) {
		int packed = 0;
		for (int corner = 0; corner < 4; corner++) {
			boolean highU = (corner & 1) != 0;
			boolean highV = (corner & 2) != 0;
			int su = highU ? 1 : -1;
			int sv = highV ? 1 : -1;

			int s1x = nx;
			int s1y = ny;
			int s1z = nz;
			int s2x = nx;
			int s2y = ny;
			int s2z = nz;
			int cx = nx;
			int cy = ny;
			int cz = nz;

			if (face.duAxis == 0) {
				s1x += su;
				cx += su;
			} else if (face.duAxis == 1) {
				s1y += su;
				cy += su;
			} else {
				s1z += su;
				cz += su;
			}
			if (face.dvAxis == 0) {
				s2x += sv;
				cx += sv;
			} else if (face.dvAxis == 1) {
				s2y += sv;
				cy += sv;
			} else {
				s2z += sv;
				cz += sv;
			}

			boolean side1 = snapshot.kindAt(s1x, s1y, s1z) == BlockKind.SOLID;
			boolean side2 = snapshot.kindAt(s2x, s2y, s2z) == BlockKind.SOLID;
			boolean cornerSolid = snapshot.kindAt(cx, cy, cz) == BlockKind.SOLID;

			int ao;
			if (side1 && side2) {
				ao = 0;
			} else {
				ao = 3 - (side1 ? 1 : 0) - (side2 ? 1 : 0) - (cornerSolid ? 1 : 0);
			}
			packed |= (ao & 3) << (corner * 2);
		}
		return packed;
	}

	private static boolean isUniformAo(int packed) {
		int first = packed & 3;
		return ((packed >>> 2) & 3) == first
				&& ((packed >>> 4) & 3) == first
				&& ((packed >>> 6) & 3) == first;
	}

	private void emitMask(MeshScratch scratch, ChunkMeshBuilder builder, BlockFace face, int slice, MeshLayer layer) {
		long[] maskKey = scratch.maskKey;
		int[] maskAux = scratch.maskAux;

		for (int iv = 0; iv < SectionSnapshot.SIZE; iv++) {
			for (int iu = 0; iu < SectionSnapshot.SIZE; iu++) {
				int startIndex = (iv << 4) | iu;
				long key = maskKey[startIndex];
				if (key == EMPTY_SLOT) {
					continue;
				}
				int aux = maskAux[startIndex];
				boolean mergeable = (aux & AUX_MERGEABLE) != 0;

				int width = 1;
				if (mergeable) {
					while (iu + width < SectionSnapshot.SIZE) {
						int idx = startIndex + width;
						if (maskKey[idx] != key || maskAux[idx] != aux) {
							break;
						}
						width++;
					}
				}

				int height = 1;
				if (mergeable) {
					heightLoop:
					while (iv + height < SectionSnapshot.SIZE) {
						int rowStart = ((iv + height) << 4) | iu;
						for (int k = 0; k < width; k++) {
							if (maskKey[rowStart + k] != key || maskAux[rowStart + k] != aux) {
								break heightLoop;
							}
						}
						height++;
					}
				}

				emitQuad(builder, face, slice, iu, iv, width, height, key, aux, layer);

				for (int dv = 0; dv < height; dv++) {
					int rowStart = ((iv + dv) << 4) | iu;
					for (int du = 0; du < width; du++) {
						maskKey[rowStart + du] = EMPTY_SLOT;
					}
				}
				iu += width - 1;
			}
		}
	}

	private static void emitQuad(ChunkMeshBuilder builder, BlockFace face, int slice,
			int u0, int v0, int width, int height, long key, int aux, MeshLayer layer) {
		int u1 = u0 + width;
		int v1 = v0 + height;
		int material = unpackMaterial(key);
		int color = unpackColor(key);
		if (layer == MeshLayer.TRANSLUCENT) {
			color = (color & 0x00FFFFFF) | 0xB4000000;
		}
		int packedLightInput = unpackLight(key);
		int tile = material & VertexFormat.UV_TILE_MASK;
		int shade = (int) (face.shade * 255.0f + 0.5f);
		int flags = layer.ordinal() | (layer == MeshLayer.SOLID ? 0 : 1 << 2);
		int packedLightWord = VertexFormat.packLight(packedLightInput, shade, flags);
		int aoPacked = aux & AUX_AO_MASK;

		// Corner order: (u0,v0), (u1,v0), (u1,v1), (u0,v1) -> CCW from outside.
		int[] uu = { u0, u1, u1, u0 };
		int[] vv = { v0, v0, v1, v1 };
		int[] uvU16 = { 0, width * 16, width * 16, 0 };
		int[] uvV16 = { 0, 0, height * 16, height * 16 };

		for (int corner = 0; corner < 4; corner++) {
			int px = face.planeCoord(0, uu[corner], vv[corner], slice) * VertexFormat.POSITION_UNITS_PER_BLOCK;
			int py = face.planeCoord(1, uu[corner], vv[corner], slice) * VertexFormat.POSITION_UNITS_PER_BLOCK;
			int pz = face.planeCoord(2, uu[corner], vv[corner], slice) * VertexFormat.POSITION_UNITS_PER_BLOCK;
			int ao = (aoPacked >>> (corner * 2)) & 3;
			int packedPosition = VertexFormat.packPosition(px, py, pz, face.ordinal(), ao);
			int packedUv = VertexFormat.packUv(tile, uvU16[corner], uvV16[corner]);
			builder.addVertex(packedPosition, packedUv, color, packedLightWord);
		}
		builder.addQuadIndices();
	}
}
