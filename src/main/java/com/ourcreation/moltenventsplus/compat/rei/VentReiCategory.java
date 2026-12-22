package com.ourcreation.moltenventsplus.compat.rei;

import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

record VentReiCategory(CategoryIdentifier<VentReiDisplay> id, Component title, Renderer icon)
        implements DisplayCategory<VentReiDisplay> {
    @Override public CategoryIdentifier<VentReiDisplay> getCategoryIdentifier() { return id; }
    @Override public Component getTitle() { return title; }
    @Override public Renderer getIcon() { return icon; }
    @Override public int getDisplayWidth(VentReiDisplay display) { return 178; }
    @Override public int getDisplayHeight() { return id.equals(VentReiPlugin.GENERATION) ? 96 : 76; }

    @Override
    public List<Widget> setupDisplay(VentReiDisplay display, Rectangle bounds) {
        var widgets = new ArrayList<Widget>();
        widgets.add(Widgets.createRecipeBase(bounds));
        int x = bounds.getCenterX() - 89;
        int y = bounds.getCenterY();
        var inputs = display.getInputEntries();
        var outputs = display.getOutputEntries();
        if (id.equals(VentReiPlugin.GENERATION)) {
            for (int i = 0; i < outputs.size(); i++) {
                int top = y - 8 + (2 * i - outputs.size() + 1) * 14;
                widgets.add(Widgets.createSlot(new Point(x + 19, top)).entries(inputs.get(2 * i)).markInput());
                widgets.add(Widgets.createLabel(new Point(x + 56, top + 4), Component.literal("+")));
                widgets.add(Widgets.createSlot(new Point(x + 77, top)).entries(inputs.get(2 * i + 1)).markInput());
                widgets.add(Widgets.createArrow(new Point(x + 107, top)).disableAnimation());
                widgets.add(Widgets.createSlot(new Point(x + 147, top)).entries(outputs.get(i)).markOutput());
            }
        } else {
            for (int i = 0; i < inputs.size(); i++) {
                widgets.add(Widgets.createSlot(position(x + 36, y, i, inputs.size())).entries(inputs.get(i)).markInput());
            }
            var arrow = Widgets.createArrow(new Point(x + 77, y - 8));
            widgets.add(display.duration > 0 ? arrow.animationDurationTicks(display.duration) : arrow.disableAnimation());
            for (int i = 0; i < outputs.size(); i++) {
                widgets.add(Widgets.createSlot(position(x + 142, y, i, outputs.size())).entries(outputs.get(i)).markOutput());
            }
        }
        return widgets;
    }

    private static Point position(int centerX, int centerY, int index, int count) {
        int columns = count <= 4 ? 2 : 3;
        int rows = (count + columns - 1) / columns;
        int inRow = Math.min(columns, count - index / columns * columns);
        return new Point(centerX - 8 + (2 * (index % columns) - inRow + 1) * 9,
                centerY - 8 + (2 * (index / columns) - rows + 1) * 9);
    }
}
