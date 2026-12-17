package nowplaying.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Einstellungs-Bildschirm der Mod (Taste K): Tastenbelegung ändern, Anzeige und Lyrics anpassen.
 * Gezeichnet über Gfx, Eingaben kommen von der Versions-Klasse.
 */
public final class Settings {
    private static final int W = 300, ROW = 15, LABEL_W = 110;
    private static final String[] TABS = { "Tasten", "Anzeige", "Lyrics" };

    private final Hud hud;
    /** Wird von der Versions-Klasse gesetzt. */
    public Keys keys;
    /** Schließt den Bildschirm. */
    public Runnable close = () -> {};
    /** Tastennummern von Esc, Rücktaste und Entf in dieser Minecraft-Version. */
    public int keyEscape = 256, keyBackspace = 259, keyDelete = 261;
    /** Nummern der linken und rechten Maustaste (bis 1.21 GLFW 0/1, ab 26.3 SDL 1/3). */
    public int mouseLeft = 0, mouseRight = 1;

    private boolean open = false;
    private int tab = 0;
    private int capturing = -1;
    private final List<Hit> hits = new ArrayList<>();

    Settings(Hud hud) { this.hud = hud; }

    private static final class Hit {
        final int x1, y1, x2, y2;
        final Runnable left, right;
        Hit(int x1, int y1, int x2, int y2, Runnable left, Runnable right) { this.x1 = x1; this.y1 = y1; this.x2 = x2; this.y2 = y2; this.left = left; this.right = right; }
        boolean in(double x, double y) { return x >= x1 && x < x2 && y >= y1 && y < y2; }
    }

    public void opened() { capturing = -1; open = true; }
    public void closed() { capturing = -1; open = false; hud.preview = false; }
    public boolean isOpen() { return open; }
    public boolean isCapturing() { return capturing >= 0; }

    // ------------------------------------------------------------ Eingaben
    /** @return true = Minecraft darf die Taste normal behandeln (z. B. Esc schließt). */
    public boolean key(int code) {
        if (capturing < 0 || keys == null) return true;
        int i = capturing;
        capturing = -1;
        if (code == keyEscape) return false;
        if (code == keyBackspace || code == keyDelete) keys.unbind(i);
        else keys.bind(i, code);
        return false;
    }

    /** @return true = Minecraft darf den Klick normal behandeln. */
    public boolean click(double mx, double my, int button) {
        if (capturing >= 0) { capturing = -1; return false; }
        for (Hit h : new ArrayList<>(hits)) {
            if (!h.in(mx, my)) continue;
            Runnable r = button == mouseRight ? h.right : button == mouseLeft ? h.left : null;
            if (r != null) r.run();
            return false;
        }
        return true;
    }

    // ------------------------------------------------------------ Zeichnen
    public void draw(Gfx g, int mx, int my) {
        hits.clear();
        Model.State s = hud.bridge.state();
        boolean online = s.online;
        int sw = g.screenWidth(), sh = g.screenHeight();

        int rows = tab == 0 ? (Action.values().length + 1) / 2 : 7;
        int h = 60 + rows * ROW + 6 + 22;
        // Vorschau-Karte daneben, wenn Platz ist – sonst nur die Einstellungen in der Mitte
        boolean hudLeft = "left".equals(hud.config.corner);
        float hs = hud.config.scaleFactor();
        int cardW = Math.round((Hud.CARD_W + 12) * hs);
        boolean fits = sw >= W + cardW + 12;
        hud.preview = fits;
        int x = (sw - W) / 2;
        if (fits && !hudLeft && x + W > sw - cardW) x = Math.max(6, sw - cardW - W);
        if (fits && hudLeft && x < cardW) x = Math.min(sw - W - 6, cardW);
        int y = Math.max(4, (sh - h) / 2);
        if (fits) hud.render(g, 0);

        Hud.panel(g, x - 1, y - 1, W + 2, h + 2, 1f);
        g.fill(x, y, x + W, y + h, Hud.col(0x1C1C1E, 0.96f));
        int cx = x + 12, cw = W - 24;
        int cy = y + 10;

        g.text("Now Playing", cx, cy, Hud.col(Hud.TEXT, 1));
        String brand = "Tim × Claude";
        g.text(brand, x + W - 12 - g.width(brand), cy, Hud.col(Hud.TEXT3, 1));
        cy += 12;
        String status = !online ? "Desktop-App nicht erreichbar" : !s.connected ? "Spotify in der Desktop-App verbinden" : "Verbunden mit der Desktop-App";
        g.fill(cx, cy + 3, cx + 3, cy + 6, Hud.col(online && s.connected ? 0x30D158 : 0xFF453A, 1));
        g.text(status, cx + 7, cy, Hud.col(Hud.TEXT2, 1));
        cy += 14;

        // Tabs als Segment-Leiste
        segments(g, cx, cy, cw, 14, TABS, tab, true, mx, my, i -> { tab = i; capturing = -1; });
        cy += 16 + 8;

        if (tab == 0) cy = drawKeys(g, cx, cy, cw, mx, my);
        else if (tab == 1) cy = drawLook(g, s, online, cx, cy, cw, mx, my);
        else cy = drawLyrics(g, s, online, cx, cy, cw, mx, my);

        // Fußzeile
        cy = y + h - 22;
        g.fill(cx, cy, cx + cw, cy + 1, Hud.col(Hud.HAIR, 0.08f));
        String hint = tab == 0 ? (capturing >= 0 ? "Taste drücken · Esc abbrechen · Entf löscht" : "Klick ändert · Rechtsklick = Standard · ! = doppelt belegt")
            : tab == 2 ? "Gilt auch für die Desktop-App" : "Position, Größe und Effekte nur in Minecraft";
        g.text(Hud.fit(g, hint, cw - 60), cx, cy + 7, Hud.col(Hud.TEXT3, 1));
        button(g, x + W - 12 - 48, cy + 4, 48, 14, "Fertig", true, mx, my, () -> close.run());
    }

