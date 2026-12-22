package com.ourcreation.moltenventsplus.vent;

import com.ourcreation.moltenventsplus.VentConfig;
import com.ourcreation.moltenventsplus.registry.VentRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;

import static com.ourcreation.moltenventsplus.MoltenVentsPlus.MODID;

public enum OilVent {
    DESALTED_OIL("desalted_oil", OreStone.SCORIA),
    PETROLEUM("petroleum", OreStone.SCORCHIA);

    private final ResourceLocation fluidId;
    private final ResourceLocation blockId;
    private final OreStone hostStone;

    OilVent(String id, OreStone hostStone) {
        fluidId = ResourceLocation.fromNamespaceAndPath("petrochem", id);
        blockId = ResourceLocation.fromNamespaceAndPath(MODID, id + "_vent");
        this.hostStone = hostStone;
    }

    public ResourceLocation id() { return blockId; }
    public ResourceLocation fluidId() { return fluidId; }
    public BlockState hostRock() { return hostStone.output(VentTier.MOLTEN).defaultBlockState(); }

    public static boolean enabled() {
        return VentConfig.SPEC.isLoaded() && VentConfig.ENABLE_OIL_VENTS.get()
                && ModList.get().isLoaded("petrochem")
                && BuiltInRegistries.FLUID.containsKey(DESALTED_OIL.fluidId)
                && BuiltInRegistries.FLUID.containsKey(PETROLEUM.fluidId);
    }

    public static final class Core extends Block implements EntityBlock {
        private final OilVent oil;

        public Core(OilVent oil, Properties properties) {
            super(properties);
            this.oil = oil;
        }
        public OilVent oil() { return oil; }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return OilVent.enabled() ? super.getStateForPlacement(context) : null;
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new Reservoir(pos, state);
        }

    }

    /** Keep the previous block entity ID loadable in worlds that already contain oil vents. */
    public static final class Reservoir extends BlockEntity {
        public Reservoir(BlockPos pos, BlockState state) {
            super(VentRegistry.OIL_ENTITY.get(), pos, state);
        }
    }
}
