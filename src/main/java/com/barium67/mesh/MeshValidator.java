package com.barium67.mesh;

/**
 * Structural validation of CPU meshes before upload.
 */
public final class MeshValidator {
	public record Result(boolean valid, String message) {
		public static Result ok() {
			return new Result(true, "ok");
		}

		public static Result fail(String message) {
			return new Result(false, message);
		}
	}

	private MeshValidator() {
	}

	public static Result validate(ChunkMesh mesh) {
		if (mesh == null) {
			return Result.fail("mesh is null");
		}
		if (mesh.isEmpty()) {
			return Result.fail("mesh is empty");
		}
		if (mesh.vertexCount() % VertexFormat.VERTICES_PER_QUAD != 0) {
			return Result.fail("vertex count is not a multiple of 4: " + mesh.vertexCount());
		}
		if (mesh.indexCount() % VertexFormat.INDICES_PER_QUAD != 0) {
			return Result.fail("index count is not a multiple of 6: " + mesh.indexCount());
		}
		if (mesh.vertexData().length != mesh.vertexCount() * VertexFormat.INTS_PER_VERTEX) {
			return Result.fail("vertex array length mismatch");
		}
		if (mesh.quadCount() * VertexFormat.INDICES_PER_QUAD != mesh.indexCount()) {
			return Result.fail("quad count does not match index count");
		}

		int[] vertices = mesh.vertexData();
		for (int v = 0; v < mesh.vertexCount(); v++) {
			int base = v * VertexFormat.INTS_PER_VERTEX;
			int pos = vertices[base];
			int normal = VertexFormat.unpackNormal(pos);
			if (normal > BlockFace.EAST.ordinal()) {
				return Result.fail("invalid normal ordinal " + normal + " at vertex " + v);
			}
			if (VertexFormat.unpackX(pos) > VertexFormat.MAX_POSITION_UNIT
					|| VertexFormat.unpackY(pos) > VertexFormat.MAX_POSITION_UNIT
					|| VertexFormat.unpackZ(pos) > VertexFormat.MAX_POSITION_UNIT) {
				return Result.fail("position out of range at vertex " + v);
			}
		}

		int[] indices = mesh.indices();
		int maxIndex = mesh.vertexCount() - 1;
		for (int i = 0; i < indices.length; i++) {
			int index = indices[i];
			if (index < 0 || index > maxIndex) {
				return Result.fail("index " + index + " out of range at position " + i);
			}
		}
		return Result.ok();
	}
}