    private int drawKeys(Gfx g, int cx, int cy, int cw, int mx, int my) {
        Action[] all = Action.values();
        int half = (all.length + 1) / 2;
        int colW = (cw - 12) / 2, chipW = 62;
        for (int i = 0; i < all.length; i++) {
            final int idx = i;
            int col = i / half, row = i % half;
            int rx = cx + col * (colW + 12), ry = cy + row * ROW;
            int kx = rx + colW - chipW;
            g.text(Hud.fit(g, all[i].label, colW - chipW - 10), rx, ry + 3, Hud.col(Hud.TEXT, 1));
            boolean cap = capturing == i;
            boolean bound = keys != null && !keys.unbound(i);
            boolean clash = !cap && bound && keys.conflict(i);
            String name;
            int color;
            if (cap) { name = "Taste …"; color = Hud.TEXT; }
            else if (!bound) { name = "—"; color = Hud.TEXT3; }
            else { name = keys.keyName(i); color = clash ? 0xFF6961 : Hud.TEXT; }
            boolean chipHover = mx >= kx && mx < kx + chipW && my >= ry && my < ry + ROW - 2;
            g.fill(kx, ry, kx + chipW, ry + ROW - 2, Hud.col(cap ? 0x0A84FF : chipHover ? 0x48484A : 0x2C2C2E, 1));
            String shown = Hud.fit(g, name, chipW - 8);
            g.text(shown, kx + (chipW - g.width(shown)) / 2, ry + 3, Hud.col(color, 1));
            if (clash) g.text("!", kx - 6, ry + 3, Hud.col(0xFF6961, 1));
            hits.add(new Hit(kx, ry, kx + chipW, ry + ROW - 2, () -> capturing = idx, () -> { if (keys != null) keys.reset(idx); capturing = -1; }));
        }
        return cy + half * ROW;
    }

    private int drawLook(Gfx g, Model.State s, boolean online, int cx, int cy, int cw, int mx, int my) {
        Config c = hud.config;
        cy = localRow(g, cx, cy, cw, "Position", new String[] { "Rechts", "Links" }, new String[] { "right", "left" }, c.corner, v -> { c.corner = v; c.save(); }, mx, my);
        cy = localRow(g, cx, cy, cw, "Größe", new String[] { "S", "M", "L" }, new String[] { "s", "m", "l" }, c.scale, v -> { c.scale = v; c.save(); }, mx, my);
        cy = localRow(g, cx, cy, cw, "Anzeige", new String[] { "An", "Aus" }, new String[] { "on", "off" }, c.hud ? "on" : "off", v -> { c.hud = "on".equals(v); c.save(); }, mx, my);
        cy = localRow(g, cx, cy, cw, "Künstler-Effekte", new String[] { "An", "Aus" }, new String[] { "on", "off" }, c.fx ? "on" : "off", v -> { c.fx = "on".equals(v); c.save(); }, mx, my);
        cy = prefRow(g, s, online, cx, cy, cw, "Karte", "cardMode", new String[] { "Bei Wechsel", "Immer" }, new String[] { "switch", "always" }, mx, my);
        cy = prefRow(g, s, online, cx, cy, cw, "Anzeigedauer", "showSeconds", new String[] { "4 s", "7 s", "10 s" }, new String[] { "4", "7", "10" }, mx, my);
        cy = prefRow(g, s, online, cx, cy, cw, "Playlist", "playlistMode", new String[] { "Mit Karte", "Immer", "Aus" }, new String[] { "expanded", "always", "off" }, mx, my);
        return cy;
    }

