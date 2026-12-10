package nowplaying.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static nowplaying.core.Bridge.*;

/** Unveränderliche Daten-Objekte – sicher zwischen Abfrage-Thread und Anzeige. */
public final class Model {
    private Model() {}

    /** Einstellungen der Desktop-App (gelten für Desktop und Minecraft gleich). */
    public static final class Prefs {
        public final boolean lyrics, hidden, vibes;
        public final String cardMode, playlistMode;
        public final int showSeconds;
        public final String lyricSize, lyricAlign, lyricFill, lyricColor, lyricBlur, lyricStrip;
        Prefs(JsonObject o) {
            lyrics = bool(o, "lyrics", false);
            hidden = bool(o, "hidden", false);
            vibes = !"off".equals(str(o, "vibes", "on"));
            cardMode = str(o, "cardMode", "switch");
            playlistMode = str(o, "playlistMode", "expanded");
            showSeconds = (int) Math.max(2, Math.min(30, num(o, "showSeconds", 7)));
            lyricSize = str(o, "lyricSize", "m");
            lyricAlign = str(o, "lyricAlign", "left");
            lyricFill = str(o, "lyricFill", "karaoke");
            lyricColor = str(o, "lyricColor", "white");
            lyricBlur = str(o, "lyricBlur", "on");
            lyricStrip = str(o, "lyricStrip", "2");
        }
        static final Prefs DEFAULT = new Prefs(null);

        /** Wert als Text, für die Einstellungen. */
        public String get(String key) {
            switch (key) {
                case "lyrics": return lyrics ? "true" : "false";
                case "vibes": return vibes ? "on" : "off";
                case "cardMode": return cardMode;
                case "playlistMode": return playlistMode;
                case "showSeconds": return String.valueOf(showSeconds);
                case "lyricSize": return lyricSize;
                case "lyricAlign": return lyricAlign;
                case "lyricFill": return lyricFill;
                case "lyricColor": return lyricColor;
                case "lyricBlur": return lyricBlur;
                case "lyricStrip": return lyricStrip;
                default: return "";
            }
        }

        /** Kopie mit einem geänderten Wert (sofortige Anzeige, bevor die App antwortet). */
        Prefs with(String key, String value) {
            JsonObject o = new JsonObject();
            for (String k : new String[] { "lyrics", "vibes", "cardMode", "playlistMode", "showSeconds", "lyricSize",
                    "lyricAlign", "lyricFill", "lyricColor", "lyricBlur", "lyricStrip" }) {
                o.addProperty(k, k.equals(key) ? value : get(k));
            }
            o.addProperty("hidden", hidden);
            return new Prefs(o);
        }
    }

    public static final class Track {
        public final String id, name, artists, album, year, device, repeat;
        public final boolean explicit, isPlaying, shuffle, hasCover;
        public final long durationMs, progressMs, at;
        public final int volume;           // -1 = unbekannt
        Track(JsonObject o) {
            id = str(o, "id", "");
            name = str(o, "name", "");
            artists = str(o, "artists", "");
            album = str(o, "album", "");
            year = str(o, "year", "");
            device = str(o, "device", null);
            repeat = str(o, "repeat", "off");
            explicit = bool(o, "explicit", false);
            isPlaying = bool(o, "isPlaying", false);
            shuffle = bool(o, "shuffle", false);
            hasCover = bool(o, "hasCover", false);
            durationMs = num(o, "durationMs", 0);
            progressMs = num(o, "progressMs", 0);
            at = num(o, "at", System.currentTimeMillis());
            volume = (int) num(o, "volume", -1);
        }
        /** Aktuelle Position, hochgerechnet seit der letzten Abfrage. */
        public long position(long now) {
            long p = progressMs + (isPlaying ? Math.max(0, now - at) : 0);
            return durationMs > 0 ? Math.min(p, durationMs) : p;
        }
    }

    /** Künstler-Bühne (wie in der Desktop-Version). */
    public static final class Vibe {
        public final String id, name, fx, look;
        Vibe(JsonObject o) { id = str(o, "id", ""); name = str(o, "name", ""); fx = str(o, "fx", ""); look = str(o, "look", null); }
    }

    public static final class QueueItem {
        public final String name, artists;
        public final boolean hasCover;
        QueueItem(JsonObject o) { name = str(o, "name", ""); artists = str(o, "artists", ""); hasCover = bool(o, "hasCover", false); }
    }

