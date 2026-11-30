package com.winterclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import java.util.function.Consumer;

/** One module. HUD modules have a painter; others are logic-only (handled in Modules.tick). */
public class Mod {
    public interface Painter { void paint(DrawContext c, MinecraftClient mc, Mod m); }

    public final String id, name, cat, desc;
    public boolean enabled, applied;
    public float x = 6, y = 6, scale = 1f, opacity = 1f;
    public int color = 0xFFFFFF, value = 0, vmax = 0, w = 40, h = 11;
    public boolean bg = true;
    public Painter painter;
    public Consumer<Boolean> onToggle;

    public Mod(String id, String name, String cat, String desc) {
        this.id = id; this.name = name; this.cat = cat; this.desc = desc;
    }
    public Mod hud(Painter p) { painter = p; return this; }
    public Mod at(float x, float y) { this.x = x; this.y = y; return this; }
    public Mod on() { enabled = true; return this; }
    public Mod val(int v, int max) { value = v; vmax = max; return this; }
    public Mod toggle(Consumer<Boolean> c) { onToggle = c; return this; }
    public void size(int w, int h) { this.w = w; this.h = h; }
}
