package nowplaying.core;

/**
 * Künstler-Bühnen im Minecraft-Stil: kleine Licht-Effekte hinter dem Inhalt der Karte.
 * Alles wird aus der Zeit berechnet (keine Teilchen-Listen), so bleibt es leicht und ruckelfrei.
 */
final class Fx {
    private Fx() {}

    /** Zeichnet den Effekt in das Rechteck. a = Deckkraft (0..1), beat = 0..1 kurz nach jedem Schlag. */
    static void draw(Gfx g, Model.Vibe v, int x, int y, int w, int h, int accent, float a, long now, float beat) {
        if (v == null || a <= 0.02f) return;
        float t = (now % 3_600_000L) / 1000f;
        String id = v.id;
        int gold = 0xFFD27A, pink = 0xFF7AD9, amber = 0xFFB347, white = 0xFFFFFF;
        g.clip(x + 1, y + 1, x + w - 1, y + h - 1);
        switch (alias(v.fx)) {
            case "oilshow": oil(g, x, y, w, h, a, t, beat); break;
            case "monolith": sweep(g, x, y, w, h, a, t, "eminem".equals(id) ? 1.6f : 0.7f); grain(g, x, y, w, h, a * 0.6f, now, 0xFFFFFF, 18); break;
            case "vhs": vhs(g, x, y, w, h, a, t, now); break;
            case "diamonds": twinkle(g, x, y, w, h, a, t, white, 18, true); break;
            case "glitter": twinkle(g, x, y, w, h, a, t, "beyonce".equals(id) ? gold : "nicki".equals(id) ? pink : mix(accent, white, 0.4f), 22, true); break;
            case "embers": particles(g, x, y, w, h, a * ("post".equals(id) ? 0.7f : 1f), t, 0xFF8A3D, 0xFFD05A, 16, -18f, null); break;
            case "streaks": streaks(g, x, y, w, h, a, t, "apache".equals(id) ? amber : 0xFF3048); break;
            case "rain": rain(g, x, y, w, h, a, t, 0x9CC8FF, 26); break;
            case "deep": glowBottom(g, x, y, w, h, a * (0.55f + 0.45f * beat), 0x1A4BFF); break;
            case "spotlight": spotlight(g, x, y, w, h, a, t); if (!"kendrick".equals(id)) twinkle(g, x, y, w, h, a * 0.8f, t, gold, 10, false); break;
            case "sunset": sunset(g, x, y, w, h, a); break;
            case "pixels": pixels(g, x, y, w, h, a, now, accent); break;
            case "petals": particles(g, x, y, w, h, a, t, 0xFF9CC8, 0xFFD6E8, 12, 10f, null); break;
            case "rays": rays(g, x, y, w, h, a, t, "latin".equals(id) ? 0xFF9A3C : 0xFFC94D); break;
            case "vamp": vignette(g, x, y, w, h, a * (0.5f + 0.5f * beat), 0xC8102E); break;
            case "film": grain(g, x, y, w, h, a, now, 0xF3E3C3, 40); scratch(g, x, y, h, a, now); break;
            case "disco": disco(g, x, y, w, h, a, t); break;
            case "clouds": clouds(g, x, y, w, h, a, t); break;
            case "ocean": waves(g, x, y, w, h, a, t, 0x3FA7FF); break;
            case "storm": rain(g, x, y, w, h, a * 0.8f, t, 0xB8C8FF, 22); flash(g, x, y, w, h, a, now); break;
            case "crowd": crowd(g, x, y, w, h, a, t, "kpop".equals(id), accent); break;
            case "moon": moon(g, x, y, w, h, a, t); break;
            case "equalizer": equalizer(g, x, y, w, h, a, t, beat, accent); break;
            case "lasers": lasers(g, x, y, w, h, a, t); break;
            case "fireworks": fireworks(g, x, y, w, h, a, now); break;
            case "snow": snow(g, x, y, w, h, a, t); break;
            case "hearts": particles(g, x, y, w, h, a, t, 0xFF5C8A, 0xFF9CB8, 7, -14f, "♥"); break;
            case "money": particles(g, x, y, w, h, a, t, 0x7CFF9A, 0xC8FFD2, 7, 16f, "$"); break;
            case "smoke": smoke(g, x, y, w, h, a, t); break;
            case "space": space(g, x, y, w, h, a, t); break;
            case "coderain": code(g, x, y, w, h, a, t, accent); break;
            case "fire": fire(g, x, y, w, h, a, t, beat); break;
            case "lightning": lightning(g, x, y, w, h, a, now); break;
            case "confetti": confetti(g, x, y, w, h, a, t); break;
            case "bubbles": bubbles(g, x, y, w, h, a, t); break;
            case "rings": rings(g, x, y, w, h, a, t, beat); break;
            default: twinkle(g, x, y, w, h, a, t, mix(accent, white, 0.4f), 12, false);
        }
        g.unclip();
    }

