package dev.nebula.client;

import dev.nebula.client.mixin.GameRendererAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;

import java.util.LinkedHashSet;
import java.util.Set;

/** Linie od celownika do graczy oraz lista znajomych. */
public final class Tracers {
    /** Nicki znajomych, zapisywane w configu. */
    static final Set<String> FRIENDS = new LinkedHashSet<>();
    /** Kolory w kolejności trybów ustawienia „Kolor”. */
    private static final int[] COLORS = {0xFFFF3B3B, 0, 0xFFFFFFFF, 0xFFFFE14D, 0xFF4DA6FF};
    private static final int FRIEND_COLOR = 0xFF2ECC55;
    private static boolean pickDown;

    /** Środkowy przycisk (wybór bloku) na graczu dodaje go do znajomych albo usuwa. */
    static void tick(MinecraftClient mc) {
        boolean down = mc.options.pickItemKey.isPressed();
        if (down && !pickDown && Modules.TRACERS.enabled && mc.currentScreen == null
                && mc.targetedEntity instanceof PlayerEntity p) {
            String name = p.getName().getString();
            boolean added = !FRIENDS.remove(name);
            if (added) FRIENDS.add(name);
            mc.player.sendMessage(Text.literal(name + (added ? " added to" : " removed from") + " friends"), true);
            Config.save();
        }
        pickDown = down;
    }

    static void render(DrawContext c, MinecraftClient mc, float tickDelta) {
        if (!Modules.TRACERS.enabled || mc.world == null) return;
        Camera camera = mc.gameRenderer.getCamera();
        double yaw = Math.toRadians(camera.getYaw()), pitch = Math.toRadians(camera.getPitch());
        double sinY = Math.sin(yaw), cosY = Math.cos(yaw), sinP = Math.sin(pitch), cosP = Math.cos(pitch);
        // osie kamery: przód, prawo, góra
        Vec3d forward = new Vec3d(-sinY * cosP, -sinP, cosY * cosP);
        Vec3d right = new Vec3d(-cosY, 0, -sinY);
        Vec3d up = new Vec3d(-sinY * sinP, cosP, cosY * sinP);
        double fov = ((GameRendererAccessor) mc.gameRenderer).nebula$getFov(camera, tickDelta, true);
        double width = c.getScaledWindowWidth(), height = c.getScaledWindowHeight();
        double focal = height / 2 / Math.tan(Math.toRadians(fov) / 2);
        int picked = COLORS[Math.round(Modules.TR_COLOR.value)];
        if (picked == 0) picked = Draw.accent();

        for (AbstractClientPlayerEntity p : mc.world.getPlayers()) {
            if (p == mc.player || !p.isAlive() || p.isSpectator()) continue;
            boolean friend = FRIENDS.contains(p.getName().getString());
            if (friend && !Modules.TR_FRIENDS.on()) continue;
            Vec3d d = p.getLerpedPos(tickDelta)
                    .add(0, p.getHeight() * Modules.TR_HEIGHT.value / 100, 0)
                    .subtract(camera.getPos());
            double depth = d.dotProduct(forward);
            double dx = d.dotProduct(right), dy = -d.dotProduct(up);
            if (depth > 0.05) {
                dx *= focal / depth;
                dy *= focal / depth;
            } else {
                // cel za plecami: linia ucieka za krawędź ekranu w jego stronę
                double len = Math.hypot(dx, dy);
                if (len < 1e-4) {
                    dx = 0;
                    dy = 1;
                    len = 1;
                }
                dx *= (width + height) / len;
                dy *= (width + height) / len;
            }
            line(c, mc, width / 2, height / 2, dx, dy, friend ? FRIEND_COLOR : picked);
        }
    }

    private static void line(DrawContext c, MinecraftClient mc, double x, double y, double dx, double dy, int color) {
        float s = (float) mc.getWindow().getScaleFactor();
        int length = (int) Math.min(Math.hypot(dx, dy) * s, 20000);
        c.getMatrices().push();
        c.getMatrices().scale(1 / s, 1 / s, 1);
        c.getMatrices().translate(x * s, y * s, 0);
        c.getMatrices().multiply(RotationAxis.POSITIVE_Z.rotation((float) Math.atan2(dy, dx)));
        c.fill(0, -1, length, 1, color);
        c.getMatrices().pop();
    }
}
