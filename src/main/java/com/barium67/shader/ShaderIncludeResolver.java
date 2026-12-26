package com.barium67.shader;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * Resolves {@code #include "relative/path.glsl"} directives without a GL context.
 * Includes are relative to the including file. Missing files, cycles and excessive
 * nesting fail with an {@link IOException} so shader loading fails safely.
 */
public final class ShaderIncludeResolver {
	private static final int MAX_DEPTH = 16;
	private static final String INCLUDE_PREFIX = "#include";

	private ShaderIncludeResolver() {
	}

	public static String resolve(String path, Function<String, String> loader) throws IOException {
		return resolveFile(path, loader, new HashSet<>(), new ArrayList<>(), 0);
	}

	private static String resolveFile(String path, Function<String, String> loader,
			Set<String> active, List<String> stack, int depth) throws IOException {
		if (depth > MAX_DEPTH) {
			throw new IOException("Shader include depth exceeded at " + path);
		}
		if (!active.add(path)) {
			throw new IOException("Shader include cycle: " + String.join(" -> ", stack) + " -> " + path);
		}
		stack.add(path);
		try {
			String source = loader.apply(path);
			if (source == null) {
				throw new IOException("Shader resource not found: " + path);
			}
			StringBuilder out = new StringBuilder(source.length() + 64);
			String[] lines = source.split("\\R", -1);
			for (String line : lines) {
				String trimmed = line.trim();
				if (trimmed.startsWith(INCLUDE_PREFIX)) {
					String target = parseIncludePath(trimmed);
					if (target == null) {
						throw new IOException("Malformed include in " + path + ": " + trimmed);
					}
					String resolvedPath = resolveRelative(path, target);
					out.append(resolveFile(resolvedPath, loader, active, stack, depth + 1));
					out.append('\n');
				} else {
					out.append(line).append('\n');
				}
			}
			return out.toString();
		} finally {
			stack.remove(stack.size() - 1);
			active.remove(path);
		}
	}

	private static String parseIncludePath(String line) throws IOException {
		int firstQuote = line.indexOf('"');
		int secondQuote = line.indexOf('"', firstQuote + 1);
		if (firstQuote < 0 || secondQuote < 0 || secondQuote == firstQuote + 1) {
			return null;
		}
		return line.substring(firstQuote + 1, secondQuote);
	}

	private static String resolveRelative(String currentPath, String target) {
		// Simple POSIX-style normalization; shader paths never use '..' outside root.
		int slash = currentPath.lastIndexOf('/');
		String base = slash < 0 ? "" : currentPath.substring(0, slash + 1);
		String combined = target.startsWith("/") ? target.substring(1) : base + target;
		String[] parts = combined.split("/");
		StringBuilder normalized = new StringBuilder();
		for (String part : parts) {
			if (part.isEmpty() || ".".equals(part)) {
				continue;
			}
			if ("..".equals(part)) {
				int cut = normalized.lastIndexOf("/");
				if (cut >= 0) {
					normalized.setLength(cut);
				} else {
					normalized.setLength(0);
				}
			} else {
				if (normalized.length() > 0) {
					normalized.append('/');
				}
				normalized.append(part);
			}
		}
		return normalized.toString();
	}
}
