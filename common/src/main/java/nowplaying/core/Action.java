package nowplaying.core;

/** Alle Tasten der Mod, in dieser Reihenfolge registriert. */
public enum Action {
    PEEK("peek", "Karte zeigen", 'J'),
    SETTINGS("settings", "Einstellungen", 'K'),
    PLAY_PAUSE("playpause", "Play / Pause", (char) 0),
    NEXT("next", "Nächster Song", (char) 0),
    PREV("prev", "Vorheriger Song", (char) 0),
    LIKE("like", "Song liken", (char) 0),
    LYRICS("lyrics", "Lyrics an/aus", (char) 0),
    SHUFFLE("shuffle", "Zufallswiedergabe", (char) 0),
    REPEAT("repeat", "Wiederholen", (char) 0),
    VOLUME_UP("volup", "Lauter", (char) 0),
    VOLUME_DOWN("voldown", "Leiser", (char) 0),
    SEEK_FWD("seekfwd", "10 s vor", (char) 0),
    SEEK_BACK("seekback", "10 s zurück", (char) 0),
    HUD("hud", "Anzeige ein/aus", (char) 0);

    /** Übersetzungsschlüssel, z. B. key.nowplaying.peek */
    public final String key;
    public final String label;
    /** Standardtaste als Buchstabe, 0 = nicht belegt. Die echte Tastennummer holt die
     *  Versions-Klasse von Minecraft, denn sie unterscheidet sich je nach Version (GLFW / SDL). */
    public final char defaultKey;

    Action(String id, String label, char defaultKey) {
        this.key = "key.nowplaying." + id;
        this.label = label;
        this.defaultKey = defaultKey;
    }
}
