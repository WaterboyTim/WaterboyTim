package nowplaying.fabric;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import nowplaying.core.Action;
import nowplaying.core.Gfx;
import nowplaying.core.Hud;
import nowplaying.core.Keys;
import nowplaying.core.Model;

import java.io.ByteArrayInputStream;
import java.util.ArrayDeque;

/** Now Playing für Minecraft >=1.21.9 <=1.21.10 (Fabric). Die Anzeige selbst steckt in nowplaying.core. */
public final class NowPlayingMod implements ClientModInitializer {
    private static final KeyMapping.Category CAT = KeyMapping.Category.register(ResourceLocation.fromNamespaceAndPath("nowplaying", "main"));
    private static final Action[] ACTIONS = Action.values();
    private final KeyMapping[] keys = new KeyMapping[ACTIONS.length];
    private final ResourceLocation[] ids = new ResourceLocation[4];
    private final String[] loaded = { "", "", "", "" };
    private final boolean[] ok = new boolean[4];
    private static Screen openScreen;
    /** Die Tastatur-Art dieser Version (KEYSYM bzw. KEYBOARD) – genau die von „nicht belegt“. */
    private static final InputConstants.Type KEYBOARD = InputConstants.UNKNOWN.getType();

    /** Eigener Bildschirm für die Einstellungen; gezeichnet wird über die Fabric-Events. */
    private static final class SettingsScreen extends Screen {
        SettingsScreen() { super(Component.literal("Now Playing")); }
        @Override public boolean isPauseScreen() { return false; }
    }

