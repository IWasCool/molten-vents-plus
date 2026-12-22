package com.ourcreation.moltenventsplus.compat.rei;

import dev.architectury.fluid.FluidStack;
import dev.architectury.hooks.fluid.FluidStackHooks;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.entry.renderer.EntryRenderer;
import me.shedaniel.rei.api.client.gui.widgets.Tooltip;
import me.shedaniel.rei.api.client.gui.widgets.TooltipContext;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.util.EntryStacks;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.level.material.Fluid;

/** Use GUI lighting only in our fluid slots. Keep REI fluid matching, amounts and tooltips. */
record VentReiFluid(EntryRenderer<FluidStack> original) implements EntryRenderer<FluidStack> {
    static EntryStack<FluidStack> bucket(Fluid fluid) {
        return of(fluid, FluidStack.bucketAmount());
    }

    static EntryStack<FluidStack> of(Fluid fluid, long amount) {
        var entry = EntryStacks.of(fluid, amount);
        return entry.withRenderer(new VentReiFluid(entry.getRenderer()));
    }

    @Override
    public void render(EntryStack<FluidStack> entry, GuiGraphics graphics, Rectangle bounds, int x, int y, float delta) {
        var fluid = entry.getValue();
        var sprite = FluidStackHooks.getStillTexture(fluid);
        if (sprite == null) {
            original.render(entry, graphics, bounds, x, y, delta);
            return;
        }
        int color = FluidStackHooks.getColor(fluid);
        graphics.blit(bounds.x, bounds.y, 0, bounds.width, bounds.height, sprite,
                (color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, 1);
    }

    @Override
    public Tooltip getTooltip(EntryStack<FluidStack> entry, TooltipContext context) {
        return original.getTooltip(entry, context);
    }
}