    // ------------------------------------------------------------ Bausteine
    private static void oil(Gfx g, int x, int y, int w, int h, float a, float t, float beat) {
        int cols = Math.max(8, w / 6);
        for (int i = 0; i < cols; i++) {
            int x1 = x + w * i / cols, x2 = x + w * (i + 1) / cols;
            float u = i / (float) cols;
            for (int j = 0; j < 4; j++) {
                int y1 = y + h * j / 4, y2 = y + h * (j + 1) / 4;
                float hue = (float) (0.5 + 0.5 * Math.sin(u * 4.2 + t * 0.35 + j * 0.9 + Math.sin(t * 0.21 + u * 6) * 1.3));
                float hh = (hue * 0.75f + t * 0.03f) % 1f;
                g.fill(x1, y1, x2, y2, Hud.col(hsv(hh, 0.75f, 1f), a * (0.10f + 0.06f * beat)));
            }
        }
    }

    private static void sweep(Gfx g, int x, int y, int w, int h, float a, float t, float speed) {
        float p = (t * speed) % 1.6f - 0.3f;
        int sy = y + Math.round(p * h);
        for (int k = 0; k < 6; k++) g.fill(x, sy - k, x + w, sy - k + 1, Hud.col(0xFFFFFF, a * (0.22f - k * 0.035f)));
    }

    private static void vhs(Gfx g, int x, int y, int w, int h, float a, float t, long now) {
        for (int yy = y + 1; yy < y + h; yy += 3) g.fill(x, yy, x + w, yy + 1, Hud.col(0x000000, a * 0.18f));
        long slot = now / 140;
        if (rnd(slot, 1) < 0.35f) {
            int gy = y + (int) (rnd(slot, 2) * h), gh = 1 + (int) (rnd(slot, 3) * 3), off = (int) ((rnd(slot, 4) - 0.5f) * 10);
            g.fill(x + off, gy, x + w + off, gy + gh, Hud.col(0xFF2A55, a * 0.25f));
            g.fill(x - off, gy + gh, x + w - off, gy + gh + 1, Hud.col(0x2AE0FF, a * 0.25f));
        }
        float roll = (t * 0.25f) % 1f;
        g.fill(x, y + Math.round(roll * h), x + w, y + Math.round(roll * h) + 2, Hud.col(0xFFFFFF, a * 0.08f));
    }

    private static void twinkle(Gfx g, int x, int y, int w, int h, float a, float t, int color, int n, boolean big) {
        for (int i = 0; i < n; i++) {
            float px = rnd(i, 11), py = rnd(i, 12);
            float tw = (float) Math.max(0, Math.sin(t * (1.5 + rnd(i, 13) * 2.5) + i * 7.1));
            if (tw < 0.2f) continue;
            int cx = x + Math.round(px * (w - 2)), cy = y + Math.round(py * (h - 2));
            int c = Hud.col(color, a * tw * 0.8f);
            g.fill(cx, cy, cx + 1, cy + 1, c);
            if (big && tw > 0.75f) {
                g.fill(cx - 1, cy, cx + 2, cy + 1, c);
                g.fill(cx, cy - 1, cx + 1, cy + 2, c);
            }
        }
    }

