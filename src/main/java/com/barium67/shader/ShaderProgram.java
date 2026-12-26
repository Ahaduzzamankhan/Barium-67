package com.barium67.shader;

import org.lwjgl.opengl.GL20;

import java.util.HashMap;
import java.util.Map;

/**
 * Compiled and linked OpenGL program. Must be created, used and closed on the render
 * thread with Minecraft's OpenGL context current.
 */
public final class ShaderProgram implements AutoCloseable {
	private final String name;
	private final int programId;
	private final Map<String, Integer> uniformCache = new HashMap<>();
	private boolean closed;

	private ShaderProgram(String name, int programId) {
		this.name = name;
		this.programId = programId;
	}

	public static ShaderProgram compile(String name, String vertexSource, String fragmentSource) throws ShaderCompileException {
		int vertexShader = GL20.glCreateShader(GL20.GL_VERTEX_SHADER);
		int fragmentShader = GL20.glCreateShader(GL20.GL_FRAGMENT_SHADER);
		int program = 0;
		try {
			compileShader(vertexShader, vertexSource, name + " (vertex)");
			compileShader(fragmentShader, fragmentSource, name + " (fragment)");

			program = GL20.glCreateProgram();
			GL20.glAttachShader(program, vertexShader);
			GL20.glAttachShader(program, fragmentShader);
			GL20.glLinkProgram(program);
			if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == 0) {
				String log = GL20.glGetProgramInfoLog(program, 8192);
				throw new ShaderCompileException("Link failed for " + name + ": " + log);
			}
			return new ShaderProgram(name, program);
		} catch (ShaderCompileException e) {
			if (program != 0) {
				GL20.glDeleteProgram(program);
			}
			throw e;
		} finally {
			GL20.glDeleteShader(vertexShader);
			GL20.glDeleteShader(fragmentShader);
		}
	}

	private static void compileShader(int shaderId, String source, String label) throws ShaderCompileException {
		GL20.glShaderSource(shaderId, source);
		GL20.glCompileShader(shaderId);
		if (GL20.glGetShaderi(shaderId, GL20.GL_COMPILE_STATUS) == 0) {
			String log = GL20.glGetShaderInfoLog(shaderId, 8192);
			throw new ShaderCompileException("Compile failed for " + label + ": " + log);
		}
	}

	public String name() {
		return name;
	}

	public void use() {
		GL20.glUseProgram(programId);
	}

	public int uniform(String uniformName) {
		return uniformCache.computeIfAbsent(uniformName, key -> GL20.glGetUniformLocation(programId, key));
	}

	public void setViewProjection(float[] columnMajorMatrix) {
		int location = uniform("uViewProj");
		if (location >= 0) {
			GL20.glUniformMatrix4fv(location, false, columnMajorMatrix);
		}
	}

	public void setVec3(String uniformName, float x, float y, float z) {
		int location = uniform(uniformName);
		if (location >= 0) {
			GL20.glUniform3f(location, x, y, z);
		}
	}

	public void setFloat(String uniformName, float value) {
		int location = uniform(uniformName);
		if (location >= 0) {
			GL20.glUniform1f(location, value);
		}
	}

	@Override
	public void close() {
		if (!closed) {
			closed = true;
			GL20.glDeleteProgram(programId);
			uniformCache.clear();
		}
	}
}