    @Override
    public void onInitializeClient() {
        for (int i = 0; i < ACTIONS.length; i++) {
            // Tastennummern immer von Minecraft holen: ab 26.3 (SDL) heißt „nicht belegt“ 0 statt -1
            char d = ACTIONS[i].defaultKey;
            int code = d == 'J' ? InputConstants.KEY_J : d == 'K' ? InputConstants.KEY_K : InputConstants.UNKNOWN.getValue();
            keys[i] = KeyBindingHelper.registerKeyBinding(new KeyMapping(ACTIONS[i].key, KEYBOARD, code, CAT));
        }
        for (int i = 0; i < 4; i++) ids[i] = ResourceLocation.fromNamespaceAndPath("nowplaying", "cover_" + i);

        Hud hud = Hud.INSTANCE;
        hud.openSettings = () -> {
            if (!hud.settings.isOpen()) Minecraft.getInstance().setScreen(new SettingsScreen());
        };
        hud.settings.close = () -> {
            Screen open = openScreen;
            if (open != null) open.onClose();
        };
        hud.settings.keys = new K();
        hud.settings.keyEscape = InputConstants.KEY_ESCAPE;
        hud.settings.keyBackspace = InputConstants.KEY_BACKSPACE;
        hud.settings.keyDelete = InputConstants.KEY_DELETE;
        hud.settings.mouseLeft = InputConstants.MOUSE_BUTTON_LEFT;
        hud.settings.mouseRight = InputConstants.MOUSE_BUTTON_RIGHT;

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            for (int i = 0; i < keys.length; i++) {
                while (keys[i].consumeClick()) hud.action(ACTIONS[i]);
            }
        });

        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof SettingsScreen)) return;
            openScreen = screen;
            hud.settings.opened();
            ScreenEvents.afterRender(screen).register((s, g, mx, my, delta) -> hud.settings.draw(new G(g, Minecraft.getInstance()), mx, my));
            ScreenKeyboardEvents.allowKeyPress(screen).register((s, ev) -> hud.settings.key(ev.key()));
            ScreenMouseEvents.allowMouseClick(screen).register((s, ev) -> hud.settings.click(ev.x(), ev.y(), ev.button()));
            ScreenEvents.remove(screen).register(s -> { if (openScreen == s) openScreen = null; hud.settings.closed(); });
        });
        HudElementRegistry.addLast(ResourceLocation.fromNamespaceAndPath("nowplaying", "hud"), (g, delta) -> render(g));
        hud.start(FabricLoader.getInstance().getConfigDir());
    }

    private void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getDebugOverlay().showDebugScreen() || Hud.INSTANCE.settings.isOpen()) return;
        int top = 0;
        if (mc.player != null && !mc.player.getActiveEffects().isEmpty()) {
            for (MobEffectInstance e : mc.player.getActiveEffects()) {
                if (!e.showIcon()) continue;
                top = Math.max(top, 26);
                if (!e.getEffect().value().isBeneficial()) { top = 52; break; }
            }
        }
        Hud.INSTANCE.render(new G(g, mc), top);
    }

    /** Lädt ein Cover nur neu, wenn sich das Bild geändert hat. */
    private boolean texture(Minecraft mc, int slot) {
        Model.Cover c = Hud.INSTANCE.bridge.cover(slot);
        if (!c.key.equals(loaded[slot])) {
            loaded[slot] = c.key;
            ok[slot] = false;
            if (c.png != null) {
                try {
                    NativeImage img = NativeImage.read(new ByteArrayInputStream(c.png));
                    DynamicTexture tex = new DynamicTexture(() -> "nowplaying_cover", img);
                    tex.setFilter(true, false);
                    mc.getTextureManager().register(ids[slot], tex);
                    ok[slot] = true;
                } catch (Exception ignored) { /* kaputtes Bild */ }
            }
        }
        return ok[slot];
    }

    /** Tastenbelegung für den Einstellungs-Bildschirm. */
    private final class K implements Keys {
        public String keyName(int i) { return keys[i].getTranslatedKeyMessage().getString(); }
        public boolean unbound(int i) { return keys[i].isUnbound(); }
        public boolean conflict(int i) {
            if (keys[i].isUnbound()) return false;
            String mine = keys[i].saveString();
            for (KeyMapping other : Minecraft.getInstance().options.keyMappings) {
                if (other != keys[i] && !other.isUnbound() && mine.equals(other.saveString())) return true;
            }
            return false;
        }
        public void bind(int i, int code) { keys[i].setKey(KEYBOARD.getOrCreate(code)); save(); }
        public void unbind(int i) { keys[i].setKey(InputConstants.UNKNOWN); save(); }
        public void reset(int i) { keys[i].setKey(keys[i].getDefaultKey()); save(); }
        private void save() {
            KeyMapping.resetMapping();
            Minecraft.getInstance().options.save();
        }
    }

    private final class G implements Gfx {
        private final GuiGraphics g;
        private final Minecraft mc;
        private final ArrayDeque<Float> scales = new ArrayDeque<>();
        private float sc = 1f;
        G(GuiGraphics g, Minecraft mc) { this.g = g; this.mc = mc; }
        public int screenWidth() { return g.guiWidth(); }
        public int screenHeight() { return g.guiHeight(); }
        public void fill(int x1, int y1, int x2, int y2, int argb) { if (x2 > x1 && y2 > y1) g.fill(x1, y1, x2, y2, argb); }
        public void text(String s, int x, int y, int argb) { g.drawString(mc.font, s, x, y, argb, true); }
        public int width(String s) { return mc.font.width(s); }
        public boolean image(int slot, int x, int y, int size) {
            if (!texture(mc, slot)) return false;
            int src = slot == 0 ? 64 : 32;
            g.blit(RenderPipelines.GUI_TEXTURED, ids[slot], x, y, 0, 0, size, size, src, src, src, src);
            return true;
        }
        public void push(float s) {
            scales.push(sc);
            sc *= s;
            g.pose().pushMatrix();
            g.pose().scale(s, s);
        }
        public void pop() {
            g.pose().popMatrix();
            sc = scales.isEmpty() ? 1f : scales.pop();
        }
        public void clip(int x1, int y1, int x2, int y2) {
            // Ab 1.21.6 rechnet Minecraft die Vergrößerung selbst ein, davor nicht
            if (true) g.enableScissor(x1, y1, x2, y2);
            else g.enableScissor(Math.round(x1 * sc), Math.round(y1 * sc), Math.round(x2 * sc), Math.round(y2 * sc));
        }
        public void unclip() { g.disableScissor(); }
    }
}
