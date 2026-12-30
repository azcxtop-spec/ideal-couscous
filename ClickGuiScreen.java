package dev.nebula.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import net.minecraft.util.math.RotationAxis;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;

public class ClickGuiScreen extends Screen {
    /** Klikalny prostokąt, budowany od nowa przy każdym renderze. */
    private record Hit(int x, int y, int w, int h, BiConsumer<Double, Integer> action, Setting slider) {
        boolean has(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private final List<Hit> hits = new ArrayList<>();
    private Module.Category category = Module.Category.COMBAT;
    private String search = "";
    /** 0 = moduły, 1 = motywy, 2 = bindy, 3 = znajomi, 4 = configi. */
    private int page;
    /** Config czekający na drugie kliknięcie „Delete”. */
    private String confirmDelete;
    private long listStart = System.nanoTime();
    private boolean swallowChar;
    private Module binding;
    private Hit dragging;
    private int scroll, maxScroll;
    /** 0 = wszystkie, 1 = włączone, 2 = wyłączone. */
    private int filter;

    /** Wartości animacji; klucz to (obiekt, nazwa). */
    private record Key(Object owner, String what) {}
    private final Map<Key, Float> anims = new HashMap<>();
    private long lastFrame = System.nanoTime();
    private float dt;
    private Setting openList;
    private String tooltip;
    private int tooltipX, tooltipY, mouseX, mouseY;

    /** Płynnie dochodzi do celu, niezależnie od FPS. */
    private float anim(Object owner, String what, float target, float start, float speed) {
        Key k = new Key(owner, what);
        float v = anims.getOrDefault(k, start);
        v += (target - v) * (float) (1 - Math.exp(-dt * speed));
        if (Math.abs(target - v) < 0.002f) v = target;
        anims.put(k, v);
        return v;
    }

    private float anim(Object owner, String what, float target) {
        return anim(owner, what, target, target, 16);
    }

    private static int mix(int a, int b, float t) {
        int out = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int x = a >>> shift & 255, y = b >>> shift & 255;
            out |= Math.round(x + (y - x) * t) << shift;
        }
        return out;
    }

    /** Przezroczystość; minimum 4, bo tekst z alfą 0 gra rysuje jako pełny. */
    private static int fade(int color, float t) {
        return Math.max(4, Math.round((color >>> 24) * t)) << 24 | color & 0xFFFFFF;
    }

    private boolean over(int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    public ClickGuiScreen() { super(Text.literal("Nebula Client")); }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        renderMenu(c, mouseX, mouseY, delta);
        if (tooltip != null) {
            int tw = Draw.width(tooltip) + 12;
            int tx = Math.max(4, Math.min(width - tw - 4, tooltipX - tw / 2));
            Draw.round(c, tx - 1, tooltipY - 1, tw + 2, 18, 5, Draw.LINE);
            Draw.round(c, tx, tooltipY, tw, 16, 4, Draw.BG | 0xFF000000);
            Draw.text(c, tooltip, tx + 6, tooltipY + 4, Draw.TEXT);
        }
    }

