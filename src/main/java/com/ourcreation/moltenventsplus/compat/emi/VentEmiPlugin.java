package com.ourcreation.moltenventsplus.compat.emi;

import com.ourcreation.moltenventsplus.compat.*;
import com.ourcreation.moltenventsplus.registry.*;
import com.ourcreation.moltenventsplus.vent.*;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import dev.emi.emi.api.*;
import dev.emi.emi.api.recipe.*;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.*;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.fml.ModList;

import java.util.EnumMap;

import static com.ourcreation.moltenventsplus.MoltenVentsPlus.MODID;

/** Native EMI integration, also used when JEI supplies Create processing through JEMI. */
@EmiEntrypoint
public final class VentEmiPlugin implements EmiPlugin {
    private static final ResourceLocation CREATE_CRUSHING = ResourceLocation.parse("create:crushing");
    private static final ResourceLocation BRIDGED_SCORIA = ResourceLocation.fromNamespaceAndPath(
            "jei", "/" + MODID + "/milling/impure_scoria");
    public static final EmiRecipeCategory VENTS = category(ResourceLocation.fromNamespaceAndPath(MODID, "vent_generation"), MODID + ".jei.title",
            EmiStack.of(VentRegistry.block(VentTier.WATER, OreStone.ASURINE, true)));

    private static EmiRecipeCategory category(ResourceLocation id, String translation, EmiStack icon) {
        return new EmiRecipeCategory(id, icon) {
            @Override public Component getName() {
                return Component.translatable(translation);
            }
        };
    }

    @Override
    public void register(EmiRegistry registry) {
        registry.addCategory(VENTS);
        VentGeneration.recipes().forEach(page -> registry.addRecipe(new MaterialRecipe(page)));
        for (var stone : OreStone.values()) for (var tier : VentTier.values()) for (boolean active : new boolean[]{false, true})
            registry.addWorkstation(VENTS, EmiStack.of(BuiltInRegistries.ITEM.get(VentRegistry.ventId(tier, stone, active))));
        boolean externalLava = SuperheatedFluidRegistry.hasProvider();
        boolean showOil = OilVent.enabled();
        registry.removeEmiStacks(stack -> {
            if (stack.getKey() instanceof Fluid fluid)
                return externalLava && SuperheatedFluidRegistry.isFallback(fluid);
            var item = stack.getItemStack();
            if (item.isEmpty()) return false;
            if (item.getItem() instanceof BlockItem block && block.getBlock() instanceof OilVent.Core)
                return !showOil;
            return externalLava && item.is(SuperheatedFluidRegistry.BUCKET.get());
        });
        if (ModList.get().isLoaded("jei")) {
            // JEMI imports Create's crushing fallback before JEI hides millstone-only Scoria.
            registry.removeRecipes(recipe -> BRIDGED_SCORIA.equals(recipe.getId())
                    && CREATE_CRUSHING.equals(recipe.getCategory().getId()));
        } else {
            registerProcessing(registry);
        }
    }

    private static void registerProcessing(EmiRegistry registry) {
        var categories = new EnumMap<VentProcessing, EmiRecipeCategory>(VentProcessing.class);
        for (var type : VentProcessing.values()) {
            var item = type.workstation();
            var station = EmiStack.of(item);
            var category = category(type.id, item.getDescriptionId(), station);
            categories.put(type, category);
            registry.addCategory(category);
            registry.addWorkstation(category, station);
        }
        for (RecipeHolder<?> holder : registry.getRecipeManager().getRecipes()) {
            var type = VentProcessing.category(holder);
            if (type != null && holder.value() instanceof ProcessingRecipe<?, ?> recipe) {
                registry.addRecipe(new VentProcessingEmiRecipe(categories.get(type), holder, recipe));
            }
        }
    }

    public static final class MaterialRecipe extends BasicEmiRecipe {
        public final VentGeneration page;

        private MaterialRecipe(VentGeneration page) {
            super(VENTS, ResourceLocation.fromNamespaceAndPath(MODID, "/" + page.id().getPath()), 178, 96);
            this.page = page;
            for (var row : page.rows()) {
                inputs.add(EmiIngredient.of(row.fluids().stream().map(EmiStack::of).toList(), 1000));
                catalysts.add(EmiStack.of(row.vent()));
                outputs.add(EmiStack.of(row.output()));
            }
        }

        @Override public boolean supportsRecipeTree() { return false; }
        @Override public void addWidgets(WidgetHolder widgets) {
            for (int i = 0; i < page.rows().size(); i++) {
                int y = 7 + i * 30;
                widgets.addSlot(inputs.get(i), 19, y);
                widgets.addText(Component.literal("+"), 54, y + 5, 0xFFFFFF, false);
                widgets.addSlot(catalysts.get(i), 77, y).catalyst(true);
                widgets.addTexture(EmiTexture.EMPTY_ARROW, 107, y + 1);
                widgets.addSlot(outputs.get(i), 147, y).recipeContext(this);
            }
        }
    }

}
