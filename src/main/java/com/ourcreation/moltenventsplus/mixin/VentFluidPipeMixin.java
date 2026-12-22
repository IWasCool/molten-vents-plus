package com.ourcreation.moltenventsplus.mixin;

import com.ourcreation.moltenventsplus.compat.VentDrillHarvest;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FluidPipeBlock.class, remap = false)
abstract class VentFluidPipeMixin {
    @Inject(method = "canConnectTo", at = @At("RETURN"), cancellable = true)
    private static void moltenVentsPlus$connectVentOutlet(BlockAndTintGetter level, BlockPos target,
                                                          BlockState state, Direction side,
                                                          CallbackInfoReturnable<Boolean> callback) {
        if (!callback.getReturnValue() && VentDrillHarvest.isPipeTarget(level, target)) {
            callback.setReturnValue(true);
        }
    }
}
