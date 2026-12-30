package dev.nebula.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/** Font rysowany biblioteką Java2D: atlas glifów w rozdzielczości ekranu, osobny dla każdej skali GUI. */
final class Fonts {
    private static final String CHARS;
    static {
        StringBuilder s = new StringBuilder();
        for (char c = 32; c < 127; c++) s.append(c);
        CHARS = s.append("ąćęłńóśźżĄĆĘŁŃÓŚŹŻ°∞↺…·").toString();
    }
    private static final int COLUMNS = 16, PAD = 2;

    private record Atlas(Identifier id, int width, int height, int cellW, int cellH, float[] advance) {}

    private static final Map<Integer, Atlas> ATLASES = new HashMap<>();
    private static Font base;
    private static boolean broken;

    private static int scale() {
        return Math.max(1, Math.min(8, (int) MinecraftClient.getInstance().getWindow().getScaleFactor()));
    }

    /** null, gdy tekst ma znak spoza atlasu albo font się nie wczytał: wtedy rysuje gra. */
    private static Atlas atlas(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (CHARS.indexOf(s.charAt(i)) < 0) return null;
        }
        if (broken) return null;
        try {
            return ATLASES.computeIfAbsent(scale(), Fonts::build);
        } catch (Exception e) {
            broken = true;
            NebulaClient.LOG.warn("Nie wczytano fontu", e);
            return null;
        }
    }

    private static Atlas build(int scale) {
        try {
            if (base == null) {
                try (InputStream in = Fonts.class.getResourceAsStream("/assets/nebulaclient/font/inter.ttf")) {
                    base = Font.createFont(Font.TRUETYPE_FONT, in);
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        Font font = base.deriveFont(9f * scale);
        int cellW = 12 * scale + PAD * 2, cellH = 12 * scale + PAD * 2;
        int rows = (CHARS.length() + COLUMNS - 1) / COLUMNS;
        BufferedImage image = new BufferedImage(COLUMNS * cellW, rows * cellH, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setFont(font);
        g.setColor(Color.WHITE);
        float[] advance = new float[CHARS.length()];
        for (int i = 0; i < CHARS.length(); i++) {
            String glyph = String.valueOf(CHARS.charAt(i));
            g.drawString(glyph, i % COLUMNS * cellW + PAD, i / COLUMNS * cellH + PAD + 9 * scale);
            advance[i] = (float) font.getStringBounds(glyph, g.getFontRenderContext()).getWidth();
        }
        g.dispose();

        NativeImage pixels = new NativeImage(image.getWidth(), image.getHeight(), true);
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                // sam kanał alfa, kolor nadaje się dopiero przy rysowaniu
                pixels.setColorArgb(x, y, image.getRGB(x, y) | 0x00FFFFFF);
            }
        }
        Identifier id = Identifier.of("nebulaclient", "font_atlas_" + scale);
        MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(pixels));
        return new Atlas(id, image.getWidth(), image.getHeight(), cellW, cellH, advance);
    }

    /** Szerokość w jednostkach GUI albo -1, gdy tego tekstu nie obsługujemy. */
    static int width(String s) {
        Atlas a = atlas(s);
        if (a == null) return -1;
        float total = 0;
        for (int i = 0; i < s.length(); i++) total += a.advance[CHARS.indexOf(s.charAt(i))];
        return (int) Math.ceil(total / scale());
    }

    static boolean draw(DrawContext c, String s, int x, int y, int color) {
        Atlas a = atlas(s);
        if (a == null) return false;
        int scale = scale();
        c.getMatrices().push();
        c.getMatrices().scale(1f / scale, 1f / scale, 1);
        float pen = x * scale;
        for (int i = 0; i < s.length(); i++) {
            int index = CHARS.indexOf(s.charAt(i));
            if (s.charAt(i) != ' ') {
                // linia bazowa 7 jednostek pod y, tak jak w foncie gry
                c.drawTexture(RenderLayer::getGuiTextured, a.id, Math.round(pen) - PAD, (y - 2) * scale - PAD,
                        index % COLUMNS * a.cellW, index / COLUMNS * a.cellH, a.cellW, a.cellH,
                        a.width, a.height, color);
            }
            pen += a.advance[index];
        }
        c.getMatrices().pop();
        return true;
    }
}
