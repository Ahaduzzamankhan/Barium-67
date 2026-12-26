package com.barium67.core;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.device.DeviceInfo;
import com.mojang.renderpearl.api.device.GpuDevice;
import org.lwjgl.opengl.GL11;

/**
 * Immutable snapshot of the graphics backend that Minecraft selected at startup.
 *
 * <p>Minecraft 26.4 reports its active backend through {@code DeviceInfo.backendName()}.
 * The OpenGL backend returns {@code "OpenGL"}; the Vulkan backend returns {@code "Vulkan"}.
 * Barium 67 targets OpenGL only, so raw LWJGL calls are made only after the backend name
 * confirms OpenGL and only from the render thread.</p>
 */
public record BariumCapabilities(
		String backendName,
		String deviceName,
		String vendorName,
		String driverInfo,
		String deviceType,
		String glVersion,
		String glRenderer,
		String glVendor,
		int maxTextureSize,
		boolean openGl
) {
	public static final String OPENGL_BACKEND_NAME = "OpenGL";
	public static final String UNAVAILABLE = "unavailable";

	public static boolean isOpenGlBackend(String backendName) {
		return backendName != null && OPENGL_BACKEND_NAME.equalsIgnoreCase(backendName.trim());
	}

	/**
	 * Probes the active RenderPearl device. Must be called on the render thread for the
	 * OpenGL string queries; backend identification itself is safe anywhere.
	 */
	public static BariumCapabilities probe() {
		GpuDevice device = RenderSystem.tryGetDevice();
		if (device == null) {
			return unavailable();
		}

		DeviceInfo info = device.getDeviceInfo();
		String backendName = safe(info.backendName());
		String deviceName = safe(info.name());
		String vendorName = safe(info.vendorName());
		String driverInfo = safe(info.driverInfo());
		String deviceType = info.type() == null ? UNAVAILABLE : info.type().name();
		boolean openGl = isOpenGlBackend(backendName);

		String glVersion = null;
		String glRenderer = null;
		String glVendor = null;
		int maxTextureSize = -1;

		if (openGl && RenderSystem.isOnRenderThread()) {
			try {
				glVersion = GL11.glGetString(GL11.GL_VERSION);
				glRenderer = GL11.glGetString(GL11.GL_RENDERER);
				glVendor = GL11.glGetString(GL11.GL_VENDOR);
				maxTextureSize = GL11.glGetInteger(GL11.GL_MAX_TEXTURE_SIZE);
			} catch (RuntimeException | LinkageError e) {
				// Keep the backend identity even when a driver rejects a query.
				glVersion = null;
				glRenderer = null;
				glVendor = null;
				maxTextureSize = -1;
			}
		}

		return new BariumCapabilities(backendName, deviceName, vendorName, driverInfo, deviceType,
				glVersion, glRenderer, glVendor, maxTextureSize, openGl);
	}

	public static BariumCapabilities unavailable() {
		return new BariumCapabilities(UNAVAILABLE, UNAVAILABLE, UNAVAILABLE, UNAVAILABLE, UNAVAILABLE,
				null, null, null, -1, false);
	}

	public String describe() {
		if (openGl) {
			return "backend=" + backendName
					+ ", device=" + deviceName
					+ ", vendor=" + vendorName
					+ ", driver=" + driverInfo
					+ ", type=" + deviceType
					+ ", glVersion=" + (glVersion == null ? UNAVAILABLE : glVersion)
					+ ", glRenderer=" + (glRenderer == null ? UNAVAILABLE : glRenderer)
					+ ", glVendor=" + (glVendor == null ? UNAVAILABLE : glVendor)
					+ ", maxTextureSize=" + maxTextureSize;
		}

		return "backend=" + backendName + ", device=" + deviceName + ", vendor=" + vendorName
				+ ", driver=" + driverInfo + ", type=" + deviceType;
	}

	private static String safe(String value) {
		return value == null || value.isBlank() ? UNAVAILABLE : value;
	}
}
