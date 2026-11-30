package com.winterclient;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Drag = move, wheel = scale, right-click = background, middle-click = color, Up/Down = opacity. */
public class HudEditorScreen extends Screen {
    static final int[] PALETTE = {0xFFFFFF, 0x7FEFFF, 0x4FA8FF, 0xFFD84F, 0xFF6B6B, 0x7CFF8F};
    Mod drag, last;

    public HudEditorScreen() { super(Text.literal("HUD Editor")); }
    @Override public boolean shouldPause() { return false; }
    @Override public void renderBackground(DrawContext c, int mx, int my, float d) {}
    @Override public void removed() { Config.save(); }

    Mod hit(double mx, double my) {
        for (int i = Modules.ALL.size() - 1; i >= 0; i--) {
            Mod m = Modules.ALL.get(i);
            if (m.enabled && m.painter != null && mx >= m.x && my >= m.y && mx < m.x + m.w * m.scale && my < m.y + m.h * m.scale) return m;
        }
        return null;
    }

    @Override public void render(DrawContext c, int mx, int my, float d) {
        c.fill(0, 0, width, height, 0x55050A14);
        Mod h = hit(mx, my); if (h != null) last = h;
        for (Mod m : Modules.ALL) {
            if (!m.enabled || m.painter == null) continue;
            int x = (int) m.x, y = (int) m.y, w = (int) (m.w * m.scale), hh = (int) (m.h * m.scale);
            int col = m == h || m == drag ? 0xFF7FEFFF : 0xAA4FA8FF;
            c.fill(x - 1, y - 1, x + w + 1, y, col); c.fill(x - 1, y + hh, x + w + 1, y + hh + 1, col);
            c.fill(x - 1, y, x, y + hh, col); c.fill(x + w, y, x + w + 1, y + hh, col);
        }
        String t = "HUD Editor - drag: move | wheel: scale | Up/Down: opacity | right-click: background | middle-click: color | Esc: done";
        c.drawCenteredTextWithShadow(textRenderer, t, width / 2, height - 14, 0xFF7FEFFF);
        super.render(c, mx, my, d);
    }

    @Override public boolean mouseClicked(Click click, boolean dbl) {
        Mod m = hit(click.x(), click.y());
        if (m == null) return super.mouseClicked(click, dbl);
        last = m; int b = click.button();
        if (b == 0) drag = m;
        else if (b == 1) m.bg = !m.bg;
        else if (b == 2) { int i = 0; for (; i < PALETTE.length; i++) if (PALETTE[i] == m.color) break; m.color = PALETTE[(i + 1) % PALETTE.length]; }
        return true;
    }

    @Override public boolean mouseDragged(Click click, double dx, double dy) {
        if (drag == null) return super.mouseDragged(click, dx, dy);
        drag.x = Math.max(0, Math.min(width - 10, drag.x + (float) dx));
        drag.y = Math.max(0, Math.min(height - 10, drag.y + (float) dy));
        return true;
    }

    @Override public boolean mouseReleased(Click click) { drag = null; return super.mouseReleased(click); }

    @Override public boolean mouseScrolled(double mx, double my, double h, double v) {
        Mod m = hit(mx, my);
        if (m == null) return false;
        m.scale = Math.max(0.5f, Math.min(3f, m.scale + (float) v * 0.1f));
        return true;
    }

    @Override public boolean keyPressed(KeyInput k) {
        if (last != null && k.key() == GLFW.GLFW_KEY_UP) { last.opacity = Math.min(1f, last.opacity + 0.1f); return true; }
        if (last != null && k.key() == GLFW.GLFW_KEY_DOWN) { last.opacity = Math.max(0.1f, last.opacity - 0.1f); return true; }
        return super.keyPressed(k);
    }
}