    /** Aufsteigende (speed < 0) oder fallende Teilchen, optional als Zeichen. */
    private static void particles(Gfx g, int x, int y, int w, int h, float a, float t, int c1, int c2, int n, float speed, String glyph) {
        for (int i = 0; i < n; i++) {
            float sp = Math.abs(speed) * (0.6f + rnd(i, 21) * 0.8f);
            float travel = (t * sp + rnd(i, 22) * (h + 20)) % (h + 20);
            int py = speed < 0 ? y + h + 10 - Math.round(travel) : y - 10 + Math.round(travel);
            int px = x + Math.round(rnd(i, 23) * w + (float) Math.sin(t * 1.3 + i) * 4);
            float life = 1 - Math.abs(travel / (h + 20) - 0.5f) * 2;
            int c = Hud.col(rnd(i, 24) < 0.5f ? c1 : c2, a * (0.35f + 0.45f * life));
            if (glyph != null) g.text(glyph, px, py, c);
            else { int s = rnd(i, 25) < 0.3f ? 2 : 1; g.fill(px, py, px + s, py + s, c); }
        }
    }

    private static void streaks(Gfx g, int x, int y, int w, int h, float a, float t, int color) {
        for (int i = 0; i < 9; i++) {
            float sp = 60 + rnd(i, 31) * 90;
            int len = 14 + Math.round(rnd(i, 32) * 30);
            int px = x + w - Math.round((t * sp + rnd(i, 33) * (w + len)) % (w + len));
            int py = y + Math.round(rnd(i, 34) * (h - 2));
            g.fill(px, py, px + len, py + 1, Hud.col(color, a * 0.45f));
            g.fill(px, py, px + 3, py + 1, Hud.col(0xFFFFFF, a * 0.6f));
        }
    }

    private static void rain(Gfx g, int x, int y, int w, int h, float a, float t, int color, int n) {
        for (int i = 0; i < n; i++) {
            float sp = 110 + rnd(i, 41) * 80;
            int py = y - 6 + Math.round((t * sp + rnd(i, 42) * (h + 6)) % (h + 6));
            int px = x + Math.round(rnd(i, 43) * w);
            g.fill(px, py, px + 1, py + 4, Hud.col(color, a * 0.35f));
        }
    }

    private static void glowBottom(Gfx g, int x, int y, int w, int h, float a, int color) {
        for (int k = 0; k < 8; k++) {
            int y1 = y + h - (k + 1) * h / 10;
            g.fill(x, y1, x + w, y1 + h / 10 + 1, Hud.col(color, a * (0.22f - k * 0.025f)));
        }
    }

    private static void spotlight(Gfx g, int x, int y, int w, int h, float a, float t) {
        int cx = x + w / 2 + Math.round((float) Math.sin(t * 0.6) * w * 0.25f);
        for (int row = 0; row < h; row += 2) {
            int half = 4 + row * 2 / 3;
            g.fill(cx - half, y + row, cx + half, y + row + 2, Hud.col(0xFFF4D6, a * (0.12f - row * 0.06f / Math.max(1, h))));
        }
    }

    private static void sunset(Gfx g, int x, int y, int w, int h, float a) {
        int[] c = { 0x2B1055, 0x7A1F5C, 0xD9465B, 0xFF8C42, 0xFFC857 };
        for (int k = 0; k < c.length; k++) {
            int y1 = y + h - (c.length - k) * h / 7;
            g.fill(x, y1, x + w, y1 + h / 7 + 1, Hud.col(c[k], a * 0.16f));
        }
    }

    private static void pixels(Gfx g, int x, int y, int w, int h, float a, long now, int accent) {
        long slot = now / 220;
        int[] pal = { accent, 0xFF3CAC, 0x2BD2FF, 0xFFE14D };
        for (int i = 0; i < 14; i++) {
            if (rnd(slot * 31 + i, 51) < 0.45f) continue;
            int s = 3;
            int px = x + (int) (rnd(i * 7 + slot, 52) * (w / s)) * s, py = y + (int) (rnd(i * 13 + slot, 53) * (h / s)) * s;
            g.fill(px, py, px + s, py + s, Hud.col(pal[i % pal.length], a * 0.4f));
        }
    }

    private static void rays(Gfx g, int x, int y, int w, int h, float a, float t, int color) {
        for (int i = 0; i < 6; i++) {
            float ang = 0.35f + i * 0.22f + (float) Math.sin(t * 0.4 + i) * 0.05f;
            for (int s = 0; s < w + h; s += 3) {
                int px = x + Math.round((float) Math.cos(ang) * s), py = y + Math.round((float) Math.sin(ang) * s);
                if (px > x + w || py > y + h) break;
                g.fill(px, py, px + 3, py + 2, Hud.col(color, a * 0.10f));
            }
        }
    }

