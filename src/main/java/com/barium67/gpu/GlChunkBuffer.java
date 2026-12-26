package com.barium67.gpu;

import com.barium67.mesh.ChunkMesh;
import com.barium67.mesh.MeshValidator;
import com.barium67.mesh.VertexFormat;
import com.barium67.memory.AllocationMonitor;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

/**
 * VAO + VBO + EBO for one section layer mesh. Created and destroyed only on the render
 * thread with the OpenGL context current.
 */
public final class GlChunkBuffer implements AutoCloseable {
	private final int vao;
	private final int vbo;
	private final int ebo;
	private final int indexCount;
	private final int vertexCount;
	private final long byteSize;
	private boolean closed;

	public GlChunkBuffer(ChunkMesh mesh) {
		MeshValidator.Result validation = MeshValidator.validate(mesh);
		if (!validation.valid()) {
			throw new IllegalArgumentException("Invalid mesh: " + validation.message());
		}
		this.vertexCount = mesh.vertexCount();
		this.indexCount = mesh.indexCount();
		this.byteSize = mesh.byteSize();

		this.vao = GL30.glGenVertexArrays();
		this.vbo = GL15.glGenBuffers();
		this.ebo = GL15.glGenBuffers();

		GL30.glBindVertexArray(vao);
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
		GL15.glBufferData(GL15.GL_ARRAY_BUFFER, mesh.vertexData(), GL15.GL_STATIC_DRAW);
		GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, ebo);
		GL15.glBufferData(GL15.GL_ELEMENT_ARRAY_BUFFER, mesh.indices(), GL15.GL_STATIC_DRAW);

		int stride = VertexFormat.BYTES_PER_VERTEX;
		for (int attribute = 0; attribute < VertexFormat.INTS_PER_VERTEX; attribute++) {
			GL20.glEnableVertexAttribArray(attribute);
			GL30.glVertexAttribIPointer(attribute, 1, GL11.GL_INT, stride, (long) attribute * Integer.BYTES);
		}
		GL30.glBindVertexArray(0);
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);

		AllocationMonitor.get().recordGpuBufferCreated(byteSize);
	}

	public void draw() {
		if (closed) {
			return;
		}
		GL30.glBindVertexArray(vao);
		GL11.glDrawElements(GL11.GL_TRIANGLES, indexCount, GL11.GL_UNSIGNED_INT, 0L);
	}

	public int vertexCount() {
		return vertexCount;
	}

	public int indexCount() {
		return indexCount;
	}

	public long byteSize() {
		return byteSize;
	}

	@Override
	public void close() {
		if (closed) {
			return;
		}
		closed = true;
		GL30.glBindVertexArray(0);
		GL15.glDeleteBuffers(ebo);
		GL15.glDeleteBuffers(vbo);
		GL30.glDeleteVertexArrays(vao);
		AllocationMonitor.get().recordGpuBufferDestroyed(byteSize);
	}
}
