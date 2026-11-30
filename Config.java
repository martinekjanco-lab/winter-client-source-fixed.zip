package com.winterclient;

import com.google.gson.*;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;
import java.lang.reflect.Type;
import java.nio.file.*;
import java.util.*;

/** JSON persistence with profiles. Corrupt files are renamed to .bad and defaults are used. */
public final class Config {
    private static final Gson G = new GsonBuilder().setPrettyPrinting().create();
    public static final String[] PROFILES = {"default", "pvp", "minimal"};
    public static String profile = "default";

    static class State { boolean enabled, bg; float x, y, scale, opacity; int color, value; }

    private static Path dir() { return FabricLoader.getInstance().getConfigDir().resolve("winterclient"); }

    public static void load() {
        try {
            Path m = dir().resolve("main.json");
            if (Files.exists(m)) profile = JsonParser.parseString(Files.readString(m)).getAsJsonObject().get("profile").getAsString();
        } catch (Exception e) { profile = "default"; }
        if (!Arrays.asList(PROFILES).contains(profile)) profile = "default";
        loadProfile();
    }

    private static void loadProfile() {
        Modules.init();
        Path p = dir().resolve(profile + ".json");
        if (!Files.exists(p)) return;
        try {
            Type t = new TypeToken<Map<String, State>>() {}.getType();
            Map<String, State> s = G.fromJson(Files.readString(p), t);
            if (s == null) return;
            for (Mod m : Modules.ALL) {
                State st = s.get(m.id);
                if (st == null) continue;
                m.enabled = st.enabled; m.bg = st.bg; m.x = Math.max(0, st.x); m.y = Math.max(0, st.y);
                m.scale = Math.min(3f, Math.max(0.5f, st.scale)); m.opacity = Math.min(1f, Math.max(0.1f, st.opacity));
                m.color = st.color & 0xFFFFFF;
                if (m.vmax > 0) m.value = Math.min(m.vmax, Math.max(1, st.value));
            }
        } catch (Exception e) {
            try { Files.move(p, dir().resolve(profile + ".json.bad"), StandardCopyOption.REPLACE_EXISTING); } catch (Exception ignored) {}
            Modules.init();
        }
    }

    public static void save() {
        try {
            Files.createDirectories(dir());
            JsonObject o = new JsonObject(); o.addProperty("profile", profile);
            Files.writeString(dir().resolve("main.json"), G.toJson(o));
            Map<String, State> s = new LinkedHashMap<>();
            for (Mod m : Modules.ALL) {
                State st = new State();
                st.enabled = m.enabled; st.bg = m.bg; st.x = m.x; st.y = m.y; st.scale = m.scale;
                st.opacity = m.opacity; st.color = m.color; st.value = m.value;
                s.put(m.id, st);
            }
            Files.writeString(dir().resolve(profile + ".json"), G.toJson(s));
        } catch (Exception e) { System.err.println("[WinterClient] save failed: " + e); }
    }

    public static void nextProfile() {
        save();
        profile = PROFILES[(Arrays.asList(PROFILES).indexOf(profile) + 1) % PROFILES.length];
        loadProfile();
        save();
    }

    public static void reset() { Modules.init(); save(); }
}