    private static void vignette(Gfx g, int x, int y, int w, int h, float a, int color) {
        for (int k = 0; k < 5; k++) {
            int c = Hud.col(color, a * (0.24f - k * 0.045f));
            g.fill(x + k * 2, y, x + k * 2 + 2, y + h, c);
            g.fill(x + w - k * 2 - 2, y, x + w - k * 2, y + h, c);
            g.fill(x, y + k * 2, x + w, y + k * 2 + 2, c);
            g.fill(x, y + h - k * 2 - 2, x + w, y + h - k * 2, c);
        }
    }

    private static void grain(Gfx g, int x, int y, int w, int h, float a, long now, int color, int n) {
        long slot = now / 70;
        for (int i = 0; i < n; i++) {
            int px = x + (int) (rnd(slot * 97 + i, 61) * w), py = y + (int) (rnd(slot * 89 + i, 62) * h);
            g.fill(px, py, px + 1, py + 1, Hud.col(color, a * 0.25f));
        }
    }

    private static void scratch(Gfx g, int x, int y, int h, float a, long now) {
        long slot = now / 400;
        if (rnd(slot, 71) < 0.5f) return;
        int px = x + 4 + (int) (rnd(slot, 72) * 180);
        g.fill(px, y, px + 1, y + h, Hud.col(0xFFFFFF, a * 0.12f));
    }

    private static void disco(Gfx g, int x, int y, int w, int h, float a, float t) {
        int[] pal = { 0xFF4FD8, 0x4FC3FF, 0xFFE04F, 0x7CFF6B, 0xB06BFF };
        for (int i = 0; i < 18; i++) {
            float ang = t * 0.5f + i * 0.7f;
            int px = x + w / 2 + Math.round((float) Math.cos(ang) * w * (0.2f + rnd(i, 81) * 0.35f));
            int py = y + h / 2 + Math.round((float) Math.sin(ang * 1.3f) * h * (0.2f + rnd(i, 82) * 0.3f));
            g.fill(px, py, px + 2, py + 2, Hud.col(pal[i % pal.length], a * 0.45f));
        }
    }

    private static void clouds(Gfx g, int x, int y, int w, int h, float a, float t) {
        for (int i = 0; i < 4; i++) {
            int cw = 30 + Math.round(rnd(i, 91) * 30), ch = 6 + Math.round(rnd(i, 92) * 5);
            int px = x - cw + Math.round((t * (6 + i * 2) + rnd(i, 93) * (w + cw)) % (w + cw));
            int py = y + Math.round(rnd(i, 94) * (h - ch));
            int c = Hud.col(0xFFFFFF, a * 0.08f);
            g.fill(px + 4, py, px + cw - 4, py + ch, c);
            g.fill(px, py + 2, px + cw, py + ch - 2, c);
        }
    }

    private static void waves(Gfx g, int x, int y, int w, int h, float a, float t, int color) {
        for (int band = 0; band < 3; band++) {
            for (int px = x; px < x + w; px += 2) {
                int py = y + h - 6 - band * 5 + Math.round((float) Math.sin(px * 0.08 + t * (1.2 + band * 0.4) + band) * 2);
                g.fill(px, py, px + 2, y + h, Hud.col(color, a * 0.05f));
            }
        }
    }

    private static void flash(Gfx g, int x, int y, int w, int h, float a, long now) {
        long slot = now / 2600;
        long into = now % 2600;
        if (rnd(slot, 101) < 0.5f || into > 220) return;
        float f = into < 60 ? 1 : into < 120 ? 0.3f : into < 160 ? 0.8f : 0.2f;
        g.fill(x, y, x + w, y + h, Hud.col(0xDDE6FF, a * 0.22f * f));
    }

    private static void crowd(Gfx g, int x, int y, int w, int h, float a, float t, boolean pastel, int accent) {
        int[] pal = pastel ? new int[] { 0xFFB3E6, 0xB3E0FF, 0xD9B3FF, 0xFFF0B3 } : new int[] { 0xFFFFFF, mix(accent, 0xFFFFFF, 0.5f) };
        for (int i = 0; i < 22; i++) {
            int px = x + 3 + Math.round(i * (w - 6) / 21f + (float) Math.sin(t * 1.6 + i) * 2);
            int py = y + h - 5 - Math.round(rnd(i, 111) * 6) + Math.round((float) Math.sin(t * 2.2 + i * 0.8) * 2);
            g.fill(px, py, px + 2, py + 2, Hud.col(pal[i % pal.length], a * 0.55f));
        }
    }

