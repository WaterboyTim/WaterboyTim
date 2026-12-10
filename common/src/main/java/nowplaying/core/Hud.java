package nowplaying.core;

import java.nio.file.Path;
import java.util.List;

/**
 * Die Now-Playing-Anzeige im Spiel – gleiche Logik wie die Desktop-Version:
 * Songwechsel → Karte klappt für die Anzeigedauer auf (mit Warteschlange),
 * danach kompakte Insel (wenn Lyrics an sind oder „Immer“ eingestellt ist).
 */
public final class Hud {
    public static final Hud INSTANCE = new Hud();
    public final Bridge bridge = new Bridge();
    public final Config config = new Config();
    public final Settings settings = new Settings(this);

    /** Wird von der Versions-Klasse gesetzt: öffnet den Einstellungs-Bildschirm. */
    public Runnable openSettings = () -> {};

    // Größen in GUI-Pixeln
    static final int MARGIN = 4;
    static final int CARD_W = 208, COMPACT_W = 164, COMPACT_H = 24, PAD = 7, COVER = 44;

    // Farben (dunkler Apple-Stil)
    static final int BG = 0x161618, TEXT = 0xFFFFFF, TEXT2 = 0xA1A1A6, TEXT3 = 0x6E6E73, HAIR = 0xFFFFFF;

    private String lastId = null;
    private long showUntil = 0, queueUntil = 0, peekUntil = 0, vibeUntil = 0;
    private String message = null;
    private long messageUntil = 0;
    private long lastFrame = 0;
    private long beatAt = 0;
    private int volTarget = -1;
    private long volUntil = 0;
    // Animationen (0..1)
    private float shown = 0, expand = 0, tileShown = 0, stripShown = 0, content = 1, fxShown = 0;
    private float lyricScroll = 0;
    private int lastLyricIdx = -2;

    /** true, solange die Einstellungen offen sind: Karte immer aufgeklappt als Vorschau. */
    volatile boolean preview = false;

    private Hud() {}

    public void start(Path configDir) {
        config.load(configDir);
        bridge.start();
    }

    // ------------------------------------------------------------ Tasten
    public void action(Action a) {
        Model.State s = bridge.state();
        Model.Track t = s.track;
        long now = System.currentTimeMillis();
        switch (a) {
            case PEEK:
                peekUntil = now + s.prefs.showSeconds * 1000L;
                queueUntil = Math.max(queueUntil, peekUntil);
                return;
            case SETTINGS: openSettings.run(); return;
            case HUD:
                config.hud = !config.hud;
                config.save();
                flash(config.hud ? "Anzeige an" : "Anzeige aus – mit J kurz zeigen");
                return;
            case LYRICS: {
                boolean on = !s.prefs.lyrics;
                bridge.setPref("lyrics", on ? "true" : "false");
                flash(on ? "Lyrics an" : "Lyrics aus");
                return;
            }
            default: break;
        }
        if (t == null) { flash(s.online ? "Gerade läuft nichts" : "Desktop-App nicht erreichbar"); return; }
        switch (a) {
            case PLAY_PAUSE: bridge.control("toggle"); flash(t.isPlaying ? "Pausiert" : "Wiedergabe"); break;
            case NEXT: bridge.control("next"); break;
            case PREV: bridge.control("prev"); break;
            case LIKE:
                bridge.toggleLike();
                flash(Boolean.TRUE.equals(s.liked) ? "Aus Lieblingssongs entfernt" : "♥ Zu Lieblingssongs hinzugefügt");
                break;
            case SHUFFLE:
                bridge.control("shuffle", t.shuffle ? "false" : "true");
                flash(t.shuffle ? "Zufallswiedergabe aus" : "Zufallswiedergabe an");
                break;
            case REPEAT: {
                String next = "off".equals(t.repeat) ? "context" : "context".equals(t.repeat) ? "track" : "off";
                bridge.control("repeat", next);
                flash("off".equals(next) ? "Wiederholen aus" : "track".equals(next) ? "Song wiederholen" : "Playlist wiederholen");
                break;
            }
            case VOLUME_UP: case VOLUME_DOWN: {
                int base = now < volUntil && volTarget >= 0 ? volTarget : t.volume;
                if (base < 0) { flash("Lautstärke hier nicht steuerbar"); break; }
                int v = Math.max(0, Math.min(100, base + (a == Action.VOLUME_UP ? 10 : -10)));
                volTarget = v;
                volUntil = now + 2500;
                bridge.control("volume", String.valueOf(v));
                flash("Lautstärke " + v + " %");
                break;
            }
            case SEEK_FWD: case SEEK_BACK: {
                long p = t.position(now) + (a == Action.SEEK_FWD ? 10000 : -10000);
                p = Math.max(0, Math.min(Math.max(0, t.durationMs - 1000), p));
                bridge.control("seek", String.valueOf(p));
                flash((a == Action.SEEK_FWD ? "+10 s  " : "−10 s  ") + time(p));
                break;
            }
            default: break;
        }
    }

