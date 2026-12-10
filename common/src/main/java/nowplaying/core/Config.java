package nowplaying.core;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Einstellungen nur für Minecraft (config/nowplaying.json). */
public final class Config {
    public String corner = "right";   // right | left
    public String scale = "m";        // s | m | l
    public boolean hud = true;
    public boolean fx = true;         // Künstler-Effekte in Minecraft
    private Path file;

    void load(Path dir) {
        file = dir == null ? null : dir.resolve("nowplaying.json");
        if (file == null || !Files.exists(file)) return;
        try {
            JsonObject o = JsonParser.parseString(new String(Files.readAllBytes(file), StandardCharsets.UTF_8)).getAsJsonObject();
            corner = pick(Bridge.str(o, "corner", corner), "right", "left");
            scale = pick(Bridge.str(o, "scale", scale), "m", "s", "l");
            hud = Bridge.bool(o, "hud", hud);
            fx = Bridge.bool(o, "fx", fx);
        } catch (Exception ignored) { /* kaputte Datei: Standardwerte */ }
    }

    void save() {
        if (file == null) return;
        JsonObject o = new JsonObject();
        o.addProperty("corner", corner);
        o.addProperty("scale", scale);
        o.addProperty("hud", hud);
        o.addProperty("fx", fx);
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling("nowplaying.json.tmp");
            Files.write(tmp, o.toString().getBytes(StandardCharsets.UTF_8));
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception ignored) { /* nicht schlimm */ }
    }

    float scaleFactor() { return "s".equals(scale) ? 0.85f : "l".equals(scale) ? 1.25f : 1f; }

    private static String pick(String v, String def, String... allowed) {
        if (v == null) return def;
        if (v.equals(def)) return v;
        for (String a : allowed) if (a.equals(v)) return v;
        return def;
    }
}
