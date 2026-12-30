package dev.nebula.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class Draw {
    public static final int TEXT = 0xFFEDEDF0, LINE = 0x28FFFFFF;
    public static int BG, CARD, CARD_OFF, FIELD, DIM;

    /** Cząsteczki w tle okna. */
    public enum Effect { STARS, PETALS, BUBBLES, LEAVES, EMBERS, SNOW }

    public record Theme(String name, int accent, int bg, int card, int cardOff, int field, int dim, Effect effect) {}

    public static final Theme[] THEMES = {
            new Theme("Nebula", 0xFFE0607A, 0xE6121215, 0xB02A2A31, 0x901F1F25, 0xFF26262C, 0xFF8A8A92, Effect.STARS),
            new Theme("Sakura", 0xFFFF8FBC, 0xE02A1822, 0x90583246, 0x60482A3A, 0xFF402634, 0xFFBF98AA, Effect.PETALS),
            new Theme("Ocean", 0xFF4FC3F7, 0xE00C1B2A, 0x90204058, 0x601A3448, 0xFF172E42, 0xFF86A6BC, Effect.BUBBLES),
            new Theme("Matcha", 0xFF9CCC65, 0xE0171F14, 0x90344230, 0x602C3828, 0xFF283424, 0xFF98A890, Effect.LEAVES),
            new Theme("Sunset", 0xFFFF8A50, 0xE0231418, 0x90503030, 0x60422828, 0xFF3A2224, 0xFFB99890, Effect.EMBERS),
            new Theme("Snow", 0xFFA9D8FF, 0xE01A2130, 0x903A465C, 0x60323C50, 0xFF2C3548, 0xFF9AA6BA, Effect.SNOW),
            new Theme("Amethyst", 0xFF8B5CF6, 0xF2161422, 0xB02C2940, 0x90232034, 0xFF2E2A45, 0xFF8B889C, Effect.STARS)};
    public static int theme;

    static { setTheme(6); }

    public static void setTheme(int index) {
        theme = index;
        Theme t = THEMES[index];
        BG = t.bg();
        CARD = t.card();
        CARD_OFF = t.cardOff();
        FIELD = t.field();
        DIM = t.dim();
    }

    public static int accent() { return THEMES[theme].accent(); }

    /** Animowane tło; pozycje wynikają z czasu, więc nic nie trzeba przechowywać. */
    public static void effect(DrawContext c, Theme t, int x, int y, int w, int h, int count) {
        double time = (System.currentTimeMillis() % 3_600_000L) / 1000.0;
        Effect e = t.effect();
        boolean rising = e == Effect.BUBBLES || e == Effect.EMBERS;
        double speed = switch (e) {
            case STARS -> 0;
            case SNOW -> 14;
            case EMBERS -> 20;
            default -> 11;
        };
        int rgb = t.accent() & 0xFFFFFF;
        c.enableScissor(x, y, x + w, y + h);
        for (int i = 0; i < count; i++) {
            double fall = (i * 67.7 + time * speed * (0.7 + (i % 5) * 0.15)) % (h + 10);
            int py = y + (int) (rising ? h - fall : fall - 10);
            int px = x + (int) ((i * 97.3) % w + (e == Effect.STARS ? 0 : Math.sin(time + i) * 7));
            int size = 2 + i % 3;
            int alpha = e == Effect.STARS ? (int) (60 + 50 * Math.sin(time * 2 + i)) : 90;
            int color = (alpha << 24) | (e == Effect.SNOW ? 0xFFFFFF : rgb);
            switch (e) {
                case PETALS, LEAVES -> {
                    round(c, px, py, size + 2, size, 2, color);
                    round(c, px + 2, py + size - 1, size + 1, size, 2, color);
                }
                case STARS -> {
                    c.fill(px - 1, py, px + 2, py + 1, color);
                    c.fill(px, py - 1, px + 1, py + 2, color);
                }
                default -> round(c, px, py, size, size, size / 2, color);
            }
        }
        c.disableScissor();
    }

    /** Gładki zaokrąglony prostokąt, rysowany w pikselach ekranu. */
    public static void round(DrawContext c, float fx, float fy, float fw, float fh, int r, int color) {
        int s = (int) MinecraftClient.getInstance().getWindow().getScaleFactor();
        c.getMatrices().push();
        c.getMatrices().scale(1f / s, 1f / s, 1);
        // ułamkowe współrzędne dają płynny ruch co do piksela ekranu
        int x = Math.round(fx * s), y = Math.round(fy * s);
        int w = Math.round(fw * s), h = Math.round(fh * s);
        r = Math.min(r * s, Math.min(w, h) / 2);
        c.fill(x, y + r, x + w, y + h - r, color);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            double exact = r - Math.sqrt(r * r - dy * dy);
            int inset = (int) Math.ceil(exact);
            // częściowo pokryty piksel na krawędzi (wygładzanie)
            int edge = ((int) ((color >>> 24) * (inset - exact)) << 24) | (color & 0xFFFFFF);
            for (int row : new int[]{y + i, y + h - i - 1}) {
                c.fill(x + inset, row, x + w - inset, row + 1, color);
                if (inset > 0 && (edge >>> 24) > 3) {
                    c.fill(x + inset - 1, row, x + inset, row + 1, edge);
                    c.fill(x + w - inset, row, x + w - inset + 1, row + 1, edge);
                }
            }
        }
        c.getMatrices().pop();
    }

    /** Pigułka z poziomym gradientem, rysowana kolumnami w pikselach ekranu. */
    public static void pill(DrawContext c, int x, int y, int w, int h, int from, int to) {
        int s = (int) MinecraftClient.getInstance().getWindow().getScaleFactor();
        c.getMatrices().push();
        c.getMatrices().scale(1f / s, 1f / s, 1);
        int pw = w * s, ph = h * s;
        double r = ph / 2.0;
        for (int i = 0; i < pw; i++) {
            double edge = Math.min(i + 0.5, pw - i - 0.5);
            int inset = edge >= r ? 0 : (int) Math.round(r - Math.sqrt(r * r - (r - edge) * (r - edge)));
            int color = 0;
            for (int shift = 0; shift < 32; shift += 8) {
                int a = from >>> shift & 255, b = to >>> shift & 255;
                color |= (a + (b - a) * i / (pw - 1)) << shift;
            }
            c.fill(x * s + i, y * s + inset, x * s + i + 1, y * s + ph - inset, color);
        }
        c.getMatrices().pop();
    }

    /** Gwiazdka w logo: pięcioramienna, z wygładzonymi bokami. */
    public static void star(DrawContext c, int x, int y, int size, int color) {
        int s = (int) MinecraftClient.getInstance().getWindow().getScaleFactor();
        c.getMatrices().push();
        c.getMatrices().scale(1f / s, 1f / s, 1);
        int d = size * s;
        double outer = d / 2.0, inner = outer * 0.45, cx = d / 2.0, cy = d * 0.55;
        double[] vx = new double[10], vy = new double[10];
        for (int i = 0; i < 10; i++) {
            double angle = -Math.PI / 2 + i * Math.PI / 5;
            double r = i % 2 == 0 ? outer : inner;
            vx[i] = cx + Math.cos(angle) * r;
            vy[i] = cy + Math.sin(angle) * r;
        }
        double[] cross = new double[10];
        for (int py = 0; py < d; py++) {
            double sample = py + 0.5;
            int n = 0;
            for (int i = 0, j = 9; i < 10; j = i++) {
                if ((vy[i] > sample) != (vy[j] > sample)) {
                    cross[n++] = vx[i] + (sample - vy[i]) / (vy[j] - vy[i]) * (vx[j] - vx[i]);
                }
            }
            java.util.Arrays.sort(cross, 0, n);
            int row = y * s + py;
            for (int k = 0; k + 1 < n; k += 2) {
                double from = cross[k], to = cross[k + 1];
                int left = (int) Math.ceil(from), right = (int) Math.floor(to);
                if (right < left) continue;
                c.fill(x * s + left, row, x * s + right, row + 1, color);
                // częściowo pokryte piksele na krawędziach
                int alpha = color >>> 24, rgb = color & 0xFFFFFF;
                int la = (int) (alpha * (left - from)), ra = (int) (alpha * (to - right));
                if (la > 3) c.fill(x * s + left - 1, row, x * s + left, row + 1, (la << 24) | rgb);
                if (ra > 3) c.fill(x * s + right, row, x * s + right + 1, row + 1, (ra << 24) | rgb);
            }
        }
        c.getMatrices().pop();
    }

    public static void icon(DrawContext c, String name, int x, int y, int size, int color) {
        int s = (int) MinecraftClient.getInstance().getWindow().getScaleFactor();
        Identifier id = Identifier.of("nebulaclient", "textures/icon/" + name + ".png");
        int px = size * s;
        c.getMatrices().push();
        c.getMatrices().scale(1f / s, 1f / s, 1);
        c.drawTexture(RenderLayer::getGuiTextured, id, x * s, y * s, 0, 0, px, px, px, px, color);
        c.getMatrices().pop();
    }

    private static Text styled(String s) {
        int scale = (int) MinecraftClient.getInstance().getWindow().getScaleFactor();
        Identifier font = Identifier.of("nebulaclient", "ui" + Math.max(1, Math.min(6, scale)));
        return Text.literal(s).styled(style -> style.withFont(font));
    }

    public static void text(DrawContext c, String s, int x, int y, int color) {
        c.drawText(MinecraftClient.getInstance().textRenderer, styled(s), x, y, color, false);
    }

    public static int width(String s) {
        return MinecraftClient.getInstance().textRenderer.getWidth(styled(s));
    }

    public static String trim(String s, int max) {
        while (!s.isEmpty() && width(s) > max) s = s.substring(0, s.length() - 1);
        return s;
    }
}