    private int drawLyrics(Gfx g, Model.State s, boolean online, int cx, int cy, int cw, int mx, int my) {
        cy = prefRow(g, s, online, cx, cy, cw, "Lyrics", "lyrics", new String[] { "An", "Aus" }, new String[] { "true", "false" }, mx, my);
        cy = prefRow(g, s, online, cx, cy, cw, "Schriftgröße", "lyricSize", new String[] { "S", "M", "L" }, new String[] { "s", "m", "l" }, mx, my);
        cy = prefRow(g, s, online, cx, cy, cw, "Ausrichtung", "lyricAlign", new String[] { "Links", "Mitte" }, new String[] { "left", "center" }, mx, my);
        cy = prefRow(g, s, online, cx, cy, cw, "Aktive Zeile", "lyricFill", new String[] { "Karaoke", "Ganz" }, new String[] { "karaoke", "line" }, mx, my);
        cy = prefRow(g, s, online, cx, cy, cw, "Farbe", "lyricColor", new String[] { "Weiß", "Songfarbe" }, new String[] { "white", "song" }, mx, my);
        cy = prefRow(g, s, online, cx, cy, cw, "Andere Zeilen", "lyricBlur", new String[] { "Gedimmt", "Klar" }, new String[] { "on", "off" }, mx, my);
        cy = prefRow(g, s, online, cx, cy, cw, "Unter der Insel", "lyricStrip", new String[] { "Aus", "1 Zeile", "2 Zeilen" }, new String[] { "off", "1", "2" }, mx, my);
        return cy;
    }

    private interface Pick { void set(String v); }
    private interface PickIndex { void set(int i); }

    private int localRow(Gfx g, int cx, int cy, int cw, String label, String[] names, String[] values, String current, Pick pick, int mx, int my) {
        g.text(label, cx, cy + 3, Hud.col(Hud.TEXT, 1));
        int sel = indexOf(values, current);
        segments(g, cx + LABEL_W, cy, cw - LABEL_W, ROW - 2, names, sel, true, mx, my, i -> pick.set(values[i]));
        return cy + ROW;
    }

    private int prefRow(Gfx g, Model.State s, boolean online, int cx, int cy, int cw, String label, String key, String[] names, String[] values, int mx, int my) {
        g.text(label, cx, cy + 3, Hud.col(online ? Hud.TEXT : Hud.TEXT3, 1));
        int sel = indexOf(values, s.prefs.get(key));
        segments(g, cx + LABEL_W, cy, cw - LABEL_W, ROW - 2, names, sel, online, mx, my, i -> hud.bridge.setPref(key, values[i]));
        return cy + ROW;
    }

    /** Segment-Leiste wie in iOS: grauer Grund, gewähltes Feld heller. */
    private void segments(Gfx g, int x, int y, int w, int h, String[] names, int sel, boolean enabled, int mx, int my, PickIndex pick) {
        g.fill(x, y, x + w, y + h, Hud.col(0x2C2C2E, 1));
        int n = names.length;
        for (int i = 0; i < n; i++) {
            final int idx = i;
            int x1 = x + w * i / n, x2 = x + w * (i + 1) / n;
            boolean on = i == sel;
            boolean hover = enabled && mx >= x1 && mx < x2 && my >= y && my < y + h;
            if (on) g.fill(x1 + 1, y + 1, x2 - 1, y + h - 1, Hud.col(enabled ? 0x636366 : 0x3A3A3C, 1));
            else if (hover) g.fill(x1 + 1, y + 1, x2 - 1, y + h - 1, Hud.col(0x3A3A3C, 1));
            else if (i > 0 && i != sel + 1) g.fill(x1, y + 3, x1 + 1, y + h - 3, Hud.col(Hud.HAIR, 0.12f));
            String t = Hud.fit(g, names[i], x2 - x1 - 4);
            int color = !enabled ? Hud.TEXT3 : on ? Hud.TEXT : Hud.TEXT2;
            g.text(t, x1 + (x2 - x1 - g.width(t)) / 2, y + (h - 8) / 2, Hud.col(color, 1));
            if (enabled) hits.add(new Hit(x1, y, x2, y + h, () -> pick.set(idx), null));
        }
    }

    private void button(Gfx g, int x, int y, int w, int h, String label, boolean primary, int mx, int my, Runnable r) {
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + h;
        g.fill(x, y, x + w, y + h, Hud.col(primary ? (hover ? 0x409CFF : 0x0A84FF) : (hover ? 0x48484A : 0x2C2C2E), 1));
        g.text(label, x + (w - g.width(label)) / 2, y + (h - 8) / 2, Hud.col(Hud.TEXT, 1));
        hits.add(new Hit(x, y, x + w, y + h, r, null));
    }

    private static int indexOf(String[] values, String v) {
        for (int i = 0; i < values.length; i++) if (values[i].equals(v)) return i;
        return -1;
    }
}
