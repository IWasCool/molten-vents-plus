package com.ourcreation.moltenventsplus.compat.rei;

import com.ourcreation.moltenventsplus.compat.VentGeneration;
import com.ourcreation.moltenventsplus.compat.VentProcessing;
import com.ourcreation.moltenventsplus.registry.SuperheatedFluidRegistry;
import com.ourcreation.moltenventsplus.registry.VentRegistry;
import com.ourcreation.moltenventsplus.vent.OilVent;
import com.ourcreation.moltenventsplus.vent.OreStone;
import com.ourcreation.moltenventsplus.vent.VentTier;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import me.shedaniel.rei.api.client.registry.entry.EntryRegistry;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.util.EntryStacks;
import me.shedaniel.rei.forge.REIPluginClient;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.RecipeHolder;

import static com.ourcreation.moltenventsplus.MoltenVentsPlus.MODID;

@REIPluginClient
public final class VentReiPlugin implements REIClientPlugin {
    static final CategoryIdentifier<VentReiDisplay> GENERATION = CategoryIdentifier.of(MODID, "vent_generation");

    @Override
    public void registerCategories(CategoryRegistry registry) {
        var icon = EntryStacks.of(VentRegistry.block(VentTier.WATER, OreStone.ASURINE, true));
        registry.add(new VentReiCategory(GENERATION, Component.translatable(MODID + ".jei.title"), icon));
        for (var tier : VentTier.values()) {
            for (var stone : OreStone.values()) {
                for (boolean active : new boolean[]{false, true}) {
                    BuiltInRegistries.ITEM.getOptional(VentRegistry.ventId(tier, stone, active))
                            .ifPresent(item -> registry.addWorkstations(GENERATION, EntryStacks.of(item)));
                }
            }
        }
        for (var type : VentProcessing.values()) {
            CategoryIdentifier<VentReiDisplay> id = CategoryIdentifier.of(type.id);
            var item = type.workstation();
            var station = EntryStacks.of(item);
            registry.add(new VentReiCategory(id, item.getDescription(), station));
            registry.addWorkstations(id, station);
        }
    }

    @Override
    public void registerDisplays(DisplayRegistry registry) {
        for (var page : VentGeneration.recipes()) registry.add(VentReiDisplay.generation(page));
        registry.registerFiller(RecipeHolder.class, holder -> {
            var type = VentProcessing.category(holder);
            if (type == null || !(holder.value() instanceof ProcessingRecipe<?, ?> recipe)) return null;
            return VentReiDisplay.processing(type, holder.id(), recipe);
        });
    }

    @Override
    public void registerEntries(EntryRegistry registry) {
        if (!OilVent.enabled()) {
            for (var oil : OilVent.values()) registry.removeEntry(EntryStacks.of(BuiltInRegistries.ITEM.get(oil.id())));
        }
        if (SuperheatedFluidRegistry.hasProvider()) {
            registry.removeEntry(EntryStacks.of(SuperheatedFluidRegistry.BUCKET.get()));
            registry.removeEntry(EntryStacks.of(SuperheatedFluidRegistry.SOURCE.get()));
            registry.removeEntry(EntryStacks.of(SuperheatedFluidRegistry.FLOWING.get()));
        }
    }
}