    private void flash(String m) {
        long now = System.currentTimeMillis();
        message = m;
        messageUntil = now + 2200;
        peekUntil = Math.max(peekUntil, now + 2200);
    }

    // ------------------------------------------------------------ Zeichnen
    /** @param topOffset Platz für Statuseffekt-Symbole oben rechts */
    public void render(Gfx g, int topOffset) {
        long now = System.currentTimeMillis();
        float dt = lastFrame == 0 ? 0 : Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;

        Model.State s = bridge.state();
        Model.Track t = s.track;
        Model.Prefs p = s.prefs;

        // Songwechsel erkennen (der erste Song nach dem Start zählt nicht – wie am Desktop)
        String id = t == null ? null : t.id;
        if (id != null && !id.equals(lastId)) {
            if (lastId != null) {
                showUntil = now + p.showSeconds * 1000L;
                queueUntil = showUntil;
                if (s.vibe != null && config.fx) vibeUntil = now + 2600;
            }
            content = 0;
            lastLyricIdx = -2;
        }
        if (id != null) lastId = id;

        boolean peeking = now < peekUntil || preview;
        boolean hasTrack = t != null && s.online && s.connected;
        boolean expanded = hasTrack && (peeking || now < showUntil || "always".equals(p.cardMode));
        boolean visible = peeking || (hasTrack && config.hud && !p.hidden && (expanded || p.lyrics));
        Model.Lyrics ly = bridge.lyrics();
        boolean lyricsOn = hasTrack && p.lyrics && ly.synced() && t.id.equals(ly.id);
        boolean tile = hasTrack && s.context != null && visible && !"off".equals(p.playlistMode)
            && ("always".equals(p.playlistMode) || expanded || now < queueUntil);
        boolean strip = visible && hasTrack && !expanded && lyricsOn && !"off".equals(p.lyricStrip);
        boolean fxOn = hasTrack && config.fx && s.vibe != null;

        shown = approach(shown, visible ? 1 : 0, dt, 4.5f);
        expand = approach(expand, expanded ? 1 : 0, dt, 5f);
        tileShown = approach(tileShown, tile ? 1 : 0, dt, 4f);
        stripShown = approach(stripShown, strip ? 1 : 0, dt, 5f);
        content = approach(content, 1, dt, 3.5f);
        fxShown = approach(fxShown, fxOn ? 1 : 0, dt, 2f);
        if (shown <= 0.001f) return;

        float sc = config.scaleFactor();
        boolean scaled = Math.abs(sc - 1f) > 0.01f;
        if (scaled) g.push(sc);
        try {
            draw(g, s, t, p, ly, lyricsOn, hasTrack, now, Math.round(topOffset / sc), sc);
        } finally {
            if (scaled) g.pop();
        }
    }

