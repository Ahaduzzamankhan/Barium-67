package com.barium67.shader;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShaderIncludeResolverTest {
	private static Map<String, String> sampleFiles() {
		Map<String, String> files = new HashMap<>();
		files.put("terrain.frag", "#version 330 core\n#include \"common/lighting.glsl\"\nvoid main() {}\n");
		files.put("common/lighting.glsl", "float light() { return 1.0; }\n");
		return files;
	}

	@Test
	void inlinesRelativeIncludes() throws IOException {
		Map<String, String> files = sampleFiles();
		String resolved = ShaderIncludeResolver.resolve("terrain.frag", files::get);

		assertTrue(resolved.contains("#version 330 core"));
		assertTrue(resolved.contains("float light() { return 1.0; }"));
		assertEquals(-1, resolved.indexOf("#include"));
	}

	@Test
	void handlesNestedIncludesRelativeToIncludingFile() throws IOException {
		Map<String, String> files = new HashMap<>();
		files.put("root.glsl", "#include \"common/a.glsl\"\nroot\n");
		files.put("common/a.glsl", "#include \"b.glsl\"\na\n");
		files.put("common/b.glsl", "b\n");

		String resolved = ShaderIncludeResolver.resolve("root.glsl", files::get);

		assertTrue(resolved.contains("b"));
		assertTrue(resolved.contains("a"));
		assertTrue(resolved.contains("root"));
	}

	@Test
	void rejectsMissingInclude() {
		Map<String, String> files = new HashMap<>();
		files.put("a.glsl", "#include \"missing.glsl\"\n");
		assertThrows(IOException.class, () -> ShaderIncludeResolver.resolve("a.glsl", files::get));
	}

	@Test
	void rejectsIncludeCycle() {
		Map<String, String> files = new HashMap<>();
		files.put("a.glsl", "#include \"b.glsl\"\n");
		files.put("b.glsl", "#include \"a.glsl\"\n");
		IOException error = assertThrows(IOException.class, () -> ShaderIncludeResolver.resolve("a.glsl", files::get));
		assertTrue(error.getMessage().contains("cycle"));
	}

	@Test
	void rejectsMalformedInclude() {
		Map<String, String> files = new HashMap<>();
		files.put("a.glsl", "#include common/lighting.glsl\n");
		assertThrows(IOException.class, () -> ShaderIncludeResolver.resolve("a.glsl", files::get));
	}

	@Test
	void resourceFilesExistAndResolveFromClasspath() throws IOException {
		// The Java classpath used by tests contains src/main/resources through Loom.
		for (ShaderManager.Variant variant : ShaderManager.Variant.values()) {
			String vertex = ShaderIncludeResolver.resolve(variant.vertex, path -> {
				try (var stream = ShaderManager.class.getClassLoader().getResourceAsStream(ShaderManager.ROOT + path)) {
					return stream == null ? null : new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
				} catch (IOException e) {
					return null;
				}
			});
			assertTrue(vertex.contains("#version 330 core"), "vertex shader must declare GLSL 330 for " + variant);
			String fragment = ShaderIncludeResolver.resolve(variant.fragment, path -> {
				try (var stream = ShaderManager.class.getClassLoader().getResourceAsStream(ShaderManager.ROOT + path)) {
					return stream == null ? null : new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
				} catch (IOException e) {
					return null;
				}
			});
			assertTrue(fragment.contains("#version 330 core"), "fragment shader must declare GLSL 330 for " + variant);
		}
	}
}