    private void renderMenu(DrawContext c, int mouseX, int mouseY, float delta) {
        hits.clear();
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        long now = System.nanoTime();
        dt = Math.min(0.05f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        tooltip = null;
        float open = anim(this, "open", 1, 0, 12);
        renderBackground(c, mouseX, mouseY, delta); // rozmyty świat za oknem
        int total = Math.min(520, width - 12), h = Math.min(328, height - 12);
        int x = (width - total) / 2, y = (height - h) / 2 + Math.round((1 - open) * 18);
        int side = 128, gap = 10;
        int mx0 = x + side + gap, mw = total - side - gap;
        Draw.round(c, x, y, side, h, 9, Draw.BG);
        Draw.round(c, mx0, y, mw, h, 9, Draw.BG);
        sidePanel(c, x, y, side, h);

        // nagłówek panelu z modułami
        int left = mx0 + 10, right = mx0 + mw - 10;
        boolean searching = !search.isEmpty();
        boolean themeView = page == 1 && !searching;
        boolean friendView = page == 3 && !searching;
        boolean configView = page == 4 && !searching;
        String title = searching ? "Search results"
                : page == 1 ? "Themes" : page == 2 ? "Keybinds" : page == 3 ? "Friends" : page == 4 ? "Configs" : nice(category);
        Draw.text(c, title, left, y + 12, Draw.TEXT);
        int enabled = 0, count = 0;
        for (Module m : Modules.ALL) {
            if (!matches(m)) continue;
            count++;
            if (m.enabled) enabled++;
        }
        String subtitle = themeView ? Draw.THEMES.length + " themes"
                : friendView ? Tracers.FRIENDS.size() + " friends"
                : configView ? Config.list().size() + " saved" : enabled + " of " + count + " enabled";
        Draw.text(c, subtitle, left, y + 25, Draw.DIM);
        if (!themeView && !friendView && !configView) filterBar(c, right - 126, y + 13, 126);

        int top = y + 45, bottom = y + h - 8;
        maxScroll = 0;
        if (themeView) {
            int tileW = (right - left - 6) / 2;
            for (int t = 0; t < Draw.THEMES.length; t++) {
                Draw.Theme th = Draw.THEMES[t];
                int tx = left + (t % 2) * (tileW + 6), ty = top + 2 + (t / 2) * 46, index = t;
                if (t == Draw.theme) Draw.round(c, tx - 1, ty - 1, tileW + 2, 44, 8, th.accent());
                Draw.round(c, tx, ty, tileW, 42, 7, th.bg() | 0xFF000000);
                Draw.effect(c, th, tx + 3, ty + 3, tileW - 6, 36, 8);
                Draw.text(c, th.name(), tx + 9, ty + 8, Draw.TEXT);
                Draw.round(c, tx + 9, ty + 27, tileW - 18, 7, 3, th.field());
                Draw.round(c, tx + 9, ty + 27, (tileW - 18) * 2 / 3, 7, 3, th.accent());
                hit(tx, ty, tileW, 42, top, bottom, (mx, button) -> Draw.setTheme(index), null);
            }
            return;
        }

        if (configView) {
            configs(c, left, right, top, bottom);
            return;
        }
        if (friendView) {
            friends(c, left, right, top, bottom);
            return;
        }

        // lista modułów w jednej kolumnie
        float smooth = anim(this, "scroll", scroll);
        float enter = anim(this, "enter", 1, 0, 11);
        int base = top - Math.round(smooth) + Math.round((1 - enter) * 14);
        int cy = base, shown = 0;
        c.enableScissor(left, top, right, bottom);
        for (Module m : Modules.ALL) {
            if (!matches(m) || (filter == 1 && !m.enabled) || (filter == 2 && m.enabled)) continue;
            // kolejne wiersze wjeżdżają z lekkim opóźnieniem
            float p = Math.max(0, Math.min(1, (System.nanoTime() - listStart) / 1e9f * 5 - shown * 0.25f));
            int slide = Math.round((1 - p) * (1 - p) * (1 - p) * 40);
            cy += card(c, m, left + slide, cy, right - left - slide, top, bottom) + 4;
            shown++;
        }
        if (shown == 0) centered(c, "Nothing here", (left + right) / 2, top + 30, Draw.DIM);
        c.disableScissor();
        maxScroll = Math.max(0, cy - base - (bottom - top));
        scroll = Math.min(scroll, maxScroll);
    }

    private boolean matches(Module m) {
        if (!search.isEmpty()) return m.name.toLowerCase(Locale.ROOT).contains(search.toLowerCase(Locale.ROOT));
        return page == 2 ? m.key >= 0 : m.category == category;
    }

    private void sidePanel(DrawContext c, int x, int y, int side, int h) {
        // kropki jak w oknie systemowym; czerwona zamyka menu
        int[] dots = {0xFFFF5F57, 0xFFFEBC2E, 0xFF28C840};
        for (int i = 0; i < 3; i++) Draw.round(c, x + 10 + i * 10, y + 11, 7, 7, 3, dots[i]);
        hits.add(new Hit(x + 9, y + 10, 9, 9, (mx, b) -> close(), null));
        Draw.text(c, "Nebula", x + 46, y + 11, Draw.TEXT);
        iconButton(c, "folder", "Configs", page == 4, x + side - 36, y + 8, () -> open(4));
        iconButton(c, "edit", "Edit HUD", false, x + side - 20, y + 8, () -> client.setScreen(new HudEditorScreen()));

        Draw.round(c, x + 8, y + 27, side - 16, 18, 5, Draw.CARD_OFF);
        Draw.icon(c, "search", x + 14, y + 32, 8, Draw.DIM);
        String typed = search.isEmpty() ? "Search modules" : Draw.trim(search, side - 46) + "_";
        Draw.text(c, typed, x + 26, y + 32, search.isEmpty() ? Draw.DIM : Draw.TEXT);

        int sy = y + 51;
        int others = sy + Module.Category.values().length * 17 + 14;
        // jedno podświetlenie, które płynnie przesuwa się między pozycjami
        int selected = page == 0 ? sy + category.ordinal() * 17
                : others + (page == 1 ? 0 : page == 2 ? 17 : 34);
        float pill = anim(this, "nav", selected - y) + y;
        if (page != 4) { // configi otwiera ikonka u góry, więc na liście nic nie świeci
            Draw.round(c, x + 8, pill, side - 16, 16, 5, Draw.CARD);
            Draw.round(c, x + 8, pill + 4, 2, 8, 1, Draw.accent());
        }
        for (Module.Category cat : Module.Category.values()) {
            int count = (int) Modules.ALL.stream().filter(m -> m.category == cat).count();
            sidebar(c, x + 8, sy, side - 16, cat.name().toLowerCase(Locale.ROOT), nice(cat),
                    String.valueOf(count), page == 0 && cat == category, () -> {
                        category = cat;
                        open(0);
                    });
            sy += 17;
        }
        Draw.text(c, "OTHER", x + 14, sy + 3, Draw.DIM);
        sy = others;
        long binds = Modules.ALL.stream().filter(m -> m.key >= 0).count();
        sidebar(c, x + 8, sy, side - 16, "theme", "Themes", "", page == 1, () -> open(1));
        sidebar(c, x + 8, sy + 17, side - 16, "keyboard", "Keybinds", String.valueOf(binds), page == 2, () -> open(2));
        sidebar(c, x + 8, sy + 34, side - 16, "player", "Friends",
                String.valueOf(Tracers.FRIENDS.size()), page == 3, () -> open(3));

        // profil na dole
        if (client.player != null && y + h - 34 >= sy + 51) {
            Draw.round(c, x + 8, y + h - 34, side - 16, 26, 6, Draw.CARD_OFF);
            PlayerSkinDrawer.draw(c, client.player.getSkinTextures(), x + 13, y + h - 30, 18);
            Draw.text(c, Draw.trim(client.player.getName().getString(), side - 50), x + 36, y + h - 30, Draw.TEXT);
            Draw.round(c, x + 36, y + h - 18, 5, 5, 2, 0xFF28C840);
            Draw.text(c, "Online", x + 44, y + h - 20, Draw.DIM);
        }
    }

    private void filterBar(DrawContext c, int x, int y, int w) {
        String[] labels = {"All", "Enabled", "Disabled"};
        float cell = w / 3f, pos = anim(this, "filter", filter);
        Draw.round(c, x, y, w, 17, 6, Draw.CARD_OFF);
        Draw.round(c, x + pos * cell + 1, y + 1, cell - 2, 15, 5, Draw.FIELD);
        for (int i = 0; i < 3; i++) {
            int index = i;
            centered(c, labels[i], x + Math.round((i + 0.5f) * cell), y + 4, i == filter ? Draw.TEXT : Draw.DIM);
            hits.add(new Hit(x + Math.round(i * cell), y, Math.round(cell), 17, (mx, b) -> {
                filter = index;
                scroll = 0;
                openList = null;
                listStart = System.nanoTime();
            }, null));
        }
    }

    private void open(int next) {
        page = next;
        confirmDelete = null;
        resetList();
        scroll = 0;
        search = "";
    }

    private void iconButton(DrawContext c, String icon, String hint, boolean active, int x, int y, Runnable run) {
        float hover = anim(x, "hover", over(x, y, 14, 14) ? 1 : 0);
        Draw.round(c, x, y, 14, 14, 4, mix(Draw.CARD_OFF, Draw.CARD, active ? 1 : hover));
        Draw.icon(c, icon, x + 3, y + 3, 8, active ? Draw.accent() : mix(Draw.DIM, Draw.TEXT, hover));
        if (over(x, y, 14, 14)) {
            tooltip = hint;
            tooltipX = x + 7;
            tooltipY = y + 18;
        }
        hits.add(new Hit(x, y, 14, 14, (mx, b) -> run.run(), null));
    }

    private void friends(DrawContext c, int left, int right, int top, int bottom) {
        float smooth = anim(this, "scroll", scroll);
        int base = top - Math.round(smooth), cy = base;
        c.enableScissor(left, top, right, bottom);
        for (String name : List.copyOf(Tracers.FRIENDS)) {
            Draw.round(c, left, cy, right - left, 24, 6, Draw.CARD_OFF);
            Draw.text(c, name, left + 8, cy + 8, Draw.TEXT);
            int bx = right - 54;
            boolean hover = over(bx, cy + 4, 48, 16);
            Draw.round(c, bx, cy + 4, 48, 16, 5, hover ? fade(Draw.accent(), 0.45f) : Draw.FIELD);
            centered(c, "Remove", bx + 24, cy + 8, Draw.TEXT);
            hit(bx, cy + 4, 48, 16, top, bottom, (mx, b) -> Tracers.FRIENDS.remove(name), null);
            cy += 28;
        }
        if (Tracers.FRIENDS.isEmpty()) {
            centered(c, "Enable Tracers and middle-click a player", (left + right) / 2, top + 30, Draw.DIM);
        }
        c.disableScissor();
        maxScroll = Math.max(0, cy - base - (bottom - top));
        scroll = Math.min(scroll, maxScroll);
    }

    private void configs(DrawContext c, int left, int right, int top, int bottom) {
        float smooth = anim(this, "scroll", scroll);
        int base = top - Math.round(smooth), cy = base;
        c.enableScissor(left, top, right, bottom);
        int half = (right - left - 6) / 2;
        button(c, "+ New config", left, cy, half, top, bottom, Config::create);
        button(c, "Open folder", left + half + 6, cy, half, top, bottom, () -> {
            Config.createDir();
            Util.getOperatingSystem().open(Config.DIR.toFile());
        });
        cy += 24;
        List<String> names = Config.list();
        for (String name : names) {
            Draw.round(c, left, cy, right - left, 24, 6, Draw.CARD_OFF);
            Draw.icon(c, "folder", left + 8, cy + 7, 10, Draw.accent());
            Draw.text(c, Draw.trim(name, right - left - 180), left + 24, cy + 8, Draw.TEXT);
            button(c, "Load", right - 148, cy + 3, 44, top, bottom, () -> Config.loadProfile(name));
            button(c, "Save", right - 100, cy + 3, 44, top, bottom, () -> Config.saveProfile(name));
            boolean sure = name.equals(confirmDelete);
            button(c, sure ? "Sure?" : "Delete", right - 52, cy + 3, 48, top, bottom, () -> {
                if (sure) Config.delete(name);
                confirmDelete = sure ? null : name;
            });
            cy += 28;
        }
        if (names.isEmpty()) centered(c, "No saved configs yet", (left + right) / 2, cy + 12, Draw.DIM);
        c.disableScissor();
        maxScroll = Math.max(0, cy - base - (bottom - top));
        scroll = Math.min(scroll, maxScroll);
    }

    private void button(DrawContext c, String label, int x, int y, int w, int top, int bottom, Runnable run) {
        boolean hover = over(x, y, w, 18) && mouseY >= top && mouseY < bottom;
        Draw.round(c, x, y, w, 18, 5, hover ? fade(Draw.accent(), 0.45f) : Draw.FIELD);
        centered(c, label, x + w / 2, y + 5, Draw.TEXT);
        hit(x, y, w, 18, top, bottom, (mx, b) -> run.run(), null);
    }

    private void resetList() {
        listStart = System.nanoTime();
        openList = null;
        anims.keySet().removeIf(k -> k.what().equals("enter") || k.what().equals("scroll"));
    }

    private static String nice(Module.Category cat) {
        return cat == Module.Category.HUD ? "HUD" : cat.name().charAt(0) + cat.name().substring(1).toLowerCase(Locale.ROOT);
    }

    private void centered(DrawContext c, String s, int cx, int y, int color) {
        Draw.text(c, s, cx - Draw.width(s) / 2, y, color);
    }

    private void sidebar(DrawContext c, int x, int y, int w, String icon, String label, String badge,
                         boolean active, Runnable run) {
        float a = anim(label, "active", active ? 1 : 0);
        float hover = anim(label, "hover", over(x, y, w, 16) ? 1 : 0);
        if (hover > 0.02f && !active) Draw.round(c, x, y, w, 16, 5, fade(Draw.CARD, hover * 0.5f));
        int shift = Math.round(2 * Math.max(a, hover));
        Draw.icon(c, icon, x + 6 + shift, y + 3, 10, mix(Draw.DIM, Draw.accent(), a));
        Draw.text(c, label, x + 22 + shift, y + 4, mix(Draw.DIM, Draw.TEXT, a));
        if (!badge.isEmpty()) Draw.text(c, badge, x + w - 7 - Draw.width(badge), y + 4, Draw.DIM);
        hits.add(new Hit(x, y, w, 16, (mx, b) -> run.run(), null));
    }

    private void hit(int x, int y, int w, int h, int top, int bottom, BiConsumer<Double, Integer> a, Setting slider) {
        // przycinamy obszar kliknięcia do widocznej części listy
        int y1 = Math.max(y, top), y2 = Math.min(y + h, bottom);
        if (y2 > y1) hits.add(new Hit(x, y1, w, y2 - y1, a, slider));
    }

    private static final int HEADER = 34;

    private int card(DrawContext c, Module m, int x, int y, int w, int top, int bottom) {
        float exp = anim(m, "expand", m.expanded ? 1 : 0, m.expanded ? 1 : 0, 14);
        float on = anim(m, "on", m.enabled ? 1 : 0);
        int body = bodyHeight(m);
        int h = HEADER + Math.round(body * exp);
        if (y + h <= top || y >= bottom) return h;

        boolean inside = mouseY >= top && mouseY < bottom;
        float hover = anim(m, "hover", over(x, y, w, HEADER) && inside ? 1 : 0);
        float glow = Math.max(exp, hover);
        if (glow > 0.02f) Draw.round(c, x, y, w, h, 6, fade(Draw.CARD_OFF, glow));

        // klik w wiersz rozwija ustawienia, środkowy przycisk ustawia bind
        hit(x, y, w, HEADER, top, bottom, (mx, b) -> {
            if (b == 2 && m.category != Module.Category.HUD) binding = m;
            else if (!m.settings.isEmpty()) toggleExpand(m);
        }, null);

        int tx = x + w - 33;
        if (on > 0.02f) Draw.round(c, tx - 2, y + 8, 29, 18, 9, fade(Draw.accent(), 0.22f * on));
        Draw.pill(c, tx, y + 10, 25, 14, mix(Draw.FIELD, Draw.accent(), on),
                mix(Draw.FIELD, mix(Draw.accent(), 0xFFFFFFFF, 0.35f), on));
        float stretch = 16 * on * (1 - on); // najszersza w połowie drogi
        Draw.round(c, tx + 2 + (11 - stretch) * on, y + 12, 10 + stretch, 10, 5, mix(Draw.DIM, Draw.TEXT, on));
        hit(tx, y + 8, 25, 18, top, bottom, (mx, b) -> m.enabled = !m.enabled, null);

        int ax = tx - 17;
        if (!m.settings.isEmpty()) chevron(c, ax, y + 12, exp, mix(Draw.DIM, Draw.TEXT, exp));

        // moduły HUD nie mają bindów
        boolean bindable = m.category != Module.Category.HUD;
        // bind: ikona klawiatury albo nazwa klawisza
        String key = binding == m ? "..." : m.key < 0 ? "" : Hud.keyName(m.key);
        int kw = key.isEmpty() ? 10 : Draw.width(key) + 8;
        int kx = bindable ? ax - 6 - kw : ax;
        if (bindable) {
            if (key.isEmpty()) {
                if (hover > 0.05f) Draw.icon(c, "keyboard", kx, y + 12, 10, fade(over(kx, y + 10, kw, 14) ? Draw.TEXT : Draw.DIM, hover));
            } else {
                float pulse = binding == m ? (float) (0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 150.0)) : 0;
                Draw.round(c, kx, y + 11, kw, 13, 4, mix(Draw.FIELD, Draw.accent(), pulse));
                Draw.text(c, key, kx + 4, y + 14, Draw.TEXT);
            }
            hit(kx, y + 10, kw, 14, top, bottom, (mx, b) -> binding = m, null);
        }

        int room = kx - x - 18;
        Draw.text(c, Draw.trim(m.name, room), x + 8, y + 7, Draw.TEXT);
        String description = Draw.trim(m.description, room);
        Draw.text(c, description, x + 8, y + 20, Draw.DIM);
        // ucięty opis pokazuje się w całości po najechaniu
        if (!description.equals(m.description) && over(x + 8, y + 18, room, 12) && inside) {
            tooltip = m.description;
            tooltipX = mouseX;
            tooltipY = y + HEADER - 2;
        }

        int clipTop = Math.max(top, y + HEADER), clipBottom = Math.min(bottom, y + h);
        if (clipBottom > clipTop) {
            c.enableScissor(x, clipTop, x + w, clipBottom);
            settings(c, m, x, y + HEADER, w, clipTop, clipBottom);
            c.disableScissor();
        }
        return h;
    }

