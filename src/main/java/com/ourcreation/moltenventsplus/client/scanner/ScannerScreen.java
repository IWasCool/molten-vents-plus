package com.ourcreation.moltenventsplus.client.scanner;

import com.mojang.blaze3d.systems.RenderSystem;
import com.ourcreation.moltenventsplus.MoltenVentsPlus;
import com.ourcreation.moltenventsplus.VentConfig;
import com.ourcreation.moltenventsplus.scanner.ScannerTarget;
import com.ourcreation.moltenventsplus.scanner.ScannerTarget.Tier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** A small mouse-drag material wheel with an uninterrupted background. */
public final class ScannerScreen extends Screen {
    private static final int RADIUS = 50, INNER = 18, ICON_RADIUS = 34;
    private static final double TURN = Math.PI * 2;
    private static final int ARROW_WIDTH = 20, ARROW_HEIGHT = 22, ARROW_GAP = 4;
    private static final int CHEVRON_WIDTH = 11, CHEVRON_HEIGHT = 17;
    private static final ResourceLocation WHEEL = ResourceLocation.fromNamespaceAndPath(
            MoltenVentsPlus.MODID, "textures/gui/surveyor_wheel.png");
    private static final ResourceLocation WHEEL_SELECTED = ResourceLocation.fromNamespaceAndPath(
            MoltenVentsPlus.MODID, "textures/gui/surveyor_wheel_selected.png");
    private static final ResourceLocation WHEEL_ARROWS = ResourceLocation.fromNamespaceAndPath(
            MoltenVentsPlus.MODID, "textures/gui/surveyor_wheel_arrows.png");
    private final List<Tier> availableTiers = Arrays.stream(Tier.values()).filter(Tier::available).toList();
    private Tier tier;
    private List<ScannerTarget> targets;
    private Button[] choices = new Button[0];
    private ItemStack[] icons = new ItemStack[0];
    private Button previousWheel, nextWheel;
    private int cx, cy, hovered = -1;
    private boolean keyboard, pressedArrow;

    public ScannerScreen() {
        super(Component.translatable("item.create_water_vents.molten_vent_surveyor"));
        Tier saved = VentConfig.CLIENT_SPEC.isLoaded() ? VentConfig.SCANNER_WHEEL.get() : Tier.WATER;
        tier = availableTiers.contains(saved) ? saved : availableTiers.getFirst();
    }

    @Override protected void init() {
        cx = width / 2;
        cy = height / 2;
        pressedArrow = false;
        previousWheel = addRenderableWidget(wheelArrow(cx - RADIUS - ARROW_GAP - ARROW_WIDTH, -1));
        nextWheel = addRenderableWidget(wheelArrow(cx + RADIUS + ARROW_GAP + 1, 1));
        showWheel(tier);
    }

