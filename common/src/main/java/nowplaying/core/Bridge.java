package nowplaying.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReferenceArray;

/**
 * Holt den aktuellen Stand von der Now-Playing-Desktop-App (lokal, Port 47823).
 * Läuft in einem eigenen Hintergrund-Thread; die Anzeige liest nur fertige Objekte.
 */
public final class Bridge {
    public static final int PORT = 47823;
    private static final String BASE = "http://127.0.0.1:" + PORT;

    private volatile Model.State state = Model.State.OFFLINE;
    private volatile Model.Lyrics lyrics = Model.Lyrics.NONE;
    private final AtomicReferenceArray<Model.Cover> covers = new AtomicReferenceArray<>(new Model.Cover[] {
        Model.Cover.EMPTY, Model.Cover.EMPTY, Model.Cover.EMPTY, Model.Cover.EMPTY });
    private final ExecutorService actions = Executors.newSingleThreadExecutor(r -> daemon(r, "NowPlaying-Aktion"));
    /** Gerade geänderte Einstellungen, bis die App sie bestätigt (Wert, gültig bis). */
    private final Map<String, Object[]> pending = new ConcurrentHashMap<>();
    private Thread poller;
    private volatile boolean running;

    private String coverKey = "";
    private final String[] queueKeys = { "", "", "" };
    private String lyricsKey = "";

    public Model.State state() {
        Model.State s = state;
        if (pending.isEmpty()) return s;
        long now = System.currentTimeMillis();
        Model.Prefs p = s.prefs;
        for (Map.Entry<String, Object[]> e : pending.entrySet()) {
            String want = (String) e.getValue()[0];
            if ((Long) e.getValue()[1] < now || want.equals(p.get(e.getKey()))) { pending.remove(e.getKey()); continue; }
            p = p.with(e.getKey(), want);
        }
        return p == s.prefs ? s : s.withPrefs(p);
    }
    public Model.Lyrics lyrics() { return lyrics; }
    public Model.Cover cover(int slot) { return covers.get(slot); }

    public void start() {
        if (running) return;
        running = true;
        poller = daemon(this::loop, "NowPlaying-Abfrage");
        poller.start();
    }

    public void stop() { running = false; }

    /** Nach einem Befehl sofort neu abfragen. */
    public void pollSoon() { Thread p = poller; if (p != null) p.interrupt(); }

    private void loop() {
        int failures = 0;
        while (running) {
            long delay;
            try {
                pollOnce();
                failures = 0;
                delay = 500;
            } catch (Exception e) {
                failures++;
                if (state.online && failures > 1) state = Model.State.OFFLINE;
                delay = Math.min(10000, 1000L * failures);
            }
            try { Thread.sleep(delay); } catch (InterruptedException ignored) { /* früher wach */ }
        }
    }

    private void pollOnce() throws Exception {
        JsonObject j = JsonParser.parseString(new String(get("/v1/state"), StandardCharsets.UTF_8)).getAsJsonObject();
        Model.State s = Model.State.parse(j);
        state = s;
        Model.Track t = s.track;
        // Cover nur laden, wenn sich der Song geändert hat
        String key = t == null || !t.hasCover ? "" : t.id;
        if (!key.equals(coverKey)) {
            coverKey = key;
            covers.set(0, key.isEmpty() ? Model.Cover.EMPTY : new Model.Cover(key, tryGet("/v1/cover?size=64")));
        }
        for (int i = 0; i < 3; i++) {
            Model.QueueItem q = s.context != null && i < s.context.next.size() ? s.context.next.get(i) : null;
            String qk = q == null || !q.hasCover || t == null ? "" : t.id + "|" + i + "|" + q.name;
            if (!qk.equals(queueKeys[i])) {
                queueKeys[i] = qk;
                covers.set(i + 1, qk.isEmpty() ? Model.Cover.EMPTY : new Model.Cover(qk, tryGet("/v1/cover?size=32&queue=" + i)));
            }
        }
        String lk = s.lyricsId == null ? "" : s.lyricsId + "|" + s.lyricsStatus;
        if (!lk.equals(lyricsKey)) {
            lyricsKey = lk;
            if (lk.isEmpty() || "loading".equals(s.lyricsStatus)) lyrics = Model.Lyrics.NONE;
            else {
                byte[] b = tryGet("/v1/lyrics");
                lyrics = b == null ? Model.Lyrics.NONE : Model.Lyrics.parse(JsonParser.parseString(new String(b, StandardCharsets.UTF_8)).getAsJsonObject());
                if (b == null) lyricsKey = ""; // nächstes Mal neu versuchen
            }
        }
    }

    // ------------------------------------------------------------ Befehle
    public void control(String action) { post("/v1/control?action=" + action); }
    public void control(String action, String value) { post("/v1/control?action=" + action + "&value=" + enc(value)); }
    public void toggleLike() { post("/v1/like"); }
    public void setPref(String key, String value) {
        pending.put(key, new Object[] { value, System.currentTimeMillis() + 2500 });
        post("/v1/pref?key=" + enc(key) + "&value=" + enc(value));
    }

    private void post(String path) {
        actions.execute(() -> {
            try { request("POST", path); } catch (Exception ignored) { /* App nicht erreichbar */ }
            pollSoon();
        });
    }

    private static String enc(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }

    // ------------------------------------------------------------ HTTP
    private byte[] tryGet(String path) {
        try { return get(path); } catch (Exception e) { return null; }
    }

    private byte[] get(String path) throws Exception { return request("GET", path); }

    private static byte[] request(String method, String path) throws Exception {
        HttpURLConnection c = (HttpURLConnection) URI.create(BASE + path).toURL().openConnection(java.net.Proxy.NO_PROXY);
        c.setRequestMethod(method);
        c.setConnectTimeout(800);
        c.setReadTimeout(3000);
        c.setRequestProperty("X-NowPlaying", "1");
        c.setUseCaches(false);
        if ("POST".equals(method)) { c.setDoOutput(true); c.setFixedLengthStreamingMode(0); c.getOutputStream().close(); }
        int code = c.getResponseCode();
        if (code != 200) { c.disconnect(); throw new IllegalStateException("HTTP " + code); }
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }

    private static Thread daemon(Runnable r, String name) {
        Thread t = new Thread(r, name);
        t.setDaemon(true);
        return t;
    }

    // ------------------------------------------------------------ JSON-Helfer
    static String str(JsonObject o, String k, String def) {
        JsonElement e = o == null ? null : o.get(k);
        try { return e == null || e.isJsonNull() ? def : e.getAsString(); } catch (Exception ex) { return def; }
    }
    static long num(JsonObject o, String k, long def) {
        JsonElement e = o == null ? null : o.get(k);
        try { return e == null || e.isJsonNull() ? def : e.getAsLong(); } catch (Exception ex) { return def; }
    }
    static boolean bool(JsonObject o, String k, boolean def) {
        JsonElement e = o == null ? null : o.get(k);
        try { return e == null || e.isJsonNull() ? def : e.getAsBoolean(); } catch (Exception ex) { return def; }
    }
    static JsonObject obj(JsonObject o, String k) {
        JsonElement e = o == null ? null : o.get(k);
        return e != null && e.isJsonObject() ? e.getAsJsonObject() : null;
    }
    static List<JsonObject> arr(JsonObject o, String k) {
        List<JsonObject> out = new ArrayList<>();
        JsonElement e = o == null ? null : o.get(k);
        if (e != null && e.isJsonArray()) {
            JsonArray a = e.getAsJsonArray();
            for (JsonElement x : a) if (x.isJsonObject()) out.add(x.getAsJsonObject());
        }
        return out;
    }
}