    private static void moon(Gfx g, int x, int y, int w, int h, float a, float t) {
        int mx = x + w - 22, my = y + 6;
        int[] rows = { 3, 5, 6, 6, 6, 5, 3 };
        for (int r = 0; r < rows.length; r++) g.fill(mx + 6 - rows[r], my + r * 2, mx + 6 + rows[r], my + r * 2 + 2, Hud.col(0xF4F1E0, a * 0.22f));
        twinkle(g, x, y, w, h, a * 0.8f, t, 0xFFFFFF, 14, false);
    }

    private static void equalizer(Gfx g, int x, int y, int w, int h, float a, float t, float beat, int accent) {
        int bars = Math.max(10, w / 8);
        for (int i = 0; i < bars; i++) {
            float v = 0.25f + 0.55f * (float) Math.abs(Math.sin(t * (2.1 + rnd(i, 121) * 2.4) + i)) + 0.2f * beat;
            int bh = Math.round(Math.min(1, v) * h * 0.45f);
            int bx = x + i * w / bars;
            g.fill(bx + 1, y + h - bh, bx + w / bars - 1, y + h, Hud.col(mix(accent, 0xFFFFFF, 0.2f), a * 0.18f));
        }
    }

    private static void lasers(Gfx g, int x, int y, int w, int h, float a, float t) {
        int[] pal = { 0x39FF14, 0xFF2CDF, 0x2CF0FF };
        for (int i = 0; i < 5; i++) {
            float ang = (float) (Math.PI / 2 + Math.sin(t * (0.8 + i * 0.25) + i * 1.7) * 1.1);
            int ox = x + w / 2, oy = y + h + 2;
            for (int s = 0; s < h * 2; s += 2) {
                int px = ox + Math.round((float) Math.cos(ang) * s), py = oy - Math.round((float) Math.sin(ang) * s);
                if (py < y) break;
                g.fill(px, py, px + 1, py + 2, Hud.col(pal[i % pal.length], a * 0.45f));
            }
        }
    }

    private static void fireworks(Gfx g, int x, int y, int w, int h, float a, long now) {
        for (int b = 0; b < 2; b++) {
            long period = 1800 + b * 700;
            long slot = (now + b * 900) / period;
            float p = ((now + b * 900) % period) / (float) period;
            int cx = x + 15 + (int) (rnd(slot * 3 + b, 131) * (w - 30)), cy = y + 8 + (int) (rnd(slot * 5 + b, 132) * (h / 2f));
            int col = hsv(rnd(slot + b, 133), 0.7f, 1f);
            float fade = 1 - p;
            for (int i = 0; i < 12; i++) {
                double ang = i * Math.PI * 2 / 12;
                int px = cx + (int) Math.round(Math.cos(ang) * p * 18), py = cy + (int) Math.round(Math.sin(ang) * p * 14 + p * p * 6);
                g.fill(px, py, px + 1, py + 1, Hud.col(col, a * 0.8f * fade));
            }
        }
    }

    private static void snow(Gfx g, int x, int y, int w, int h, float a, float t) {
        for (int i = 0; i < 26; i++) {
            float sp = 8 + rnd(i, 141) * 12;
            int py = y - 3 + Math.round((t * sp + rnd(i, 142) * (h + 3)) % (h + 3));
            int px = x + Math.round(rnd(i, 143) * w + (float) Math.sin(t * 0.9 + i) * 3);
            int s = rnd(i, 144) < 0.3f ? 2 : 1;
            g.fill(px, py, px + s, py + s, Hud.col(0xFFFFFF, a * 0.55f));
        }
    }

    private static void smoke(Gfx g, int x, int y, int w, int h, float a, float t) {
        for (int i = 0; i < 7; i++) {
            float travel = (t * (5 + rnd(i, 151) * 5) + rnd(i, 152) * (h + 16)) % (h + 16);
            int s = 6 + Math.round(travel / 4);
            int px = x + Math.round(rnd(i, 153) * w + (float) Math.sin(t * 0.5 + i) * 6) - s / 2;
            int py = y + h + 8 - Math.round(travel) - s / 2;
            g.fill(px, py, px + s, py + s, Hud.col(0xC8D2DC, a * 0.05f));
        }
    }

