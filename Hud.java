package dev.nebula.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.ItemStack;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class Hud {
    public static class Box {
        public final Module module;
        public int x, y, w = 60, h = 18;

        Box(Module module, int x, int y) {
            this.module = module;
            this.x = x;
            this.y = y;
        }
    }

    public static final List<Box> BOXES = List.of(
            new Box(Modules.WATERMARK, 6, 6),
            new Box(Modules.EFFECTS, 6, 32),
            new Box(Modules.COOLDOWNS, 130, 32),
            new Box(Modules.COORDS, 6, 100),
            new Box(Modules.BINDS, 6, 126),
            new Box(Modules.TARGET, 160, 150),
            new Box(Modules.KEYSTROKES, 6, 180),
            new Box(Modules.ARMOR, 300, 200),
            new Box(Modules.INVENTORY, 400, 200));

    private static final List<Long> LEFT = new ArrayList<>(), RIGHT = new ArrayList<>();
    private static boolean leftDown, rightDown;

    /** Liczone co klatkę, żeby nie gubić szybkich kliknięć. */
    private static void clicks(MinecraftClient mc) {
        long now = System.currentTimeMillis();
        boolean l = mc.options.attackKey.isPressed(), r = mc.options.useKey.isPressed();
        if (l && !leftDown) LEFT.add(now);
        if (r && !rightDown) RIGHT.add(now);
        leftDown = l;
        rightDown = r;
        LEFT.removeIf(t -> now - t > 1000);
        RIGHT.removeIf(t -> now - t > 1000);
    }

    private static double lastX, lastZ, speed;

    static void tick(MinecraftClient mc) {
        if (mc.player == null) return;
        double x = mc.player.getX(), z = mc.player.getZ();
        speed = Math.hypot(x - lastX, z - lastZ) * 20;
        lastX = x;
        lastZ = z;
    }

    static void render(DrawContext c, RenderTickCounter counter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden || mc.getDebugHud().shouldShowDebugHud()
                || mc.currentScreen instanceof HudEditorScreen) return;
        clicks(mc);
        Esp.render(c, mc, counter.getTickDelta(false));
        Tracers.render(c, mc, counter.getTickDelta(false));
        draw(c, counter.getTickDelta(false), false);
    }

    /** preview = true w edytorze HUD: rysuje też puste panele. */
    static void draw(DrawContext c, float tickDelta, boolean preview) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        for (Box b : BOXES) {
            if (!b.module.enabled) continue;
            b.x = Math.max(0, Math.min(b.x, c.getScaledWindowWidth() - b.w));
            b.y = Math.max(0, Math.min(b.y, c.getScaledWindowHeight() - b.h));
            if (b.module == Modules.WATERMARK) watermark(c, mc, b);
            else if (b.module == Modules.EFFECTS) effects(c, mc, b);
            else if (b.module == Modules.COOLDOWNS) cooldowns(c, mc, b, tickDelta);
            else if (b.module == Modules.COORDS) coords(c, mc, b);
            else if (b.module == Modules.BINDS) binds(c, b);
            else if (b.module == Modules.TARGET) target(c, mc, b, preview);
            else if (b.module == Modules.KEYSTROKES) keystrokes(c, mc, b);
            else if (b.module == Modules.ARMOR) armor(c, mc, b, preview);
            else inventory(c, mc, b);
        }
        if (Modules.LIST.enabled) moduleList(c);
    }

    /** Ciemny, płaski panel. */
    private static void frame(DrawContext c, int x, int y, int w, int h) {
        Draw.round(c, x, y, w, h, 4, Draw.BG);
    }

    private static void watermark(DrawContext c, MinecraftClient mc, Box b) {
        String server = mc.getCurrentServerEntry() != null ? mc.getCurrentServerEntry().address : "singleplayer";
        PlayerListEntry entry = mc.getNetworkHandler() == null ? null
                : mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        String ping = (entry == null ? 0 : entry.getLatency()) + "ms";
        String clock = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        int x = b.x;
        Draw.round(c, x, b.y, 14, 15, 4, Draw.BG);
        Draw.text(c, "N", x + 7 - Draw.width("N") / 2, b.y + 4, Draw.accent());
        x += 16;
        x = pill(c, "fps", mc.getCurrentFps() + "fps", x, b.y);
        x = pill(c, "player", mc.getSession().getUsername(), x, b.y);
        x = pill(c, "render", server, x, b.y);
        x = pill(c, "fps", ping, x, b.y);
        int second = pill(c, "movement", String.format(Locale.ROOT, "%.1f b/s", speed), b.x, b.y + 17);
        second = pill(c, "clock", clock, second, b.y + 17);
        b.w = Math.max(x, second) - b.x - 2;
        b.h = 32;
    }

    /** Pigułka z ikoną; zwraca x dla następnej. */
    private static int pill(DrawContext c, String icon, String s, int x, int y) {
        int w = Draw.width(s) + 19;
        frame(c, x, y, w, 15);
        Draw.icon(c, icon, x + 4, y + 3, 8, Draw.DIM);
        Draw.text(c, s, x + 15, y + 4, Draw.TEXT);
        return x + w + 2;
    }

    /** Nagłówek panelu: tytuł po lewej, ikona po prawej. */
    private static void header(DrawContext c, int x, int y, int w, String title, String icon) {
        frame(c, x, y, w, 15);
        Draw.text(c, title, x + 6, y + 4, Draw.TEXT);
        Draw.icon(c, icon, x + w - 12, y + 4, 7, Draw.DIM);
    }

    /** Panel z tytułem i wierszami {lewa, prawa}. */
    private static void panel(DrawContext c, Box b, String title, List<String[]> rows) {
        int w = 90;
        for (String[] r : rows) w = Math.max(w, Draw.width(r[0]) + Draw.width(r[1]) + 26);
        b.w = w;
        b.h = 17 + rows.size() * 13;
        header(c, b.x, b.y, w, title, "clock");
        int y = b.y + 17;
        for (String[] r : rows) {
            frame(c, b.x, y, w, 12);
            Draw.text(c, r[0], b.x + 6, y + 2, Draw.TEXT);
            Draw.text(c, r[1], b.x + w - 6 - Draw.width(r[1]), y + 2, Draw.DIM);
            y += 13;
        }
    }

    private static String time(int ticks) {
        int s = ticks / 20;
        return String.format("%d:%02d", s / 60, s % 60);
    }

    private static void effects(DrawContext c, MinecraftClient mc, Box b) {
        List<StatusEffectInstance> list = new ArrayList<>(mc.player.getStatusEffects());
        int w = 100;
        for (StatusEffectInstance e : list) {
            w = Math.max(w, Draw.width(e.getEffectType().value().getName().getString()) + 56);
        }
        b.w = w;
        b.h = 17 + list.size() * 13;
        header(c, b.x, b.y, w, "Effects", "star");
        int y = b.y + 17;
        for (StatusEffectInstance e : list) {
            String name = e.getEffectType().value().getName().getString();
            if (e.getAmplifier() > 0) name += " " + (e.getAmplifier() + 1);
            String left = e.isInfinite() ? "∞" : time(e.getDuration());
            frame(c, b.x, y, w, 12);
            Draw.round(c, b.x + 4, y + 3, 6, 6, 2, 0xFF000000 | e.getEffectType().value().getColor());
            Draw.text(c, name, b.x + 14, y + 2, Draw.TEXT);
            Draw.text(c, left, b.x + w - 6 - Draw.width(left), y + 2, Draw.DIM);
            y += 13;
        }
    }

    private static void cooldowns(DrawContext c, MinecraftClient mc, Box b, float tickDelta) {
        Map<String, String> found = new LinkedHashMap<>();
        for (int i = 0; i < mc.player.getInventory().size(); i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isEmpty()) continue;
            float p = mc.player.getItemCooldownManager().getCooldownProgress(stack, tickDelta);
            if (p > 0) found.put(stack.getName().getString(), Math.round(p * 100) + "%");
        }
        List<String[]> rows = new ArrayList<>();
        found.forEach((k, v) -> rows.add(new String[]{k, v}));
        panel(c, b, "Cooldowns", rows);
    }

    private static void coords(DrawContext c, MinecraftClient mc, Box b) {
        String pos = String.format(Locale.ROOT, "%d  %d  %d",
                mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ());
        String bps = String.format(Locale.ROOT, "%.1f b/s", speed);
        b.w = Draw.width("XYZ ") + Draw.width(pos) + Draw.width(bps) + 30;
        b.h = 22;
        frame(c, b.x, b.y, b.w, b.h);
        Draw.text(c, "XYZ", b.x + 8, b.y + 7, Draw.accent());
        Draw.text(c, pos, b.x + 8 + Draw.width("XYZ "), b.y + 7, Draw.TEXT);
        int bw = Draw.width(bps) + 10;
        Draw.round(c, b.x + b.w - bw - 4, b.y + 4, bw, 14, 5, Draw.CARD_OFF);
        Draw.text(c, bps, b.x + b.w - bw + 1, b.y + 7, Draw.DIM);
    }

    static String keyName(int key) {
        return InputUtil.fromKeyCode(key, 0).getLocalizedText().getString();
    }

    private static void binds(DrawContext c, Box b) {
        List<Module> list = Modules.ALL.stream().filter(m -> m.key >= 0).toList();
        int keyWidth = 13, nameWidth = 50;
        for (Module m : list) {
            keyWidth = Math.max(keyWidth, Draw.width(keyName(m.key)) + 8);
            nameWidth = Math.max(nameWidth, Draw.width(m.name) + 10);
        }
        b.w = Math.max(80, keyWidth + 2 + nameWidth);
        b.h = 17 + list.size() * 13;
        header(c, b.x, b.y, b.w, "Keybinds", "keyboard");
        int y = b.y + 17;
        for (Module m : list) {
            String key = keyName(m.key);
            frame(c, b.x, y, keyWidth, 12);
            Draw.text(c, key, b.x + (keyWidth - Draw.width(key)) / 2, y + 2, Draw.accent());
            frame(c, b.x + keyWidth + 2, y, Draw.width(m.name) + 10, 12);
            Draw.text(c, m.name, b.x + keyWidth + 7, y + 2, m.enabled ? Draw.accent() : Draw.TEXT);
            y += 13;
        }
    }

    private static LivingEntity shown;
    private static long seenAt, lastFrame;
    private static float shownHealth, trail;

    private static void target(DrawContext c, MinecraftClient mc, Box b, boolean preview) {
        long now = System.currentTimeMillis();
        LivingEntity t = mc.targetedEntity instanceof LivingEntity l && !l.isInvisible() ? l : null;
        if (t == null && preview) t = mc.player;
        if (t != null) {
            if (t != shown) shownHealth = trail = t.getHealth();
            shown = t;
            seenAt = now;
        }
        // panel zostaje chwilę po zjechaniu z celu, żeby nie migał
        if (shown == null || now - seenAt > 1200 || shown.isRemoved() || shown.isInvisible()) {
            shown = null;
            return;
        }
        float dt = Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        float health = shown.getHealth(), max = shown.getMaxHealth();
        shownHealth += (health - shownHealth) * Math.min(1, dt * 12);
        trail = Math.max(shownHealth, trail + (health - trail) * Math.min(1, dt * 3));

        b.w = 150;
        b.h = 46;
        frame(c, b.x, b.y, b.w, b.h);
        int left = b.x + 8;
        if (shown instanceof AbstractClientPlayerEntity p) {
            Draw.round(c, b.x + 6, b.y + 7, 32, 32, 6, Draw.CARD);
            PlayerSkinDrawer.draw(c, p.getSkinTextures(), b.x + 8, b.y + 9, 28);
            left = b.x + 44;
        }
        int right = b.x + b.w - 8;
        Draw.text(c, Draw.trim(shown.getName().getString(), right - left), left, b.y + 8, Draw.TEXT);
        String hp = String.format(Locale.ROOT, "%.1f / %.0f HP", health, max);
        if (shown.getAbsorptionAmount() > 0) hp += String.format(Locale.ROOT, " +%.0f", shown.getAbsorptionAmount());
        Draw.text(c, hp, left, b.y + 20, Draw.DIM);
        int w = right - left;
        float now01 = Math.max(0, Math.min(1, shownHealth / max)), old01 = Math.max(0, Math.min(1, trail / max));
        Draw.round(c, left, b.y + 34, w, 5, 2, Draw.FIELD);
        // jasny ślad pokazuje, ile życia właśnie ubyło
        if (old01 > 0) Draw.round(c, left, b.y + 34, Math.max(5, w * old01), 5, 2, 0x80FFFFFF);
        if (now01 > 0) Draw.round(c, left, b.y + 34, Math.max(5, w * now01), 5, 2, Draw.accent());
    }

    private static void key(DrawContext c, String label, boolean down, int x, int y, int w) {
        Draw.round(c, x, y, w, 20, 6, Draw.BG);
        Draw.round(c, x + 1, y + 1, w - 2, 18, 5, down ? Draw.accent() : Draw.CARD_OFF);
        Draw.text(c, label, x + (w - Draw.width(label)) / 2, y + 6, Draw.TEXT);
    }

    private static void keystrokes(DrawContext c, MinecraftClient mc, Box b) {
        b.w = 64;
        b.h = 64;
        key(c, "W", mc.options.forwardKey.isPressed(), b.x + 22, b.y, 20);
        key(c, "A", mc.options.leftKey.isPressed(), b.x, b.y + 22, 20);
        key(c, "S", mc.options.backKey.isPressed(), b.x + 22, b.y + 22, 20);
        key(c, "D", mc.options.rightKey.isPressed(), b.x + 44, b.y + 22, 20);
        key(c, LEFT.size() + " L", leftDown, b.x, b.y + 44, 31);
        key(c, RIGHT.size() + " R", rightDown, b.x + 33, b.y + 44, 31);
    }

    private static void armor(DrawContext c, MinecraftClient mc, Box b, boolean preview) {
        List<ItemStack> items = new ArrayList<>();
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack s = mc.player.getEquippedStack(slot);
            if (!s.isEmpty()) items.add(s);
        }
        if (items.isEmpty() && !preview) return;
        b.w = 64;
        b.h = 17 + items.size() * 19;
        header(c, b.x, b.y, b.w, "Armor", "player");
        int y = b.y + 17;
        for (ItemStack s : items) {
            int percent = s.isDamageable() ? 100 - 100 * s.getDamage() / s.getMaxDamage() : 100;
            String text = percent + "%";
            frame(c, b.x, y, b.w, 18);
            c.drawItem(s, b.x + 4, y + 1);
            Draw.text(c, text, b.x + b.w - 6 - Draw.width(text), y + 5, Draw.TEXT);
            y += 19;
        }
    }

    private static void inventory(DrawContext c, MinecraftClient mc, Box b) {
        b.w = 9 * 17 + 7;
        b.h = 17 + 3 * 17 + 6;
        header(c, b.x, b.y, b.w, "Inventory", "hud");
        frame(c, b.x, b.y + 17, b.w, 3 * 17 + 6);
        for (int i = 0; i < 27; i++) {
            ItemStack s = mc.player.getInventory().getStack(9 + i);
            int x = b.x + 4 + i % 9 * 17, y = b.y + 20 + i / 9 * 17;
            if (s.isEmpty()) {
                Draw.round(c, x + 7, y + 7, 2, 2, 1, Draw.DIM);
                continue;
            }
            c.drawItem(s, x, y);
            c.drawStackOverlay(mc.textRenderer, s, x, y);
        }
    }

    private static void moduleList(DrawContext c) {
        List<Module> on = new ArrayList<>(Modules.ALL.stream()
                .filter(m -> m.enabled && m.category != Module.Category.HUD).toList());
        on.sort(Comparator.comparingInt((Module m) -> Draw.width(m.name)).reversed());
        int y = 6;
        for (Module m : on) {
            int w = Draw.width(m.name) + 16;
            int x = c.getScaledWindowWidth() - w - 6;
            Draw.round(c, x, y, w, 14, 5, Draw.BG);
            Draw.text(c, m.name, x + 7, y + 3, Draw.TEXT);
            Draw.round(c, x + w - 4, y + 3, 2, 8, 1, Draw.accent());
            y += 16;
        }
    }
}