    private void toggleExpand(Module m) {
        m.expanded = !m.expanded;
        openList = null;
    }

    private void chevron(DrawContext c, int x, int y, float turn, int color) {
        c.getMatrices().push();
        c.getMatrices().translate(x + 5, y + 5, 0);
        c.getMatrices().multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180 * turn));
        c.getMatrices().translate(-x - 5, -y - 5, 0);
        Draw.icon(c, "down", x + 1, y + 1, 8, color);
        c.getMatrices().pop();
    }

    private static boolean segmented(Setting s) { return s.modes != null && s.modes.length <= 2; }

    private int rowHeight(Setting s) {
        if (segmented(s)) return 34;
        if (s.modes != null) {
            float o = anim(s, "list", openList == s ? 1 : 0, 0, 16);
            return 20 + Math.round((s.modes.length * 14 + 4) * o);
        }
        return s.isCheck() ? 20 : 27;
    }

    private int bodyHeight(Module m) {
        int h = 6;
        if (m.settings.isEmpty()) return h + 16;
        for (Setting s : m.settings) h += rowHeight(s);
        return h + 24;
    }

    private void settings(DrawContext c, Module m, int x, int y, int w, int top, int bottom) {
        c.fill(x + 9, y, x + w - 9, y + 1, Draw.LINE);
        int cy = y + 6, sx = x + 9, sw = w - 18;
        if (m.settings.isEmpty()) {
            Draw.text(c, "No settings", sx, cy + 2, Draw.DIM);
            return;
        }
        for (Setting s : m.settings) {
            if (segmented(s)) {
                Draw.text(c, s.name, sx, cy, Draw.TEXT);
                int n = s.modes.length, sel = Math.round(s.value);
                float cell = (float) sw / n, pos = anim(s, "segment", sel);
                Draw.round(c, sx, cy + 12, sw, 17, 5, Draw.FIELD);
                Draw.round(c, sx + pos * cell + 1, cy + 13, cell - 2, 15, 4, fade(Draw.accent(), 0.45f));
                for (int i = 0; i < n; i++) {
                    int index = i, from = sx + Math.round(i * cell);
                    centered(c, s.modes[i], sx + Math.round((i + 0.5f) * cell), cy + 17,
                            i == sel ? Draw.TEXT : Draw.DIM);
                    hit(from, cy + 12, Math.round(cell), 17, top, bottom, (mx, b) -> s.value = index, null);
                }
            } else if (s.modes != null) {
                Draw.text(c, s.name, sx, cy + 3, Draw.TEXT);
                int bw = Math.max(70, sw / 2), bx = x + w - 9 - bw, sel = Math.round(s.value);
                float o = anim(s, "list", openList == s ? 1 : 0, 0, 16);
                Draw.round(c, bx, cy, bw, 15, 4, Draw.FIELD);
                Draw.text(c, s.modes[sel], bx + 6, cy + 4, Draw.TEXT);
                chevron(c, bx + bw - 13, cy + 3, o, Draw.DIM);
                hit(bx, cy, bw, 15, top, bottom, (mx, b) -> openList = openList == s ? null : s, null);
                int listH = Math.round((s.modes.length * 14 + 2) * o);
                int listTop = Math.max(top, cy + 17), listBottom = Math.min(bottom, cy + 17 + listH);
                if (listBottom > listTop) {
                    c.enableScissor(bx, listTop, bx + bw, listBottom);
                    Draw.round(c, bx, cy + 17, bw, listH, 4, Draw.FIELD);
                    for (int i = 0; i < s.modes.length; i++) {
                        int index = i, iy = cy + 18 + i * 14;
                        if (over(bx, iy, bw, 14)) Draw.round(c, bx + 2, iy, bw - 4, 14, 3, Draw.LINE);
                        Draw.text(c, s.modes[i], bx + 6, iy + 3, i == sel ? Draw.accent() : Draw.TEXT);
                        hit(bx, iy, bw, 14, listTop, listBottom, (mx, b) -> {
                            s.value = index;
                            openList = null;
                        }, null);
                    }
                    c.disableScissor();
                }
            } else if (s.isCheck()) {
                Draw.text(c, s.name, sx, cy + 3, Draw.TEXT);
                float t = anim(s, "check", s.on() ? 1 : 0);
                int bx = x + w - 22;
                Draw.round(c, bx, cy + 1, 13, 13, 4, mix(Draw.FIELD, Draw.accent(), t));
                if (t > 0.05f) Draw.icon(c, "check", bx + 2, cy + 3, 9, fade(Draw.TEXT, t));
                hit(sx, cy, sw, 16, top, bottom, (mx, b) -> s.value = s.on() ? 0 : 1, null);
            } else {
                Draw.text(c, s.name, sx, cy, Draw.TEXT);
                String v = String.format(Locale.ROOT, "%." + s.decimals + "f", s.value) + s.unit;
                Draw.text(c, v, x + w - 9 - Draw.width(v), cy, Draw.accent());
                float t = anim(s, "slider", (s.value - s.min) / (s.max - s.min),
                        (s.value - s.min) / (s.max - s.min), 22);
                float fill = sw * t;
                Draw.round(c, sx, cy + 15, sw, 3, 1, Draw.FIELD);
                Draw.round(c, sx, cy + 15, fill, 3, 1, Draw.accent());
                boolean active = (dragging != null && dragging.slider == s) || over(sx, cy + 11, sw, 11);
                float grow = anim(s, "knob", active ? 1 : 0);
                float size = 8 + 2 * grow;
                Draw.round(c, sx + fill - size / 2, cy + 16.5f - size / 2, size, size, 5, Draw.TEXT);
                hit(sx, cy + 11, sw, 11, top, bottom, (mx, b) -> {
                    float p = (float) Math.max(0, Math.min(1, (mx - sx) / sw));
                    s.value = s.min + p * (s.max - s.min);
                }, s);
            }
            cy += rowHeight(s);
        }
        float hover = anim(m, "reset", over(sx, cy + 2, sw, 17) ? 1 : 0);
        Draw.round(c, sx, cy + 2, sw, 17, 5, mix(Draw.FIELD, fade(Draw.accent(), 0.45f), hover));
        centered(c, "\u21BA Reset settings", x + w / 2, cy + 6, Draw.TEXT);
        hit(sx, cy + 2, sw, 17, top, bottom, (mx, b) -> {
            for (Setting s : m.settings) s.value = s.def;
            openList = null;
        }, null);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            if (hit.has(mx, my)) {
                if (hit.slider != null) dragging = hit;
                hit.action.accept(mx, button);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging == null) return false;
        dragging.action.accept(mx, button);
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = null;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        scroll = Math.max(0, Math.min(maxScroll, scroll - (int) (vertical * 20)));
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (binding != null) {
            // ESC lub Delete usuwa bind
            binding.key = keyCode == InputUtil.GLFW_KEY_ESCAPE || keyCode == InputUtil.GLFW_KEY_DELETE
                    ? -1 : keyCode;
            binding = null;
            swallowChar = true; // litera bindu nie trafia do szukajki
            return true;
        }
        if (keyCode == InputUtil.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
            search = search.substring(0, search.length() - 1);
            openList = null;
            scroll = 0;
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        swallowChar = false;
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (!swallowChar && binding == null && search.length() < 20) {
            search += chr;
            scroll = 0;
        }
        return true;
    }

    @Override
    public void removed() { Config.save(); }

    @Override
    public boolean shouldPause() { return false; }
}
