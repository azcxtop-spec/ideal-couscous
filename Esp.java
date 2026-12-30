package dev.nebula.client;

import dev.nebula.client.mixin.GameRendererAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** Ramki 2D z paskiem życia i podpisem, rysowane na HUD. */
public final class Esp {
    private static final int FRIEND = 0xFF2ECC55, HOSTILE = 0xFFFF5A5A, PASSIVE = 0xFFD0D0D8;

    /** Kolor celu albo null, gdy ESP ma go pominąć. */
    public static Integer color(Entity e) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || e == mc.player || !(e instanceof LivingEntity)
                || e instanceof ArmorStandEntity || !e.isAlive() || e.isSpectator()) return null;
        if (e.distanceTo(mc.player) > Modules.ESP_RANGE.value) return null;
        if (e instanceof PlayerEntity p) {
            return Tracers.FRIENDS.contains(p.getName().getString()) ? FRIEND : Draw.accent();
        }
        if (!Modules.ESP_MOBS.on()) return null;
        return e.getType().getSpawnGroup() == SpawnGroup.MONSTER ? HOSTILE : PASSIVE;
    }

    static void render(DrawContext c, MinecraftClient mc, float tickDelta) {
        if (!Modules.ESP.enabled || mc.world == null || mc.player == null) return;
        Camera camera = mc.gameRenderer.getCamera();
        double yaw = Math.toRadians(camera.getYaw()), pitch = Math.toRadians(camera.getPitch());
        double sinY = Math.sin(yaw), cosY = Math.cos(yaw), sinP = Math.sin(pitch), cosP = Math.cos(pitch);
        Vec3d forward = new Vec3d(-sinY * cosP, -sinP, cosY * cosP);
        Vec3d right = new Vec3d(-cosY, 0, -sinY);
        Vec3d up = new Vec3d(-sinY * sinP, cosP, cosY * sinP);
        double fov = ((GameRendererAccessor) mc.gameRenderer).nebula$getFov(camera, tickDelta, true);
        int width = c.getScaledWindowWidth(), height = c.getScaledWindowHeight();
        double focal = height / 2.0 / Math.tan(Math.toRadians(fov) / 2);

        for (Entity e : mc.world.getEntities()) {
            Integer color = color(e);
            if (color == null) continue;
            Box b = e.getBoundingBox().offset(e.getLerpedPos(tickDelta).subtract(e.getPos()));
            double x1 = Double.MAX_VALUE, y1 = Double.MAX_VALUE, x2 = -Double.MAX_VALUE, y2 = -Double.MAX_VALUE;
            boolean visible = true;
            for (int i = 0; i < 8 && visible; i++) {
                Vec3d d = new Vec3d((i & 1) == 0 ? b.minX : b.maxX, (i & 2) == 0 ? b.minY : b.maxY,
                        (i & 4) == 0 ? b.minZ : b.maxZ).subtract(camera.getPos());
                double depth = d.dotProduct(forward);
                if (depth < 0.05) {
                    visible = false; // częściowo za kamerą
                    break;
                }
                double sx = width / 2.0 + d.dotProduct(right) * focal / depth;
                double sy = height / 2.0 - d.dotProduct(up) * focal / depth;
                x1 = Math.min(x1, sx);
                y1 = Math.min(y1, sy);
                x2 = Math.max(x2, sx);
                y2 = Math.max(y2, sy);
            }
            if (!visible || x2 < 0 || y2 < 0 || x1 > width || y1 > height) continue;
            draw(c, mc, (LivingEntity) e, color,
                    (int) Math.round(x1), (int) Math.round(y1), (int) Math.round(x2), (int) Math.round(y2));
        }
    }

    private static void draw(DrawContext c, MinecraftClient mc, LivingEntity e, int color,
                             int x1, int y1, int x2, int y2) {
        if (Modules.ESP_FILL.on()) c.fill(x1, y1, x2, y2, 0x28000000 | color & 0xFFFFFF);
        if (Math.round(Modules.ESP_STYLE.value) == 0) {
            // same rogi: ramiona po 1/4 boku
            int w = Math.max(2, (x2 - x1) / 4), h = Math.max(2, (y2 - y1) / 4);
            for (int[] corner : new int[][]{{x1, y1, 1, 1}, {x2, y1, -1, 1}, {x1, y2, 1, -1}, {x2, y2, -1, -1}}) {
                int x = corner[0], y = corner[1], dx = corner[2], dy = corner[3];
                bar(c, x, y, x + dx * w, y + dy, color);
                bar(c, x, y, x + dx, y + dy * h, color);
            }
        } else {
            bar(c, x1, y1, x2, y1 + 1, color);
            bar(c, x1, y2 - 1, x2, y2, color);
            bar(c, x1, y1, x1 + 1, y2, color);
            bar(c, x2 - 1, y1, x2, y2, color);
        }
        float hp = Math.max(0, Math.min(1, e.getHealth() / e.getMaxHealth()));
        if (Modules.ESP_HEALTH.on()) {
            int top = y2 - Math.round((y2 - y1) * hp);
            c.fill(x1 - 5, y1 - 1, x1 - 2, y2 + 1, 0xC0000000);
            // od czerwonego (mało) przez żółty do zielonego (pełne)
            int rgb = Math.round(255 * Math.min(1, 2 - 2 * hp)) << 16 | Math.round(255 * Math.min(1, 2 * hp)) << 8;
            c.fill(x1 - 4, top, x1 - 3, y2, 0xFF000000 | rgb);
        }
        if (Modules.ESP_NAME.on()) {
            String name = e.getName().getString();
            String dist = " " + Math.round(e.distanceTo(mc.player)) + "m";
            int nw = Draw.width(name), w = nw + Draw.width(dist);
            int x = (x1 + x2) / 2 - w / 2, y = y1 - 13;
            Draw.round(c, x - 4, y - 2, w + 8, 12, 4, 0xB0101014);
            Draw.text(c, name, x, y, color);
            Draw.text(c, dist, x + nw, y, Draw.DIM);
        }
    }

    /** Prostokąt z czarną otoczką; kolejność rogów dowolna. */
    private static void bar(DrawContext c, int ax, int ay, int bx, int by, int color) {
        int x1 = Math.min(ax, bx), y1 = Math.min(ay, by), x2 = Math.max(ax, bx), y2 = Math.max(ay, by);
        c.fill(x1 - 1, y1 - 1, x2 + 1, y2 + 1, 0x70000000);
        c.fill(x1, y1, x2, y2, color);
    }
}
