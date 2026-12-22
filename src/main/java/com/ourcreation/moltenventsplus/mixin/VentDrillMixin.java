package com.ourcreation.moltenventsplus.mixin;

import com.ourcreation.moltenventsplus.compat.VentDrillHarvest;
import com.simibubi.create.content.kinetics.base.BlockBreakingKineticBlockEntity;
import com.simibubi.create.content.kinetics.drill.DrillBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = DrillBlockEntity.class, remap = false)
abstract class VentDrillMixin extends BlockBreakingKineticBlockEntity implements VentDrillHarvest.FluidBuffer {
    @Unique private static final int moltenVentsPlus$BUCKET = 1000;
    @Unique private static final int moltenVentsPlus$FLOW_TIMEOUT = 20;
    @Unique private BlockPos moltenVentsPlus$output;
    @Unique private FluidStack moltenVentsPlus$fluid = FluidStack.EMPTY;
    @Unique private long moltenVentsPlus$lastFill = Long.MIN_VALUE;
    @Unique private long moltenVentsPlus$retryAfter;

    protected VentDrillMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public int moltenVentsPlus$fill(BlockPos pos, FluidStack resource, IFluidHandler.FluidAction action) {
        if (!(level instanceof ServerLevel server) || !pos.equals(getBreakingPos())
                || VentDrillHarvest.collector(server, pos) == null) return 0;
        boolean sameFluid = pos.equals(moltenVentsPlus$output)
                && FluidStack.isSameFluidSameComponents(moltenVentsPlus$fluid, resource);
        int stored = sameFluid ? moltenVentsPlus$fluid.getAmount() : 0;
        int accepted = Math.min(resource.getAmount(), moltenVentsPlus$BUCKET - stored);
        if (accepted > 0 && action.execute()) {
            moltenVentsPlus$output = pos.immutable();
            moltenVentsPlus$fluid = resource.copyWithAmount(stored + accepted);
            moltenVentsPlus$lastFill = server.getGameTime();
            setChanged();
        }
        return accepted;
    }

    @Override
    public boolean canBreak(BlockState state, float hardness) {
        if (!super.canBreak(state, hardness)) return false;
        if (!(level instanceof ServerLevel server) || moltenVentsPlus$output == null
                || !moltenVentsPlus$output.equals(getBreakingPos())) return true;

        long now = server.getGameTime();
        var target = VentDrillHarvest.find(server, moltenVentsPlus$output, state);
        if (target == null || VentDrillHarvest.collector(server, moltenVentsPlus$output) == null) return true;
        if (moltenVentsPlus$hasBucket(target)) return now >= moltenVentsPlus$retryAfter;

        // Resume ordinary drilling once the pump stops delivering fluid.
        return moltenVentsPlus$lastFill < now - moltenVentsPlus$FLOW_TIMEOUT;
    }

    @Inject(method = "onBlockBroken", at = @At("HEAD"), cancellable = true)
    private void moltenVentsPlus$harvest(BlockState state, CallbackInfo callback) {
        if (!(level instanceof ServerLevel server) || !getBreakingPos().equals(moltenVentsPlus$output)) return;
        var target = VentDrillHarvest.find(server, moltenVentsPlus$output, state);
        var collector = target == null ? null : VentDrillHarvest.collector(server, moltenVentsPlus$output);
        if (collector == null || !moltenVentsPlus$hasBucket(target)) {
            moltenVentsPlus$clearBuffer();
            return;
        }
        // Create computes loot in place for its cobblestone generator too. A full collector
        // keeps the bucket and retries later, so the drill never destroys the output for space.
        var drops = Block.getDrops(state, server, moltenVentsPlus$output, null);
        for (var drop : drops) {
            if (!collector.insert(drop.copy(), true).isEmpty()) {
                moltenVentsPlus$retryAfter = server.getGameTime() + moltenVentsPlus$FLOW_TIMEOUT;
                callback.cancel();
                return;
            }
        }
        if (!target.consumeUse(server, state.getBlock())) {
            moltenVentsPlus$clearBuffer();
            return;
        }
        moltenVentsPlus$fluid = FluidStack.EMPTY;
        moltenVentsPlus$lastFill = server.getGameTime();
        moltenVentsPlus$retryAfter = 0;
        setChanged();
        for (var drop : drops) {
            var remainder = collector.insert(drop, false);
            if (!remainder.isEmpty()) Block.popResource(server, moltenVentsPlus$output, remainder);
        }
        server.levelEvent(2001, moltenVentsPlus$output, Block.getId(state));
        callback.cancel();
    }

    @Unique
    private boolean moltenVentsPlus$hasBucket(VentDrillHarvest.Target target) {
        return moltenVentsPlus$fluid.getAmount() == moltenVentsPlus$BUCKET
                && moltenVentsPlus$fluid.getFluid().is(target.tier().input);
    }

    @Unique
    private void moltenVentsPlus$clearBuffer() {
        moltenVentsPlus$output = null;
        moltenVentsPlus$fluid = FluidStack.EMPTY;
        moltenVentsPlus$lastFill = Long.MIN_VALUE;
        moltenVentsPlus$retryAfter = 0;
        setChanged();
    }

    @Override
    public void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket || moltenVentsPlus$fluid.isEmpty() || moltenVentsPlus$output == null) return;
        tag.putLong("MvpVentOutput", moltenVentsPlus$output.asLong());
        tag.put("MvpVentFluid", moltenVentsPlus$fluid.save(registries));
        tag.putLong("MvpVentLastFill", moltenVentsPlus$lastFill);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) return;
        moltenVentsPlus$output = tag.contains("MvpVentOutput") ? BlockPos.of(tag.getLong("MvpVentOutput")) : null;
        moltenVentsPlus$fluid = FluidStack.parseOptional(registries, tag.getCompound("MvpVentFluid"));
        if (moltenVentsPlus$fluid.getAmount() > moltenVentsPlus$BUCKET) moltenVentsPlus$fluid.setAmount(moltenVentsPlus$BUCKET);
        moltenVentsPlus$lastFill = tag.getLong("MvpVentLastFill");
        moltenVentsPlus$retryAfter = 0;
    }
}