    private static void space(Gfx g, int x, int y, int w, int h, float a, float t) {
        int cx = x + w / 2, cy = y + h / 2;
        for (int i = 0; i < 24; i++) {
            float z = (t * (0.25f + rnd(i, 161) * 0.3f) + rnd(i, 162)) % 1f;
            double ang = rnd(i, 163) * Math.PI * 2;
            float r = z * z * w * 0.7f;
            int px = cx + (int) Math.round(Math.cos(ang) * r), py = cy + (int) Math.round(Math.sin(ang) * r * 0.6);
            int len = Math.max(1, Math.round(z * 4));
            g.fill(px, py, px + len, py + 1, Hud.col(0xFFFFFF, a * Math.min(1, z * 1.5f) * 0.7f));
        }
    }

    private static void code(Gfx g, int x, int y, int w, int h, float a, float t, int accent) {
        String chars = "01アイウエカキクケ<>/{}#";
        int cols = Math.max(6, w / 12);
        for (int i = 0; i < cols; i++) {
            float sp = 18 + rnd(i, 171) * 22;
            int py = y - 10 + Math.round((t * sp + rnd(i, 172) * (h + 10)) % (h + 10));
            int px = x + i * w / cols + 2;
            int ci = (int) ((t * 6 + i * 3) % chars.length());
            g.text(String.valueOf(chars.charAt(ci)), px, py, Hud.col(0x5BFF8A, a * 0.4f));
        }
    }

    /** Neuere Bühnen der Desktop-App auf die passende Minecraft-Variante abbilden. */
    static String alias(String fx) {
        switch (fx) {
            case "strings": case "umbrella": case "window": return "rain";
            case "arena": case "chopper": return "spotlight";
            case "pulse808": case "ripples": return "rings";
            case "opera": case "summer": case "heat": return "sunset";
            case "industrial": case "glitchbars": case "neonsign": return "vhs";
            case "phaser": return "clouds";
            case "glass": case "acid": case "kaleido": case "aurora": return "oilshow";
            case "timelapse": case "stars": return "moon";
            case "doof": return "lasers";
            case "haze": return "smoke";
            case "city": return "crowd";
            case "scope": case "vu": return "equalizer";
            case "jungle": return "petals";
            case "rhythm": case "paint": case "ledwall": return "pixels";
            case "daisies": case "confetti": return "confetti";
            case "sparks": case "pyro": return "embers";
            case "lightning": return "lightning";
            case "vectorgrid": return "coderain";
            case "vinyl": case "swirl": return "disco";
            case "chrome": return "monolith";
            case "bubbles": case "balloons": return "bubbles";
            default: return fx;
        }
    }

    private static void fire(Gfx g, int x, int y, int w, int h, float a, float t, float beat) {
        int cols = Math.max(10, w / 5);
        for (int i = 0; i < cols; i++) {
            float fl = 0.5f + 0.5f * (float) (Math.sin(t * (5 + i % 4) + i * 1.7) * Math.sin(t * 2.3 + i));
            int fh = Math.round(h * (0.18f + fl * 0.14f + beat * 0.2f));
            int x1 = x + w * i / cols, x2 = x + w * (i + 1) / cols;
            for (int k = 0; k < fh; k += 2) {
                float u = k / (float) Math.max(1, fh);
                int c = u < 0.3f ? 0xFFD27A : u < 0.65f ? 0xFF7A2A : 0xC8301A;
                g.fill(x1, y + h - k - 2, x2, y + h - k, Hud.col(c, a * 0.22f * (1 - u)));
            }
        }
    }

    private static void lightning(Gfx g, int x, int y, int w, int h, float a, long now) {
        long slot = now / 1800;
        long into = now % 1800;
        if (into > 260 || rnd(slot, 181) < 0.3f) return;
        float f = into < 80 ? 1 : into < 140 ? 0.35f : 0.8f;
        int bx = x + 10 + (int) (rnd(slot, 182) * (w - 20)), by = y;
        while (by < y + h) {
            int nx = bx + (int) ((rnd(slot * 31 + by, 183) - 0.5f) * 10);
            int ny = by + 4 + (int) (rnd(slot * 17 + by, 184) * 6);
            for (int k = 0; k <= 4; k++) {
                int px = bx + (nx - bx) * k / 4, py = by + (ny - by) * k / 4;
                g.fill(px, py, px + 1, py + 2, Hud.col(0xE6ECFF, a * 0.9f * f));
            }
            bx = nx; by = ny;
        }
        g.fill(x, y, x + w, y + h, Hud.col(0xCFD8FF, a * 0.08f * f));
    }

