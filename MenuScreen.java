package com.winterclient;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import java.util.*;

public class MenuScreen extends Screen {
    static final int W = 440, H = 270, ROW = 34;
    int cat = 0, scroll = 0;
    float open = 0;
    TextFieldWidget search;
    final Map<String, Float> anim = new HashMap<>();

    public MenuScreen() { super(Text.literal("Winter Client")); }

    @Override protected void init() {
        int px = (width - W) / 2, py = (height - H) / 2;
        search = new TextFieldWidget(textRenderer, px + 104, py + 8, 150, 14, Text.literal("Search"));
        search.setPlaceholder(Text.literal("Search..."));
        search.setChangedListener(s -> scroll = 0);
        addDrawableChild(search);
    }

    @Override public boolean shouldPause() { return false; }
    @Override public void renderBackground(DrawContext c, int mx, int my, float d) {}
    @Override public void removed() { Config.save(); }

    List<Mod> list() {
        String q = search == null ? "" : search.getText().toLowerCase();
        List<Mod> r = new ArrayList<>();
        for (Mod m : Modules.ALL)
            if (q.isEmpty() ? m.cat.equals(Modules.CATS[cat]) : m.name.toLowerCase().contains(q)) r.add(m);
        return r;
    }

    static int lerp(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t), g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t), bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }
    static void rr(DrawContext c, int x, int y, int w, int h, int col) { c.fill(x + 1, y, x + w - 1, y + h, col); c.fill(x, y + 1, x + w, y + h - 1, col); }
    static boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    int a(int alpha) { return ((int) (alpha * open)) << 24; }

    @Override public void render(DrawContext c, int mx, int my, float d) {
        open += (1 - open) * 0.2f;
        int px = (width - W) / 2, py = (height - H) / 2;
        c.fill(0, 0, width, height, a(0x90) | 0x050A14);
        rr(c, px, py, W, H, a(0xE6) | 0x0B1626);
        c.fillGradient(px + 1, py, px + W - 1, py + 3, a(0xFF) | 0x4FD8FF, a(0xFF) | 0x2A6BFF);
        // snowflake decoration + title
        for (int i = 0; i < 6; i++) c.fill(px + 14 + (i % 3) * 5, py + 10 + (i / 3) * 5, px + 16 + (i % 3) * 5, py + 12 + (i / 3) * 5, a(0xFF) | 0xBFEFFF);
        c.drawText(textRenderer, "Winter", px + 34, py + 8, a(0xFF) | 0x7FEFFF, true);
        c.drawText(textRenderer, "Client", px + 34, py + 18, a(0xFF) | 0xFFFFFF, true);
        // sidebar
        for (int i = 0; i < Modules.CATS.length; i++) {
            int y = py + 36 + i * 22; boolean sel = i == cat && search.getText().isEmpty();
            if (sel) c.fillGradient(px + 8, y, px + 94, y + 20, a(0xFF) | 0x2A6BFF, a(0xFF) | 0x1FB5E8);
            else if (in(mx, my, px + 8, y, 86, 20)) rr(c, px + 8, y, 86, 20, a(0x80) | 0x1E3350);
            c.drawText(textRenderer, Modules.CATS[i], px + 16, y + 6, a(0xFF) | (sel ? 0xFFFFFF : 0x9FC8E8), false);
        }
        // cards
        List<Mod> ms = list();
        int ax = px + 104, ay = py + 30, aw = W - 112, ah = H - 62;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, ms.size() * ROW - ah)));
        c.enableScissor(ax, ay, ax + aw, ay + ah);
        for (int i = 0; i < ms.size(); i++) {
            Mod m = ms.get(i); int y = ay + i * ROW - scroll;
            if (y > ay + ah || y + 30 < ay) continue;
            rr(c, ax, y, aw, 30, a(0xFF) | (in(mx, my, ax, y, aw, 30) ? 0x1B2E48 : 0x142238));
            c.drawText(textRenderer, m.name, ax + 8, y + 6, a(0xFF) | 0xFFFFFF, false);
            c.drawText(textRenderer, textRenderer.trimToWidth(m.desc, aw - 80), ax + 8, y + 17, a(0xFF) | 0x7F9CB8, false);
            float t = anim.getOrDefault(m.id, m.enabled ? 1f : 0f);
            t += ((m.enabled ? 1f : 0f) - t) * 0.3f; anim.put(m.id, t);
            int tx = ax + aw - 38;
            rr(c, tx, y + 9, 28, 12, a(0xFF) | (lerp(0x3A4A5E, 0x1FD0F0, t) & 0xFFFFFF));
            rr(c, tx + 2 + (int) (14 * t), y + 11, 8, 8, a(0xFF) | 0xFFFFFF);
            if (m.vmax > 0) c.drawText(textRenderer, "x" + m.value, tx - 20, y + 11, a(0xFF) | 0x7FEFFF, false);
        }
        c.disableScissor();
        // bottom bar
        int by = py + H - 26;
        btn(c, mx, my, px + 104, by, 80, "HUD Editor");
        btn(c, mx, my, px + 190, by, 110, "Profile: " + Config.profile);
        btn(c, mx, my, px + 306, by, 60, "Reset");
        super.render(c, mx, my, d);
    }

    void btn(DrawContext c, int mx, int my, int x, int y, int w, String t) {
        if (in(mx, my, x, y, w, 18)) c.fillGradient(x, y, x + w, y + 18, a(0xFF) | 0x2A6BFF, a(0xFF) | 0x1FB5E8);
        else rr(c, x, y, w, 18, a(0xFF) | 0x1E3350);
        c.drawText(textRenderer, t, x + (w - textRenderer.getWidth(t)) / 2, y + 5, a(0xFF) | 0xFFFFFF, false);
    }

    @Override public boolean mouseClicked(Click click, boolean dbl) {
        if (super.mouseClicked(click, dbl)) return true;
        double mx = click.x(), my = click.y(); int b = click.button();
        int px = (width - W) / 2, py = (height - H) / 2;
        for (int i = 0; i < Modules.CATS.length; i++)
            if (in(mx, my, px + 8, py + 36 + i * 22, 86, 20)) { cat = i; scroll = 0; search.setText(""); return true; }
        int by = py + H - 26;
        if (in(mx, my, px + 104, by, 80, 18)) { client.setScreen(new HudEditorScreen()); return true; }
        if (in(mx, my, px + 190, by, 110, 18)) { Config.nextProfile(); return true; }
        if (in(mx, my, px + 306, by, 60, 18)) { Config.reset(); return true; }
        int ax = px + 104, ay = py + 30, aw = W - 112, ah = H - 62;
        if (in(mx, my, ax, ay, aw, ah)) {
            List<Mod> ms = list();
            int i = (int) ((my - ay + scroll) / ROW);
            if (i >= 0 && i < ms.size()) {
                Mod m = ms.get(i);
                if (b == 1 && m.vmax > 0) m.value = m.value % m.vmax + 1;
                else if (b == 0) m.enabled = !m.enabled;
                return true;
            }
        }
        return false;
    }

    @Override public boolean mouseScrolled(double mx, double my, double h, double v) { scroll -= (int) (v * 20); return true; }

    @Override public boolean keyPressed(KeyInput k) {
        if (k.key() == GLFW.GLFW_KEY_RIGHT_SHIFT && !search.isFocused()) { close(); return true; }
        return super.keyPressed(k);
    }
}
