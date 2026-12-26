package com.barium67.mixin.client;

import com.barium67.core.TerrainIntegration;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Notifies the experimental terrain overlay when a client chunk block changes, so only
 * the affected section (and border neighbors) are re-extracted instead of waiting for
 * the periodic refresh. Vanilla behavior is not changed.
 */
@Mixin(LevelChunk.class)
public abstract class LevelChunkMixin {
	@Inject(
			method = "setBlockState(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Lnet/minecraft/world/level/block/state/BlockState;",
			at = @At("RETURN"))
	private void barium67$onSetBlockState(BlockPos pos, BlockState state, int flags, CallbackInfoReturnable<BlockState> cir) {
		if (cir.getReturnValue() != null) {
			TerrainIntegration.onBlockChanged((LevelChunk) (Object) this, pos);
		}
	}
}