    private void draw(Gfx g, Model.State s, Model.Track t, Model.Prefs p, Model.Lyrics ly, boolean lyricsOn,
                      boolean hasTrack, long now, int topOffset, float sc) {
        int sw = Math.round(g.screenWidth() / sc), sh = Math.round(g.screenHeight() / sc);
        boolean left = "left".equals(config.corner);
        int accent = s.accent;
        float a = ease(shown);
        int slide = Math.round((1 - a) * 40);
        // Bei „links“ wird von links eingeschoben, sonst von rechts
        int edge = left ? MARGIN - slide : sw - MARGIN + slide;
        int y = MARGIN + (left ? 0 : topOffset);

        if (!hasTrack) { drawNotice(g, s, edge, left, y, a); return; }

        long pos = t.position(now);
        // Takt: jede neue Lyrics-Zeile ist ein Schlag, sonst ein ruhiger Puls
        int idx = lyricsOn ? ly.index(pos + 250) : -1;
        float beat = lyricsOn ? Math.max(0, 1 - (now - beatAt) / 450f) : (float) Math.pow(Math.max(0, Math.sin(now / 1000.0 * Math.PI)), 6);

        float e = ease(expand);
        boolean lyricsInCard = lyricsOn && expand > 0.5f;
        LyricLook look = new LyricLook(p);
        int lyricsH = lyricsInCard ? look.lines * look.lineH + 8 : 0;
        int cardH = PAD + COVER + 16 + lyricsH + PAD - 3;
        int w = Math.round(lerp(COMPACT_W, CARD_W, e));
        int h = Math.round(lerp(COMPACT_H, cardH, e));
        int x = left ? edge : edge - w;
        panel(g, x, y, w, h, a);
        if (fxShown > 0.01f) Fx.draw(g, s.vibe, x, y, w, h, accent, a * ease(fxShown) * (0.8f + 0.4f * Math.max(0, (vibeUntil - now) / 2600f)), now, beat);

        float ca = a * ease(content);
        if (e > 0.55f) drawExpanded(g, s, t, ly, lyricsInCard, look, idx, x, y, w, pos, now, accent, ca * smooth((e - 0.55f) / 0.45f));
        else drawCompact(g, s, t, x, y, w, pos, now, accent, ca * smooth((0.45f - e) / 0.45f));

        int below = y + h + 3;
        if (stripShown > 0.01f) below = drawStrip(g, ly, t, p, look, edge, left, below, accent, a * ease(stripShown), now) + 3;
        if (tileShown > 0.01f && s.context != null && below + 60 < sh) {
            int off = Math.round((1 - ease(tileShown)) * 30);
            drawTile(g, s, left ? edge - off : edge + off, left, below, accent, a * ease(tileShown));
        }
    }

    // ------------------------------------------------------------ Karte groß
    private void drawExpanded(Gfx g, Model.State s, Model.Track t, Model.Lyrics ly, boolean lyricsIn, LyricLook look, int idx,
                              int x, int y, int w, long pos, long now, int accent, float a) {
        if (a <= 0.02f) return;
        int cx = x + PAD, cy = y + PAD;
        if (!g.image(0, cx, cy, COVER)) placeholder(g, cx, cy, COVER, accent, a);
        int tx = cx + COVER + 7;
        int tw = x + w - PAD - tx;

        boolean msg = message != null && now < messageUntil;
        boolean vibeChip = !msg && now < vibeUntil && s.vibe != null;
        String label = msg ? message
            : vibeChip ? "✦ " + s.vibe.name
            : t.isPlaying ? (t.device != null ? "Läuft auf " + t.device : "Läuft") : "Pausiert";
        // kleine Status-Symbole rechts: Herz, Zufall, Wiederholen
        StringBuilder icons = new StringBuilder();
        if (Boolean.TRUE.equals(s.liked)) icons.append("♥");
        if (t.shuffle) icons.append(icons.length() > 0 ? " " : "").append("⇄");
        if (!"off".equals(t.repeat)) icons.append(icons.length() > 0 ? " " : "").append("track".equals(t.repeat) ? "↻¹" : "↻");
        String ic = icons.toString();
        int icw = ic.isEmpty() ? 0 : g.width(ic) + 4;
        g.text(fit(g, label, tw - icw), tx, cy, col(msg || vibeChip ? TEXT : accent, a));
        if (!ic.isEmpty()) g.text(ic, x + w - PAD - g.width(ic), cy, col(Boolean.TRUE.equals(s.liked) ? 0xFF4D6D : TEXT2, a));
        g.text(fit(g, t.name, tw), tx, cy + 11, col(TEXT, a));
        g.text(fit(g, t.artists, tw), tx, cy + 22, col(TEXT2, a));
        String album = t.album + (t.year == null || t.year.isEmpty() ? "" : " · " + t.year);
        g.text(fit(g, album, tw), tx, cy + 33, col(TEXT3, a));

        // Fortschritt
        int py = cy + COVER + 5;
        String l = time(pos), r = "-" + time(Math.max(0, t.durationMs - pos));
        int lw = g.width(l), rw = g.width(r);
        g.text(l, cx, py, col(TEXT3, a));
        g.text(r, x + w - PAD - rw, py, col(TEXT3, a));
        int bx1 = cx + lw + 6, bx2 = x + w - PAD - rw - 6, by = py + 3;
        g.fill(bx1, by, bx2, by + 2, col(0x3A3A3C, a));
        int fillTo = bx1 + (t.durationMs > 0 ? Math.round((bx2 - bx1) * (pos / (float) t.durationMs)) : 0);
        g.fill(bx1, by, fillTo, by + 2, col(t.isPlaying ? TEXT : TEXT2, a));

        if (lyricsIn) {
            int ly0 = py + 15;
            g.fill(cx, ly0 - 5, x + w - PAD, ly0 - 4, col(HAIR, a * 0.08f));
            if (idx != lastLyricIdx) {
                lyricScroll = lastLyricIdx == -2 ? 0 : 1;
                if (lastLyricIdx != -2) beatAt = now;
                lastLyricIdx = idx;
            }
            lyricScroll = Math.max(0, lyricScroll - 0.12f);
            int first = Math.max(0, idx - 1);
            int areaW = w - PAD * 2;
            g.clip(cx - 1, ly0 - 1, x + w - PAD + 1, ly0 + look.lines * look.lineH + 1);
            for (int i = -1; i < look.lines; i++) {
                int li = first + i;
                if (li < 0 || li >= ly.lines.size()) continue;
                String text = ly.lines.get(li).text;
                if (text.isEmpty()) text = "♪";
                boolean cur = li == idx;
                int ty = ly0 + i * look.lineH + Math.round(lyricScroll * look.lineH);
                float dim = cur ? 1f : look.dimmed ? (li < idx ? 0.32f : Math.max(0.2f, 0.5f - (li - idx - 1) * 0.1f)) : (li < idx ? 0.6f : 0.75f);
                lyricLine(g, text, cx, ty, areaW, look, cur, cur ? ly.progress(idx, pos + 250) : 0, accent, a, a * dim);
            }
            g.unclip();
        }
    }

