package nowplaying.core;

/** Die wenigen Zeichen-Befehle, die jede Minecraft-Version liefern muss. */
public interface Gfx {
    int screenWidth();
    int screenHeight();
    void fill(int x1, int y1, int x2, int y2, int argb);
    /** Text in Minecraft-Schrift mit Schatten. */
    void text(String s, int x, int y, int argb);
    int width(String s);
    /** Cover-Bild (Slot 0 = aktueller Song, 1–3 = Warteschlange). false = keins vorhanden. */
    boolean image(int slot, int x, int y, int size);
    /** Alles danach um den Faktor vergrößern (Ursprung oben links), bis pop(). */
    void push(float scale);
    void pop();
    /** Zeichnen nur innerhalb des Rechtecks (in aktuellen Koordinaten). */
    void clip(int x1, int y1, int x2, int y2);
    void unclip();
}
