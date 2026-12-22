package com.ourcreation.moltenventsplus.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.ourcreation.moltenventsplus.vent.OilVent;
import io.github.hadron13.petrochem.blocks.pumpjack.PumpjackRecipe;
import io.github.hadron13.petrochem.register.PetrochemRecipeTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "io.github.hadron13.petrochem.blocks.pumpjack.PumpjackWellBlockEntity", remap = false)
abstract class PetrochemPumpjackMixin extends BlockEntity {
    @Shadow public PumpjackRecipe currentRecipe;
    @Unique private BlockPos moltenVentsPlus$oilIntake;

    protected PetrochemPumpjackMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Inject(method = "validatePiping", at = @At("HEAD"))
    private void moltenVentsPlus$resetOilIntake(CallbackInfoReturnable<Boolean> callback) {
        moltenVentsPlus$oilIntake = null;
    }

    @WrapOperation(method = "validatePiping", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState moltenVentsPlus$acceptOilVent(Level world, BlockPos pos, Operation<BlockState> original) {
        BlockState state = original.call(world, pos);
        if (state.getBlock() instanceof OilVent.Core && OilVent.enabled()) {
            moltenVentsPlus$oilIntake = pos.immutable();
            return Blocks.BEDROCK.defaultBlockState();
        }
        return state;
    }

    @Inject(method = "updateRecipe", at = @At("HEAD"), cancellable = true)
    private void moltenVentsPlus$useIntakeRecipe(CallbackInfo callback) {
        if (level == null || level.isClientSide || moltenVentsPlus$oilIntake == null || !OilVent.enabled()) return;
        callback.cancel();
        currentRecipe = null;
        if (!(level.getBlockState(moltenVentsPlus$oilIntake).getBlock() instanceof OilVent.Core core)) return;

        var intake = moltenVentsPlus$oilIntake;
        int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE, intake.getX(), intake.getZ()) - 1;
        var surface = new BlockPos(intake.getX(), surfaceY, intake.getZ());
        var biome = level.getBiomeManager().getNoiseBiomeAtPosition(surface);
        var recipeType = PetrochemRecipeTypes.PUMPJACK.<RecipeInput, PumpjackRecipe>getType();
        for (var entry : level.getRecipeManager().getAllRecipesFor(recipeType)) {
            var recipe = entry.value();
            boolean matchesBiome = recipe.biome_tag != null ? biome.is(recipe.biome_tag) : biome.is(recipe.biome);
            if (matchesBiome && core.oil().fluidId().equals(BuiltInRegistries.FLUID.getKey(recipe.getFluidResult().getFluid()))) {
                currentRecipe = recipe;
                return;
            }
        }
    }
}
