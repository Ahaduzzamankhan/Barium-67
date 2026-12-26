package com.barium67.shader;

/**
 * Thrown when GLSL compilation or linking fails. Callers log the message and keep the
 * vanilla fallback path active.
 */
public final class ShaderCompileException extends Exception {
	public ShaderCompileException(String message) {
		super(message);
	}

	public ShaderCompileException(String message, Throwable cause) {
		super(message, cause);
	}
}
