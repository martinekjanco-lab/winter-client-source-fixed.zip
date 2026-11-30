package com.winterclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.particle.ParticlesMode;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Supplier;

/** Central module registry + per-tick logic + HUD rendering. */
public final class Modules {
    public static final String[] CATS = {"General", "PvP", "HUD", "Performance", "Visuals", "Movement", "Custom"};
    public static List<Mod> ALL = new ArrayList<>();
    static final Map<String, Mod> BY = new HashMap<>();

    static final ArrayDeque<Long> L = new ArrayDeque<>(), R = new ArrayDeque<>();
    static boolean pa, pu, winter;
    static double px, pz, speed;
    static int combo, lastHurt;
    static final float[] ft = new float[100];
    static int fi;
    static long lastNs;
    static final int SN = 300;
    static final float[] sx = new float[SN], sy = new float[SN], sv = new float[SN];
    static final int[] ss = new int[SN];
    static final Random RND = new Random();
    static final DateTimeFormatter TF = DateTimeFormatter.ofPattern("HH:mm:ss");
    static final Map<String, Object> SAVED = new HashMap<>();
    static int hudY;

    public static boolean on(String id) { Mod m = BY.get(id); return m != null && m.enabled; }

    private static Mod add(Mod m) {
        if (m.painter != null) { m.y = hudY; hudY += 14; }
        ALL.add(m); BY.put(m.id, m); return m;
    }

    public static void init() {
        for (Mod m : ALL) if (m.applied && m.onToggle != null) m.onToggle.accept(false);
        ALL = new ArrayList<>(); BY.clear(); hudY = 6;
        // Movement
        add(new Mod("togglesprint", "Toggle Sprint", "Movement", "Keeps you sprinting while holding forward"));
        add(new Mod("keystrokes", "Keystrokes", "Movement", "WASD and mouse buttons with CPS").hud(Modules::keys).on().at(6, 90));
        add(new Mod("cps", "CPS Counter", "Movement", "Left | right clicks per second").hud(txt(() -> "CPS " + cps(L) + " | " + cps(R))).on());
        add(new Mod("speed", "Speed Display", "Movement", "Horizontal speed in blocks/s").hud(txt(() -> String.format("Speed %.2f b/s", speed))));
        // HUD
        add(new Mod("fps", "FPS", "HUD", "Frames per second").hud(txt(() -> MinecraftClient.getInstance().getCurrentFps() + " FPS")).on());
        add(new Mod("ping", "Ping", "HUD", "Latency to server").hud(txt(cache(500, Modules::ping))));
        add(new Mod("coords", "Coordinates", "HUD", "XYZ position").hud(txt(() -> { var p = MinecraftClient.getInstance().player; return p == null ? "" : String.format("XYZ %.0f %.0f %.0f", p.getX(), p.getY(), p.getZ()); })).on());
        add(new Mod("clock", "Clock", "HUD", "Real time").hud(txt(cache(500, () -> LocalTime.now().format(TF)))));
        add(new Mod("armor", "Armor Status", "HUD", "Armor pieces and durability").hud(Modules::armor));
        add(new Mod("potions", "Potion Effects", "HUD", "Active effects").hud(txt(cache(250, Modules::potions))));
        add(new Mod("direction", "Direction", "HUD", "Facing direction").hud(txt(() -> { var p = MinecraftClient.getInstance().player; return p == null ? "" : p.getHorizontalFacing().asString() + String.format(" (%.0f)", MathHelper.wrapDegrees(p.getYaw())); })));
        add(new Mod("biome", "Biome", "HUD", "Current biome").hud(txt(cache(500, Modules::biome))));
        add(new Mod("memory", "Memory Usage", "HUD", "Used / max JVM memory").hud(txt(cache(500, () -> { Runtime r = Runtime.getRuntime(); return "Mem " + ((r.totalMemory() - r.freeMemory()) >> 20) + "/" + (r.maxMemory() >> 20) + " MB"; }))));
        add(new Mod("server", "Server Info", "HUD", "Server address").hud(txt(cache(1000, Modules::server))));
        // PvP
        add(new Mod("combo", "Combo Counter", "PvP", "Consecutive hits without being hit").hud(txt(() -> "Combo " + combo)));
        add(new Mod("hitsound", "Hit Sounds", "PvP", "Plays a sound when you hit an entity"));
        add(new Mod("durability", "Item Durability", "PvP", "Durability of held item").hud(txt(() -> { var p = MinecraftClient.getInstance().player; if (p == null) return ""; ItemStack s = p.getMainHandStack(); return s.isDamageable() ? "Dur " + (s.getMaxDamage() - s.getDamage()) + "/" + s.getMaxDamage() : ""; })));
        add(new Mod("target", "Target Info", "PvP", "Name and health of looked-at entity").hud(txt(() -> { var e = MinecraftClient.getInstance().targetedEntity; return e instanceof LivingEntity l ? l.getName().getString() + " " + String.format("%.1f", l.getHealth()) + "/" + (int) l.getMaxHealth() : "No target"; })));
        // Visuals
        add(new Mod("fullbright", "Fullbright", "Visuals", "Client-side night vision (hidden icon)").toggle(b -> { var p = MinecraftClient.getInstance().player; if (!b && p != null) p.removeStatusEffect(StatusEffects.NIGHT_VISION); }));
        add(new Mod("weather", "Weather Customizer", "Visuals", "Hides rain and thunder visuals"));
        // General / Custom
        add(new Mod("winterhud", "Winter HUD", "General", "Icy styling for all HUD text"));
        add(new Mod("frost", "Frost Mode", "General", "Icy screen-edge frost overlay"));
        add(new Mod("snowfall", "Snowfall Mode", "Custom", "Falling snow overlay (right-click: intensity)").val(2, 5));
        add(new Mod("perfmon", "Performance Monitor", "Custom", "FPS + frame-time graph").hud(Modules::graph));
        // Performance (real vanilla option tweaks, restored when disabled)
        add(new Mod("booster", "FPS Booster", "Performance", "Biome blend 1, entity shadows off").toggle(b -> perf("booster", b)));
        add(new Mod("particles", "Particle Optimizer", "Performance", "Decreased particles").toggle(b -> perf("particles", b)));
        add(new Mod("entities", "Entity Render Optimizer", "Performance", "Lower entity render distance").toggle(b -> perf("entities", b)));
        add(new Mod("anim", "Animation Optimizer", "Performance", "Disables view bobbing").toggle(b -> perf("anim", b)));
        add(new Mod("lowres", "Low Resource Mode", "Performance", "Minimal particles, short entity + render distance").toggle(b -> perf("lowres", b)));
    }

