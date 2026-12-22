package com.ourcreation.moltenventsplus.mixin;

import com.ourcreation.moltenventsplus.compat.VentDrillHarvest;
import com.simibubi.create.content.fluids.FluidPropagator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FluidPropagator.class, remap = false)
abstract class VentFluidPropagatorMixin {
    @Inject(method = "isOpenEnd", at = @At("RETURN"), cancellable = true)
    private static void moltenVentsPlus$allowVentOutlet(BlockGetter level, BlockPos pipe, Direction towards,
                                                        CallbackInfoReturnable<Boolean> callback) {
        // Keep the same open pipe endpoint when the vent replaces the fluid with solid stone.
        if (!callback.getReturnValue() && VentDrillHarvest.isPipeTarget(level, pipe.relative(towards))) {
            callback.setReturnValue(true);
        }
    }
}
