package nowplaying.core;

/** Alle Tasten der Mod, in dieser Reihenfolge registriert. */
public enum Action {
    PEEK("peek", "Karte zeigen", 74),            // J
    SETTINGS("settings", "Einstellungen", 75),   // K
    PLAY_PAUSE("playpause", "Play / Pause", -1),
    NEXT("next", "Nächster Song", -1),
    PREV("prev", "Vorheriger Song", -1),
    LIKE("like", "Song liken", -1),
    LYRICS("lyrics", "Lyrics an/aus", -1),
    SHUFFLE("shuffle", "Zufallswiedergabe", -1),
    REPEAT("repeat", "Wiederholen", -1),
    VOLUME_UP("volup", "Lauter", -1),
    VOLUME_DOWN("voldown", "Leiser", -1),
    SEEK_FWD("seekfwd", "10 s vor", -1),
    SEEK_BACK("seekback", "10 s zurück", -1),
    HUD("hud", "Anzeige ein/aus", -1);

    /** Übersetzungsschlüssel, z. B. key.nowplaying.peek */
    public final String key;
    public final String label;
    /** GLFW-Tastencode, -1 = nicht belegt */
    public final int defaultKey;

    Action(String id, String label, int defaultKey) {
        this.key = "key.nowplaying." + id;
        this.label = label;
        this.defaultKey = defaultKey;
    }
}