    private Button wheelArrow(int left, int step) {
        return new Button(left, cy - ARROW_HEIGHT / 2, ARROW_WIDTH, ARROW_HEIGHT, Component.empty(),
                b -> cycleType(step), narration -> narration.get()) {
            @Override protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
                int x = getX() + (getWidth() - CHEVRON_WIDTH) / 2;
                int y = getY() + (getHeight() - CHEVRON_HEIGHT) / 2;
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                g.blit(WHEEL_ARROWS, x, y, step < 0 ? 0 : CHEVRON_WIDTH, 0,
                        CHEVRON_WIDTH, CHEVRON_HEIGHT, CHEVRON_WIDTH * 2, CHEVRON_HEIGHT);
                RenderSystem.disableBlend();
            }
        };
    }

    private Tier adjacentTier(int step) {
        int next = Math.floorMod(availableTiers.indexOf(tier) + step, availableTiers.size());
        return availableTiers.get(next);
    }

    private void cycleType(int step) {
        showWheel(adjacentTier(step));
        if (VentConfig.CLIENT_SPEC.isLoaded()) {
            VentConfig.SCANNER_WHEEL.set(tier);
            VentConfig.SCANNER_WHEEL.save();
        }
    }

    private void showWheel(Tier selectedTier) {
        for (var choice : choices) {
            if (getFocused() == choice) setFocused(null);
            removeWidget(choice);
        }
        tier = selectedTier;
        previousWheel.setMessage(typeName(adjacentTier(-1)));
        nextWheel.setMessage(typeName(adjacentTier(1)));
        targets = ScannerTarget.forTier(tier);
        choices = new Button[targets.size()];
        icons = new ItemStack[targets.size()];
        hovered = -1;
        for (int i = 0; i < targets.size(); i++) {
            var target = targets.get(i);
            icons[i] = target.icon();
            double angle = choiceAngle(i);
            int x = cx + (int) Math.round(Math.cos(angle) * ICON_RADIUS);
            int y = cy + (int) Math.round(Math.sin(angle) * ICON_RADIUS);
            var label = Component.translatable("scanner.create_water_vents.tier_option", target.label(),
                    Component.translatable("scanner.create_water_vents.distance", target.radius()));
            choices[i] = addWidget(new Button(x - 17, y - 14, 34, 28, label,
                    b -> confirm(target), narration -> narration.get()) {});
        }
    }

    private static Component typeName(Tier tier) {
        return Component.translatable("scanner.create_water_vents.mode." + tier.name().toLowerCase(Locale.ROOT));
    }

    private static int sector(double x, double y, int count) {
        double step = TURN / count;
        double angle = (Math.atan2(y, x) + Math.PI / 2 + step / 2 + TURN) % TURN;
        return Math.min(count - 1, (int) (angle / step));
    }

    private double choiceAngle(int choice) {
        if (tier == Tier.OIL) return choice == 0 ? Math.PI : 0;
        return -Math.PI / 2 + choice * TURN / targets.size();
    }

    private void point(double x, double y) {
        keyboard = false;
        double dx = x - cx, dy = y - cy;
        double radius = dx * dx + dy * dy;
        if (radius < INNER * INNER || radius > RADIUS * RADIUS) hovered = -1;
        else if (tier == Tier.OIL) hovered = dx < 0 ? 0 : 1;
        else hovered = sector(dx, dy, targets.size());
    }

    private void confirm(ScannerTarget target) {
        if (target.tier() == tier && ScannerClient.canScan()) ScannerClient.scan(target);
    }

    @Override public void mouseMoved(double x, double y) { point(x, y); super.mouseMoved(x, y); }

    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        point(x, y);
        return button == 0 || button == 1 || super.mouseDragged(x, y, button, dx, dy);
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (button == 1 && hasShiftDown()) { ScannerClient.stopScan(); onClose(); return true; }
        if (button == 0 || button == 1) {
            point(x, y);
            pressedArrow = previousWheel.isMouseOver(x, y) || nextWheel.isMouseOver(x, y);
            if (pressedArrow && button == 0) super.mouseClicked(x, y, button);
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    @Override public boolean mouseReleased(double x, double y, int button) {
        if (button == 1 && hasShiftDown()) { ScannerClient.stopScan(); onClose(); return true; }
        if (button == 0 || button == 1) {
            point(x, y);
            if (pressedArrow) {
                pressedArrow = false;
                super.mouseReleased(x, y, button);
                return true;
            }
            if (hovered >= 0) confirm(targets.get(hovered));
            return true;
        }
        return super.mouseReleased(x, y, button);
    }

    @Override public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key >= GLFW.GLFW_KEY_1 && key < GLFW.GLFW_KEY_1 + choices.length) {
            hovered = key - GLFW.GLFW_KEY_1; keyboard = true;
            setFocused(choices[hovered]);
            confirm(targets.get(hovered));
            return true;
        }
        if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN) {
            int step = key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_UP ? -1 : 1;
            if (tier == Tier.OIL && (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT)) {
                hovered = key == GLFW.GLFW_KEY_LEFT ? 0 : 1;
            } else {
                hovered = hovered < 0 ? 0 : Math.floorMod(hovered + step, choices.length);
            }
            keyboard = true; setFocused(choices[hovered]); return true;
        }
        if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_SPACE) && hovered >= 0
                && getFocused() != previousWheel && getFocused() != nextWheel) {
            confirm(targets.get(hovered)); return true;
        }
        boolean handled = super.keyPressed(key, scanCode, modifiers);
        if (key == GLFW.GLFW_KEY_TAB) {
            keyboard = true;
            hovered = -1;
            for (int i = 0; i < choices.length; i++) if (getFocused() == choices[i]) hovered = i;
        }
        return handled;
    }

    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        if (!keyboard) point(mouseX, mouseY);
        renderWheel(g);
        for (int i = 0; i < choices.length; i++) {
            var button = choices[i];
            g.renderItem(icons[i], button.getX() + (button.getWidth() - 16) / 2,
                    button.getY() + (button.getHeight() - 16) / 2);
        }
        line(g, title, cy - RADIUS - 18, 0xFFDCDFD9);
    }

    private void renderWheel(GuiGraphics g) {
        int size = RADIUS * 2 + 1;
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(1, 1, 1, 1);
        if (hovered < 0) {
            g.blit(WHEEL, cx - RADIUS, cy - RADIUS, 0, 0, size, size, size, size);
        } else if (tier == Tier.OIL) {
            // Join the two adjacent highlight frames on the selected side of the wheel.
            int upper = hovered == 0 ? 5 : 1;
            int lower = hovered == 0 ? 4 : 2;
            g.blit(WHEEL_SELECTED, cx - RADIUS, cy - RADIUS,
                    0, upper * size, size, RADIUS + 1, size, size * 6);
            g.blit(WHEEL_SELECTED, cx - RADIUS, cy + 1,
                    0, lower * size + RADIUS + 1, size, RADIUS, size, size * 6);
        } else {
            g.blit(WHEEL_SELECTED, cx - RADIUS, cy - RADIUS,
                    0, hovered * size, size, size, size, size * 6);
        }
        RenderSystem.disableBlend();
    }

    private void line(GuiGraphics g, Component text, int y, int color) {
        var clipped = font.substrByWidth(text, Math.max(40, width - 20));
        g.drawCenteredString(font, Language.getInstance().getVisualOrder(clipped), cx, y, color);
    }

    @Override public boolean isPauseScreen() { return false; }
}
