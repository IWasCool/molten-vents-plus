package com.ourcreation.moltenventsplus.compat;

import com.ourcreation.moltenventsplus.registry.VentRegistry;
import com.ourcreation.moltenventsplus.vent.MoltenVentReserve;
import com.ourcreation.moltenventsplus.vent.OreStone;
import com.ourcreation.moltenventsplus.vent.VentBlockEntity;
import com.ourcreation.moltenventsplus.vent.VentTier;
import com.simibubi.create.content.kinetics.belt.behaviour.DirectBeltInputBehaviour;
import com.simibubi.create.content.kinetics.drill.DrillBlock;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

public final class VentDrillHarvest {
    private static final Direction[] DIRECTIONS = Direction.values();

    private VentDrillHarvest() {}

    private static final class Materials {
        private static final Map<Block, Material> BY_OUTPUT = build();

        private static Map<Block, Material> build() {
            var materials = new HashMap<Block, Material>();
            for (VentTier tier : VentTier.values()) {
                for (OreStone stone : OreStone.values()) {
                    Block output = stone.output(tier);
                    var core = BuiltInRegistries.BLOCK.getOptional(VentRegistry.ventId(tier, stone, true));
                    if (output != Blocks.AIR && core.isPresent()) {
                        materials.put(output, new Material(tier, output.defaultBlockState(), core.get()));
                    }
                }
            }
            return Map.copyOf(materials);
        }
    }

    public static boolean isPipeTarget(BlockGetter level, BlockPos pos) {
        return level instanceof ServerLevel server && server.hasChunkAt(pos)
                && find(server, pos, server.getBlockState(pos)) != null && drill(server, pos) != null;
    }

    @Nullable
    public static Target find(ServerLevel level, BlockPos pos, BlockState state) {
        var material = Materials.BY_OUTPUT.get(state.getBlock());
        if (material == null || state != material.output() || level.restoringBlockSnapshots
                || !level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS)) return null;
        for (Direction direction : DIRECTIONS) {
            var corePos = pos.relative(direction);
            if (!level.hasChunkAt(corePos) || !level.getBlockState(corePos).is(material.activeCore())) continue;
            var entity = level.getBlockEntity(corePos);
            if (entity instanceof VentBlockEntity vent
                    && (material.tier() == VentTier.SUPERHEATED || vent.remainingWaterUses() > 0)
                    || entity instanceof MoltenVentReserve reserve && reserve.moltenVentsPlus$remainingUses() != 0) {
                return new Target(material.tier(), entity);
            }
        }
        return null;
    }

    @Nullable
    public static Insertion collector(ServerLevel level, BlockPos pos) {
        BlockPos below = pos.below();
        var belt = BlockEntityBehaviour.get(level, below, DirectBeltInputBehaviour.TYPE);
        if (belt != null && belt.canInsertFromSide(Direction.UP)) {
            return (stack, simulate) -> belt.handleInsertion(stack, Direction.UP, simulate);
        }
        var inventory = level.getCapability(Capabilities.ItemHandler.BLOCK, below, Direction.UP);
        return inventory == null ? null
                : (stack, simulate) -> ItemHandlerHelper.insertItemStacked(inventory, stack, simulate);
    }

    @Nullable
    private static FluidBuffer drill(ServerLevel level, BlockPos pos) {
        for (Direction direction : DIRECTIONS) {
            BlockPos drillPos = pos.relative(direction);
            if (!level.hasChunkAt(drillPos)) continue;
            if (level.getBlockEntity(drillPos) instanceof FluidBuffer drill
                    && level.getBlockState(drillPos).getValue(DrillBlock.FACING) == direction.getOpposite()) {
                return drill;
            }
        }
        return null;
    }

    public record Target(VentTier tier, BlockEntity core) {
        public boolean consumeUse(ServerLevel level, Block output) {
            return switch (tier) {
                case WATER -> ((VentBlockEntity) core).consumeWaterUse(level, output);
                case MOLTEN -> ((MoltenVentReserve) core).moltenVentsPlus$consumeUse();
                case SUPERHEATED -> true;
            };
        }
    }

    public interface FluidBuffer {
        int moltenVentsPlus$fill(BlockPos pos, FluidStack fluid, IFluidHandler.FluidAction action);
    }

    @FunctionalInterface
    public interface Insertion {
        ItemStack insert(ItemStack stack, boolean simulate);
    }

    private record Material(VentTier tier, BlockState output, Block activeCore) {}

    public record FluidInput(ServerLevel level, BlockPos output) implements IFluidHandler {
        @Override public int getTanks() { return 1; }
        @Override public FluidStack getFluidInTank(int tank) { return FluidStack.EMPTY; }
        @Override public int getTankCapacity(int tank) { return 1000; }
        @Override public FluidStack drain(FluidStack resource, FluidAction action) { return FluidStack.EMPTY; }
        @Override public FluidStack drain(int amount, FluidAction action) { return FluidStack.EMPTY; }

        @Override
        public boolean isFluidValid(int tank, FluidStack fluid) {
            if (tank != 0 || fluid.isEmpty() || !level.hasChunkAt(output)) return false;
            var target = find(level, output, level.getBlockState(output));
            return target != null && fluid.getFluid().is(target.tier().input);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (!isFluidValid(0, resource)) return 0;
            var drill = drill(level, output);
            return drill == null ? 0 : drill.moltenVentsPlus$fill(output, resource, action);
        }
    }
}
