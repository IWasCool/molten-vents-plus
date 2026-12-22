package com.ourcreation.moltenventsplus.compat.rei;

import com.ourcreation.moltenventsplus.compat.VentGeneration;
import com.ourcreation.moltenventsplus.compat.VentProcessing;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.basic.BasicDisplay;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import me.shedaniel.rei.api.common.util.EntryStacks;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

final class VentReiDisplay extends BasicDisplay {
    private final CategoryIdentifier<VentReiDisplay> category;
    final int duration;

    private VentReiDisplay(CategoryIdentifier<VentReiDisplay> category, ResourceLocation id,
                           List<EntryIngredient> inputs, List<EntryIngredient> outputs, int duration) {
        super(inputs, outputs, Optional.of(id));
        this.category = category;
        this.duration = duration;
    }

    static VentReiDisplay generation(VentGeneration page) {
        var inputs = new ArrayList<EntryIngredient>();
        var outputs = new ArrayList<EntryIngredient>();
        for (var row : page.rows()) {
            inputs.add(EntryIngredient.of(row.fluids().stream().map(VentReiFluid::bucket).toList()));
            inputs.add(EntryIngredients.of(row.vent()));
            outputs.add(EntryIngredients.of(row.output()));
        }
        return new VentReiDisplay(VentReiPlugin.GENERATION, page.id(), inputs, outputs, 0);
    }

    static VentReiDisplay processing(VentProcessing type, ResourceLocation id, ProcessingRecipe<?, ?> recipe) {
        var inputs = new ArrayList<>(EntryIngredients.ofIngredients(recipe.getIngredients()));
        for (var ingredient : recipe.getFluidIngredients()) {
            inputs.add(EntryIngredient.of(Arrays.stream(ingredient.getFluids())
                    .map(fluid -> VentReiFluid.of(fluid.getFluid(), ingredient.amount())).toList()));
        }
        var outputs = new ArrayList<EntryIngredient>();
        for (var result : recipe.getRollableResults()) {
            var stack = EntryStacks.of(result.getStack());
            if (result.getChance() < 1) {
                // Preserve fractional rolls such as 0.1% and 1.25% for netherite scrap.
                var percent = new BigDecimal(Float.toString(result.getChance())).movePointRight(2);
                stack.tooltip(Component.translatable("create.recipe.processing.chance",
                        percent.stripTrailingZeros().toPlainString()).withStyle(ChatFormatting.GOLD));
            }
            outputs.add(EntryIngredient.of(stack));
        }
        for (var fluid : recipe.getFluidResults()) {
            outputs.add(EntryIngredient.of(VentReiFluid.of(fluid.getFluid(), fluid.getAmount())));
        }
        return new VentReiDisplay(CategoryIdentifier.of(type.id), id, inputs, outputs, recipe.getProcessingDuration());
    }

    @Override public CategoryIdentifier<?> getCategoryIdentifier() { return category; }

    @Override
    public List<EntryIngredient> getRequiredEntries() {
        // The three generation rows are alternatives, not ingredients for a single craft.
        return category.equals(VentReiPlugin.GENERATION) ? List.of() : getInputEntries();
    }
}
