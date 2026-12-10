package nowplaying.core;

/** Zugriff auf die Minecraft-Tastenbelegung der Mod (je Version umgesetzt). */
public interface Keys {
    /** Anzeigename der Taste, z. B. „J“. */
    String keyName(int action);
    boolean unbound(int action);
    /** Liegt auf derselben Taste noch etwas anderes aus Minecraft? */
    boolean conflict(int action);
    void bind(int action, int glfwKey);
    void unbind(int action);
    void reset(int action);
}
