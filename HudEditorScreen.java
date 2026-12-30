package dev.nebula.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public class HudEditorScreen extends Screen {
    private Hud.Box dragged;
    private double offX, offY;

    public HudEditorScreen() { super(Text.literal("Nebula HUD")); }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        c.fill(0, 0, width, height, 0x60000000);
        Hud.draw(c, delta, true);
        String hint = "Drag panels with the mouse. ESC saves.";
        Draw.text(c, hint, (width - Draw.width(hint)) / 2, height - 20, Draw.TEXT);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (Hud.Box b : Hud.BOXES) {
            if (b.module.enabled && mx >= b.x && mx < b.x + b.w && my >= b.y && my < b.y + b.h) {
                dragged = b;
                offX = mx - b.x;
                offY = my - b.y;
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragged == null) return false;
        dragged.x = (int) (mx - offX);
        dragged.y = (int) (my - offY);
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragged = null;
        return true;
    }

    @Override
    public void removed() { Config.save(); }

    @Override
    public boolean shouldPause() { return false; }
}