    private static void confetti(Gfx g, int x, int y, int w, int h, float a, float t) {
        int[] pal = { 0xFF4D6D, 0xFFD23F, 0x3EC1F3, 0x7CE38B, 0xC77DFF };
        for (int i = 0; i < 24; i++) {
            float sp = 14 + rnd(i, 191) * 18;
            int py = y - 4 + Math.round((t * sp + rnd(i, 192) * (h + 4)) % (h + 4));
            int px = x + Math.round(rnd(i, 193) * w + (float) Math.sin(t * 2 + i) * 4);
            boolean flat = Math.sin(t * 6 + i) > 0;
            g.fill(px, py, px + (flat ? 3 : 1), py + (flat ? 1 : 2), Hud.col(pal[i % pal.length], a * 0.7f));
        }
    }

    private static void bubbles(Gfx g, int x, int y, int w, int h, float a, float t) {
        for (int i = 0; i < 9; i++) {
            float sp = 8 + rnd(i, 201) * 10;
            int r = 2 + (int) (rnd(i, 202) * 3);
            int py = y + h + r - Math.round((t * sp + rnd(i, 203) * (h + 2 * r)) % (h + 2 * r));
            int px = x + Math.round(rnd(i, 204) * w + (float) Math.sin(t + i) * 3);
            int c = Hud.col(hsv((t * 0.1f + i * 0.13f) % 1f, 0.4f, 1f), a * 0.55f);
            g.fill(px - r, py - 1, px - r + 1, py + 1, c);
            g.fill(px + r, py - 1, px + r + 1, py + 1, c);
            g.fill(px - 1, py - r, px + 1, py - r + 1, c);
            g.fill(px - 1, py + r, px + 1, py + r + 1, c);
            g.fill(px - r / 2, py - r / 2, px - r / 2 + 1, py - r / 2 + 1, Hud.col(0xFFFFFF, a * 0.6f));
        }
    }

    private static void rings(Gfx g, int x, int y, int w, int h, float a, float t, float beat) {
        int cx = x + w / 2, cy = y + h / 2;
        for (int k = 0; k < 3; k++) {
            float p = ((t * 0.6f + k / 3f) % 1f);
            int r = Math.round(p * w * 0.55f);
            int c = Hud.col(0xC4D6EC, a * (1 - p) * (0.45f + beat * 0.3f));
            for (int s = 0; s < 48; s++) {
                double ang = s * Math.PI * 2 / 48;
                int px = cx + (int) Math.round(Math.cos(ang) * r), py = cy + (int) Math.round(Math.sin(ang) * r * 0.45);
                g.fill(px, py, px + 1, py + 1, c);
            }
        }
    }

    // ------------------------------------------------------------ Hilfen
    /** Pseudo-Zufall 0..1, immer gleich für dieselben Werte. */
    static float rnd(long i, int salt) {
        long z = i * 0x9E3779B97F4A7C15L + salt * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        z = z ^ (z >>> 31);
        return (z >>> 40) / (float) (1L << 24);
    }

    static int hsv(float h, float s, float v) {
        h = ((h % 1f) + 1f) % 1f;
        int i = (int) (h * 6);
        float f = h * 6 - i, p = v * (1 - s), q = v * (1 - f * s), u = v * (1 - (1 - f) * s);
        float r, gg, b;
        switch (i % 6) {
            case 0: r = v; gg = u; b = p; break;
            case 1: r = q; gg = v; b = p; break;
            case 2: r = p; gg = v; b = u; break;
            case 3: r = p; gg = q; b = v; break;
            case 4: r = u; gg = p; b = v; break;
            default: r = v; gg = p; b = q;
        }
        return (Math.round(r * 255) << 16) | (Math.round(gg * 255) << 8) | Math.round(b * 255);
    }

    static int mix(int a, int b, float t) { return Hud.mix(a, b, t); }
}
