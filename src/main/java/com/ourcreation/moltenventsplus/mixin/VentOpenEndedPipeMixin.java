package com.ourcreation.moltenventsplus.mixin;

import com.ourcreation.moltenventsplus.compat.VentDrillHarvest;
import com.simibubi.create.content.fluids.OpenEndedPipe;
import com.simibubi.create.foundation.ICapabilityProvider;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = OpenEndedPipe.class, remap = false)
abstract class VentOpenEndedPipeMixin {
    @Unique private ICapabilityProvider<IFluidHandler> moltenVentsPlus$ventHandler;

    @Inject(method = "provideHandler", at = @At("HEAD"), cancellable = true)
    private void moltenVentsPlus$provideVentHandler(CallbackInfoReturnable<ICapabilityProvider<IFluidHandler>> callback) {
        var pipe = (OpenEndedPipe) (Object) this;
        if (!(pipe.getWorld() instanceof ServerLevel server)
                || !VentDrillHarvest.isPipeTarget(server, pipe.getOutputPos())) return;
        if (moltenVentsPlus$ventHandler == null) {
            moltenVentsPlus$ventHandler = ICapabilityProvider.of(new VentDrillHarvest.FluidInput(server, pipe.getOutputPos()));
        }
        callback.setReturnValue(moltenVentsPlus$ventHandler);
    }
}