    public static final class Context {
        public final String kind, label, name, subtitle;
        public final List<QueueItem> next;
        Context(JsonObject o) {
            kind = str(o, "kind", "");
            label = str(o, "label", "Playlist");
            name = str(o, "name", "");
            subtitle = str(o, "subtitle", "");
            List<QueueItem> n = new ArrayList<>();
            for (JsonObject q : arr(o, "next")) n.add(new QueueItem(q));
            next = Collections.unmodifiableList(n);
        }
    }

    public static final class State {
        public final boolean online, connected;
        public final Track track;
        public final Boolean liked;
        public final Context context;
        public final Vibe vibe;
        public final int accent;           // 0xRRGGBB
        public final Prefs prefs;
        public final String lyricsId, lyricsStatus;
        public final long receivedAt;

        public static final State OFFLINE = new State();
        private State() {
            online = false; connected = false; track = null; liked = null; context = null; vibe = null;
            accent = 0x1ED760; prefs = Prefs.DEFAULT; lyricsId = null; lyricsStatus = null; receivedAt = 0;
        }
        private State(State s, Prefs p) {
            online = s.online; connected = s.connected; track = s.track; liked = s.liked; context = s.context; vibe = s.vibe;
            accent = s.accent; prefs = p; lyricsId = s.lyricsId; lyricsStatus = s.lyricsStatus; receivedAt = s.receivedAt;
        }
        private State(JsonObject j) {
            online = true;
            connected = bool(j, "connected", false);
            JsonObject t = obj(j, "track");
            track = t == null ? null : new Track(t);
            JsonElement l = j.get("liked");
            liked = l == null || l.isJsonNull() ? null : l.getAsBoolean();
            JsonObject c = obj(j, "context");
            context = c == null ? null : new Context(c);
            JsonObject v = obj(j, "vibe");
            vibe = v == null ? null : new Vibe(v);
            int a = 0x1ED760;
            JsonElement ae = j.get("accent");
            if (ae != null && ae.isJsonArray() && ae.getAsJsonArray().size() == 3) {
                JsonArray arr = ae.getAsJsonArray();
                a = (clamp(arr.get(0).getAsInt()) << 16) | (clamp(arr.get(1).getAsInt()) << 8) | clamp(arr.get(2).getAsInt());
            }
            accent = a;
            prefs = new Prefs(obj(j, "prefs"));
            lyricsId = str(j, "lyricsId", null);
            lyricsStatus = str(j, "lyricsStatus", null);
            receivedAt = System.currentTimeMillis();
        }
        static State parse(JsonObject j) { return new State(j); }
        State withPrefs(Prefs p) { return new State(this, p); }
        private static int clamp(int v) { return Math.max(0, Math.min(255, v)); }
    }

    public static final class Line {
        public final long t;          // -1 = ohne Zeitangabe
        public final String text;
        Line(long t, String text) { this.t = t; this.text = text; }
    }

    public static final class Lyrics {
        public final String id, status;   // synced | plain | none | instrumental | error
        public final List<Line> lines;
        public static final Lyrics NONE = new Lyrics(null, "none", Collections.emptyList());
        Lyrics(String id, String status, List<Line> lines) { this.id = id; this.status = status; this.lines = lines; }
        static Lyrics parse(JsonObject o) {
            List<Line> out = new ArrayList<>();
            for (JsonObject l : arr(o, "lines")) out.add(new Line(num(l, "t", -1), str(l, "text", "")));
            return new Lyrics(str(o, "id", null), str(o, "status", "none"), Collections.unmodifiableList(out));
        }
        public boolean synced() { return "synced".equals(status) && !lines.isEmpty(); }
        /** Index der aktuellen Zeile (-1 = vor der ersten). */
        public int index(long posMs) {
            int idx = -1;
            for (int i = 0; i < lines.size(); i++) {
                if (lines.get(i).t >= 0 && lines.get(i).t <= posMs) idx = i; else if (lines.get(i).t > posMs) break;
            }
            return idx;
        }
        /** Fortschritt innerhalb der Zeile (0..1) für die Karaoke-Füllung. */
        public float progress(int idx, long posMs) {
            if (idx < 0 || idx >= lines.size()) return 0;
            long start = lines.get(idx).t;
            long end = start + 4000;
            for (int i = idx + 1; i < lines.size(); i++) if (lines.get(i).t > start) { end = lines.get(i).t; break; }
            // Füllung endet etwas vor der nächsten Zeile, wie am Desktop
            long span = Math.max(400, Math.min(end - start, 8000) - 250);
            return Math.max(0, Math.min(1, (posMs - start) / (float) span));
        }
    }

    public static final class Cover {
        public final String key;
        public final byte[] png;      // null = kein Bild
        public static final Cover EMPTY = new Cover("", null);
        Cover(String key, byte[] png) { this.key = key; this.png = png; }
    }
}