    /** Eine Lyrics-Zeile mit Größe, Ausrichtung, Farbe und Karaoke-Füllung. */
    private void lyricLine(Gfx g, String text, int x, int y, int areaW, LyricLook look, boolean cur, float fill, int accent, float a, float textA) {
        float k = look.scale;
        String s = fit(g, text, Math.round(areaW / k));
        int tw = Math.round(g.width(s) * k);
        int tx = look.center ? x + (areaW - tw) / 2 : x;
        int bright = look.songColor ? mix(accent, TEXT, 0.15f) : TEXT;
        if (!cur) { scaledText(g, s, tx, y, k, col(TEXT2, textA)); return; }
        if (!look.karaoke) { scaledText(g, s, tx, y, k, col(bright, a)); return; }
        // Karaoke: erst gedämpft, dann der gesungene Teil hell darüber
        scaledText(g, s, tx, y, k, col(TEXT2, a * 0.55f));
        int fx = tx + Math.round(tw * fill);
        if (fx > tx) {
            g.clip(tx - 1, y - 1, fx, y + look.lineH);
            scaledText(g, s, tx, y, k, col(bright, a));
            g.unclip();
        }
    }

    private static void scaledText(Gfx g, String s, int x, int y, float k, int argb) {
        if (Math.abs(k - 1) < 0.01f) { g.text(s, x, y, argb); return; }
        g.push(k);
        g.text(s, Math.round(x / k), Math.round(y / k), argb);
        g.pop();
    }

    // ------------------------------------------------------------ Insel klein
    private void drawCompact(Gfx g, Model.State s, Model.Track t, int x, int y, int w, long pos, long now, int accent, float a) {
        if (a <= 0.02f) return;
        if (!g.image(0, x + 4, y + 4, 16)) placeholder(g, x + 4, y + 4, 16, accent, a);
        int tx = x + 25, tw = w - 25 - 18;
        boolean msg = message != null && now < messageUntil;
        g.text(fit(g, t.name, tw), tx, y + 4, col(TEXT, a));
        g.text(fit(g, msg ? message : t.artists, tw), tx, y + 13, col(msg ? accent : TEXT2, a));
        // kleine Wellenform in der Songfarbe
        int bx = x + w - 14;
        for (int i = 0; i < 4; i++) {
            float v = t.isPlaying ? 0.35f + 0.65f * (float) Math.abs(Math.sin(now / (170.0 + i * 37) + i * 1.7)) : 0.2f;
            int bh = Math.max(2, Math.round(10 * v));
            g.fill(bx + i * 3, y + 17 - bh, bx + i * 3 + 2, y + 17, col(accent, a));
        }
        // Fortschritt als Linie unten
        int lx1 = x + 3, lx2 = x + w - 3;
        g.fill(lx1, y + COMPACT_H - 2, lx2, y + COMPACT_H - 1, col(0x3A3A3C, a));
        int fx = lx1 + (t.durationMs > 0 ? Math.round((lx2 - lx1) * (pos / (float) t.durationMs)) : 0);
        g.fill(lx1, y + COMPACT_H - 2, fx, y + COMPACT_H - 1, col(TEXT, a * 0.9f));
    }