    // ---------- tick ----------
    public static void tick(MinecraftClient mc) {
        if (mc.player == null || mc.world == null) return;
        long now = System.currentTimeMillis();
        boolean a = mc.options.attackKey.isPressed(), u = mc.options.useKey.isPressed();
        if (a && !pa) L.add(now);
        if (u && !pu) R.add(now);
        pa = a; pu = u;
        double dx = mc.player.getX() - px, dz = mc.player.getZ() - pz;
        speed = Math.sqrt(dx * dx + dz * dz) * 20; px = mc.player.getX(); pz = mc.player.getZ();
        if (mc.player.hurtTime > lastHurt) combo = 0;
        lastHurt = mc.player.hurtTime;
        winter = on("winterhud");
        for (Mod m : ALL) if (m.enabled != m.applied) { m.applied = m.enabled; if (m.onToggle != null) m.onToggle.accept(m.enabled); }
        if (on("togglesprint") && mc.options.forwardKey.isPressed() && !mc.player.isSneaking()
                && !mc.player.horizontalCollision && mc.player.getHungerManager().getFoodLevel() > 6)
            mc.player.setSprinting(true);
        if (on("fullbright")) {
            StatusEffectInstance e = mc.player.getStatusEffect(StatusEffects.NIGHT_VISION);
            if (e == null || e.getDuration() < 300)
                mc.player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 600, 0, false, false, false));
        }
        if (on("weather")) { mc.world.setRainGradient(0f); mc.world.setThunderGradient(0f); }
    }

    @SuppressWarnings("unchecked")
    private static <T> void set(String k, SimpleOption<T> o, T v, boolean on) {
        if (on) { SAVED.putIfAbsent(k, o.getValue()); o.setValue(v); }
        else if (SAVED.containsKey(k)) o.setValue((T) SAVED.remove(k));
    }

    private static void perf(String id, boolean on) {
        var o = MinecraftClient.getInstance().options;
        if (o == null) return;
        switch (id) {
            case "booster" -> { set("blend", o.getBiomeBlendRadius(), 1, on); set("shadow", o.getEntityShadows(), false, on); }
            case "particles" -> set("part", o.getParticles(), ParticlesMode.DECREASED, on);
            case "entities" -> set("ent", o.getEntityDistanceScaling(), 0.6, on);
            case "anim" -> set("bob", o.getBobView(), false, on);
            case "lowres" -> {
                set("part", o.getParticles(), ParticlesMode.MINIMAL, on);
                set("ent", o.getEntityDistanceScaling(), 0.5, on);
                set("view", o.getViewDistance(), on ? Math.min(8, o.getViewDistance().getValue()) : 0, on);
            }
        }
    }

    // ---------- render ----------
    public static void render(DrawContext c, MinecraftClient mc) {
        long n = System.nanoTime();
        float dt = lastNs == 0 ? 16.7f : (n - lastNs) / 1e6f; lastNs = n;
        ft[fi] = dt; fi = (fi + 1) % 100;
        if (mc.options.hudHidden || mc.player == null) return;
        if (on("frost")) {
            int W = c.getScaledWindowWidth(), H = c.getScaledWindowHeight();
            c.fillGradient(0, 0, W, 36, 0x669FE8FF, 0x009FE8FF);
            c.fillGradient(0, H - 36, W, H, 0x009FE8FF, 0x669FE8FF);
        }
        if (on("snowfall")) snow(c, dt);
        for (Mod m : ALL) {
            if (!m.enabled || m.painter == null) continue;
            var mt = c.getMatrices();
            mt.pushMatrix(); mt.translate(m.x, m.y); mt.scale(m.scale, m.scale);
            m.painter.paint(c, mc, m);
            mt.popMatrix();
        }
    }

    private static void snow(DrawContext c, float dt) {
        int W = c.getScaledWindowWidth(), H = c.getScaledWindowHeight();
        int n = Math.min(SN, 30 * BY.get("snowfall").value);
        float k = dt / 16.7f;
        for (int i = 0; i < n; i++) {
            if (ss[i] == 0) { ss[i] = 1 + RND.nextInt(2); sv[i] = 0.5f + RND.nextFloat(); sx[i] = RND.nextFloat() * W; sy[i] = RND.nextFloat() * H; }
            sy[i] += sv[i] * k; sx[i] += (float) Math.sin((sy[i] + i) * 0.05) * 0.3f * k;
            if (sy[i] > H) { sy[i] = -2; sx[i] = RND.nextFloat() * W; }
            c.fill((int) sx[i], (int) sy[i], (int) sx[i] + ss[i], (int) sy[i] + ss[i], 0xCCFFFFFF);
        }
    }

    // ---------- painters / helpers ----------
    static int col(Mod m, int rgb, int a) { return Math.max(4, (int) (a * m.opacity)) << 24 | (rgb & 0xFFFFFF); }

    static Mod.Painter txt(Supplier<String> s) {
        return (c, mc, m) -> {
            String t = s.get();
            if (t.isEmpty()) { m.size(30, 11); return; }
            String[] ls = t.split("\n");
            int w = 0; for (String l : ls) w = Math.max(w, mc.textRenderer.getWidth(l));
            w += 6; int h = ls.length * 10 + 2;
            if (m.bg) c.fill(0, 0, w, h, col(m, winter ? 0x0A2540 : 0x000000, 110));
            int tc = col(m, winter ? 0xBFEFFF : m.color, 255);
            for (int i = 0; i < ls.length; i++) c.drawText(mc.textRenderer, ls[i], 3, 2 + i * 10, tc, true);
            m.size(w, h);
        };
    }

    static Supplier<String> cache(long ms, Supplier<String> s) {
        final String[] v = {""}; final long[] t = {0};
        return () -> { long n = System.currentTimeMillis(); if (n - t[0] >= ms) { t[0] = n; v[0] = s.get(); } return v[0]; };
    }

    static int cps(ArrayDeque<Long> q) {
        long now = System.currentTimeMillis();
        while (!q.isEmpty() && now - q.peekFirst() > 1000) q.pollFirst();
        return q.size();
    }

    static String ping() {
        var mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.getNetworkHandler() == null) return "";
        var e = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        return e == null ? "" : e.getLatency() + " ms";
    }

    static String biome() {
        var mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) return "";
        return mc.world.getBiome(mc.player.getBlockPos()).getKey().map(k -> k.getValue().getPath()).orElse("?");
    }

    static String server() {
        var mc = MinecraftClient.getInstance();
        return mc.getCurrentServerEntry() != null ? mc.getCurrentServerEntry().address : mc.isInSingleplayer() ? "Singleplayer" : "";
    }

    static String potions() {
        var mc = MinecraftClient.getInstance();
        if (mc.player == null) return "";
        StringBuilder sb = new StringBuilder();
        for (StatusEffectInstance e : mc.player.getStatusEffects())
            sb.append(e.getEffectType().value().getName().getString()).append(' ').append(e.getAmplifier() + 1)
              .append(' ').append(e.getDuration() / 20).append("s\n");
        return sb.toString().trim();
    }

    static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    static void armor(DrawContext c, MinecraftClient mc, Mod m) {
        int y = 0;
        for (EquipmentSlot sl : ARMOR) {
            ItemStack s = mc.player.getEquippedStack(sl);
            if (s.isEmpty()) continue;
            c.drawItem(s, 0, y);
            if (s.isDamageable()) c.drawText(mc.textRenderer, String.valueOf(s.getMaxDamage() - s.getDamage()), 20, y + 4, col(m, winter ? 0xBFEFFF : m.color, 255), true);
            y += 18;
        }
        m.size(60, Math.max(y, 18));
    }

    static void key(DrawContext c, MinecraftClient mc, Mod m, String t, boolean down, int x, int y, int w, int h) {
        c.fill(x, y, x + w, y + h, col(m, down ? 0xFFFFFF : winter ? 0x0A2540 : 0x000000, down ? 170 : 110));
        c.drawText(mc.textRenderer, t, x + (w - mc.textRenderer.getWidth(t)) / 2, y + (h - 8) / 2,
                col(m, down ? 0x000000 : winter ? 0xBFEFFF : m.color, 255), false);
    }

    static void keys(DrawContext c, MinecraftClient mc, Mod m) {
        var o = mc.options;
        key(c, mc, m, "W", o.forwardKey.isPressed(), 20, 0, 18, 18);
        key(c, mc, m, "A", o.leftKey.isPressed(), 0, 20, 18, 18);
        key(c, mc, m, "S", o.backKey.isPressed(), 20, 20, 18, 18);
        key(c, mc, m, "D", o.rightKey.isPressed(), 40, 20, 18, 18);
        key(c, mc, m, "L " + cps(L), o.attackKey.isPressed(), 0, 40, 29, 18);
        key(c, mc, m, "R " + cps(R), o.useKey.isPressed(), 29, 40, 29, 18);
        m.size(58, 58);
    }

    static void graph(DrawContext c, MinecraftClient mc, Mod m) {
        float last = ft[(fi + 99) % 100];
        if (m.bg) c.fill(0, 0, 106, 42, col(m, winter ? 0x0A2540 : 0x000000, 110));
        c.drawText(mc.textRenderer, String.format("%.1f ms | %d FPS", last, mc.getCurrentFps()), 3, 2, col(m, winter ? 0xBFEFFF : m.color, 255), true);
        for (int i = 0; i < 100; i++) {
            float v = ft[(fi + i) % 100];
            int h = (int) Math.min(26, v * 1.5f);
            int rgb = v <= 16.7f ? 0x55FF88 : v <= 33f ? 0xFFD84F : 0xFF5555;
            c.fill(i + 3, 40 - h, i + 4, 40, col(m, rgb, 230));
        }
        m.size(106, 42);
    }
}
