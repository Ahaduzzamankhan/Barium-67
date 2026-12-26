package com.barium67.mixin.client;

import com.barium67.core.BariumEngine;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Measures one full client frame. In 26.4.1 {@code runTick(boolean)} is invoked once per
 * rendered frame by the main loop and runs on the render thread.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
	@Inject(method = "runTick(Z)V", at = @At("HEAD"))
	private void barium67$onFrameStart(boolean ticks, CallbackInfo ci) {
		BariumEngine engine = BariumEngine.instance();
		if (engine != null) {
			engine.onFrameStart();
		}
	}

	@Inject(method = "runTick(Z)V", at = @At("RETURN"))
	private void barium67$onFrameEnd(boolean ticks, CallbackInfo ci) {
		BariumEngine engine = BariumEngine.instance();
		if (engine != null) {
			engine.onFrameEnd();
		}
	}
}