    // ------------------------------------------------------------ Lyrics unter der Insel (1 oder 2 Zeilen)
    private int drawStrip(Gfx g, Model.Lyrics ly, Model.Track t, Model.Prefs p, LyricLook look, int edge, boolean left, int y, int accent, float a, long now) {
        long pos = t.position(now) + 250;
        int idx = ly.index(pos);
        if (idx != lastLyricIdx && expand < 0.5f) { if (lastLyricIdx != -2) beatAt = now; lastLyricIdx = idx; }
        String cur = idx >= 0 ? ly.lines.get(idx).text : "• • •";
        if (cur.isEmpty()) cur = "♪";
        String nx = "";
        if ("2".equals(p.lyricStrip)) {
            for (int i = idx + 1; i < ly.lines.size(); i++) if (!ly.lines.get(i).text.isEmpty()) { nx = ly.lines.get(i).text; break; }
        }
        float k = look.scale;
        int maxW = 240;
        cur = fit(g, cur, Math.round(maxW / k));
        nx = fit(g, nx, maxW);
        int curW = Math.round(g.width(cur) * k);
        int w = Math.max(COMPACT_W, Math.max(curW, g.width(nx)) + 16);
        int lineH = Math.round(10 * k);
        int h = 6 + lineH + (nx.isEmpty() ? 0 : 10) + 2;
        int x = left ? edge : edge - w;
        panel(g, x, y, w, h, a);
        int areaX = x + 8, areaW = w - 16;
        lyricLine(g, cur, areaX, y + 5, areaW, look, true, ly.progress(idx, pos), accent, a, a);
        if (!nx.isEmpty()) {
            int nxX = look.center ? x + (w - g.width(nx)) / 2 : areaX;
            g.text(nx, nxX, y + 5 + lineH + 1, col(TEXT3, a));
        }
        return y + h;
    }

    // ------------------------------------------------------------ Warteschlange / Playlist
    private void drawTile(Gfx g, Model.State s, int edge, boolean left, int y, int accent, float a) {
        Model.Context c = s.context;
        List<Model.QueueItem> next = c.next;
        int w = CARD_W;
        int rows = Math.min(3, next.size());
        int h = PAD + 10 + 10 + (c.subtitle.isEmpty() ? 0 : 10) + (rows > 0 ? 12 + rows * 19 : 0) + PAD - 4;
        int x = left ? edge : edge - w;
        panel(g, x, y, w, h, a);
        int cx = x + PAD, cy = y + PAD, tw = w - PAD * 2;
        g.text(fit(g, c.label, tw), cx, cy, col(accent, a));
        cy += 10;
        g.text(fit(g, c.name, tw), cx, cy, col(TEXT, a));
        cy += 10;
        if (!c.subtitle.isEmpty()) { g.text(fit(g, c.subtitle, tw), cx, cy, col(TEXT3, a)); cy += 10; }
        if (rows == 0) return;
        cy += 2;
        g.text("Als Nächstes", cx, cy, col(TEXT3, a));
        cy += 10;
        for (int i = 0; i < rows; i++) {
            Model.QueueItem q = next.get(i);
            int ry = cy + i * 19;
            if (!g.image(i + 1, cx, ry, 16)) placeholder(g, cx, ry, 16, accent, a);
            g.text(fit(g, q.name, tw - 21), cx + 21, ry, col(TEXT, a));
            g.text(fit(g, q.artists, tw - 21), cx + 21, ry + 9, col(TEXT2, a));
        }
    }

