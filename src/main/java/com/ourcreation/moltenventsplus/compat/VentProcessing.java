package com.ourcreation.moltenventsplus.compat;

import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

import static com.ourcreation.moltenventsplus.MoltenVentsPlus.MODID;

/** Create supplies JEI directly. Standalone viewers use the same live recipe holders. */
public enum VentProcessing {
    MILLING("milling", "millstone", AllRecipeTypes.MILLING),
    CRUSHING("crushing", "crushing_wheel", AllRecipeTypes.CRUSHING),
    COMPACTING("compacting", "mechanical_press", AllRecipeTypes.COMPACTING);

    private static final ResourceLocation QOL_LAVA = ResourceLocation.parse("createqol:compacting/superheated_lava");
    private static final Set<String> CREATE_OVERRIDES = Set.of(
            "crushing/asurine", "crushing/asurine_recycling",
            "crushing/crimsite", "crushing/crimsite_recycling",
            "crushing/ochrum", "crushing/ochrum_recycling",
            "crushing/veridium", "crushing/veridium_recycling");
    private static final VentProcessing[] TYPES = values();

    public final ResourceLocation id;
    private final ResourceLocation station;
    private final AllRecipeTypes type;

    VentProcessing(String path, String station, AllRecipeTypes type) {
        this.id = ResourceLocation.fromNamespaceAndPath(MODID, path);
        this.station = ResourceLocation.fromNamespaceAndPath("create", station);
        this.type = type;
    }

    public Item workstation() { return BuiltInRegistries.ITEM.get(station); }

    @Nullable
    public static VentProcessing category(RecipeHolder<?> holder) {
        var id = holder.id();
        if (!MODID.equals(id.getNamespace()) && !QOL_LAVA.equals(id)
                && !("create".equals(id.getNamespace()) && CREATE_OVERRIDES.contains(id.getPath()))) return null;
        if (holder.value() instanceof ProcessingRecipe<?, ?> recipe) {
            for (var category : TYPES) {
                if (recipe.getType() == category.type.getType()) return category;
            }
        }
        return null;
    }
}