    // ------------------------------------------------------------ Hinweis ohne Song
    private void drawNotice(Gfx g, Model.State s, int edge, boolean left, int y, float a) {
        long now = System.currentTimeMillis();
        boolean msg = message != null && now < messageUntil;
        String title = !s.online ? "Now Playing" : !s.connected ? "Spotify nicht verbunden" : "Gerade läuft nichts";
        String sub = msg ? message : !s.online ? "Desktop-App starten" : !s.connected ? "In der Desktop-App verbinden" : "Starte Musik in Spotify";
        int w = Math.max(COMPACT_W, Math.max(g.width(title), g.width(sub)) + 34);
        int x = left ? edge : edge - w;
        panel(g, x, y, w, COMPACT_H, a);
        placeholder(g, x + 4, y + 4, 16, s.accent, a);
        g.text(title, x + 25, y + 4, col(TEXT, a));
        g.text(sub, x + 25, y + 13, col(TEXT2, a));
    }

    // ------------------------------------------------------------ Bausteine
    /** Dunkle Fläche mit runden Ecken und feiner Haarlinie, wie die Insel am Desktop. */
    static void panel(Gfx g, int x, int y, int w, int h, float a) {
        int bg = col(BG, a * 0.9f);
        g.fill(x + 2, y, x + w - 2, y + 1, bg);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, bg);
        g.fill(x, y + 2, x + w, y + h - 2, bg);
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, bg);
        g.fill(x + 2, y + h - 1, x + w - 2, y + h, bg);
        int hair = col(HAIR, a * 0.09f);
        g.fill(x + 2, y, x + w - 2, y + 1, hair);
        g.fill(x + 2, y + h - 1, x + w - 2, y + h, col(HAIR, a * 0.04f));
        g.fill(x, y + 2, x + 1, y + h - 2, col(HAIR, a * 0.06f));
        g.fill(x + w - 1, y + 2, x + w, y + h - 2, col(HAIR, a * 0.06f));
    }

    static void placeholder(Gfx g, int x, int y, int size, int accent, float a) {
        g.fill(x, y, x + size, y + size, col(mix(accent, 0x1C1C1E, 0.7f), a));
        int n = Math.max(2, size / 6);
        g.fill(x + size / 2 - n / 2, y + size / 2 - n / 2, x + size / 2 + n / 2 + 1, y + size / 2 + n / 2 + 1, col(TEXT, a * 0.35f));
    }

    static String fit(Gfx g, String s, int maxW) {
        if (s == null) return "";
        if (g.width(s) <= maxW) return s;
        String dots = "…";
        int end = s.length();
        while (end > 0 && g.width(s.substring(0, end) + dots) > maxW) end--;
        return s.substring(0, end).trim() + dots;
    }

    static String time(long ms) {
        long s = Math.max(0, ms / 1000);
        return (s / 60) + ":" + (s % 60 < 10 ? "0" : "") + (s % 60);
    }

    /** Lyrics-Einstellungen der Desktop-App, umgerechnet für Minecraft. */
    static final class LyricLook {
        final float scale;
        final int lineH, lines;
        final boolean center, karaoke, songColor, dimmed;
        LyricLook(Model.Prefs p) {
            scale = "s".equals(p.lyricSize) ? 0.8f : "l".equals(p.lyricSize) ? 1.35f : 1f;
            lineH = Math.round(9 * scale) + 2;
            lines = "s".equals(p.lyricSize) ? 5 : "l".equals(p.lyricSize) ? 3 : 4;
            center = "center".equals(p.lyricAlign);
            karaoke = !"line".equals(p.lyricFill);
            songColor = "song".equals(p.lyricColor);
            dimmed = !"off".equals(p.lyricBlur);
        }
    }

    // ------------------------------------------------------------ Mathe & Farben
    static float approach(float v, float target, float dt, float speed) {
        if (v < target) return Math.min(target, v + dt * speed);
        return Math.max(target, v - dt * speed);
    }
    static float ease(float t) { t = Math.max(0, Math.min(1, t)); return 1 - (1 - t) * (1 - t) * (1 - t); }
    static float smooth(float t) { t = Math.max(0, Math.min(1, t)); return t * t * (3 - 2 * t); }
    static float lerp(float a, float b, float t) { return a + (b - a) * t; }

    static int col(int rgb, float alpha) {
        int al = Math.round(Math.max(0, Math.min(1, alpha)) * 255);
        if (al < 5) al = 5; // Minecraft zeichnet Alpha < 4 sonst voll deckend
        return (al << 24) | (rgb & 0xFFFFFF);
    }
    static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int gg = Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (gg << 8) | bl;
    }
}
