package dev.nebula.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.item.Item;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

/** Atakuje widoczne cele w zasięgu, gdy naładuje się cios. */
final class Aura {
    private static LivingEntity target;

    static void tick(MinecraftClient mc) {
        if (!Modules.AURA.enabled || mc.world == null || !mc.player.isAlive() || mc.player.isSpectator()) {
            target = null;
            return;
        }
        if (mc.currentScreen != null || (Modules.AURA_PAUSE.on() && mc.player.isUsingItem())) return;

        if (!Modules.AURA_LOCK.on() || target == null || !valid(mc, target)) target = find(mc);
        if (target == null) return;

        int weapon = Math.round(Modules.AURA_WEAPON.value);
        if (weapon != 0) {
            int slot = hotbar(mc, weapon == 1 ? ItemTags.SWORDS : ItemTags.AXES);
            if (slot >= 0) mc.player.getInventory().selectedSlot = slot;
        }
        ItemStack held = mc.player.getMainHandStack();
        if (Modules.AURA_ONLY_WEAPON.on() && !held.isIn(ItemTags.SWORDS) && !held.isIn(ItemTags.AXES)) return;

        // obraca kamerę tylko na postoju, żeby WSAD szedł tam, gdzie patrzy gracz
        boolean moving = mc.options.forwardKey.isPressed() || mc.options.backKey.isPressed()
                || mc.options.leftKey.isPressed() || mc.options.rightKey.isPressed();
        if (Modules.AURA_ROTATE.on() && !moving) look(mc, target);

        if (mc.player.getAttackCooldownProgress(0.5f) < 0.95f) return;
        // po skoku czeka na opadanie, żeby cios był krytyczny
        if (Modules.AURA_CRIT.on() && mc.options.jumpKey.isPressed() && !mc.player.isTouchingWater()
                && !mc.player.isClimbing() && !mc.player.hasVehicle()
                && (mc.player.isOnGround() || mc.player.fallDistance <= 0)) return;

        int previous = mc.player.getInventory().selectedSlot;
        if (Modules.AURA_SHIELD.on() && target.isBlocking()) {
            int axe = hotbar(mc, ItemTags.AXES);
            if (axe >= 0) mc.player.getInventory().selectedSlot = axe;
        }
        mc.interactionManager.attackEntity(mc.player, target);
        mc.player.swingHand(Hand.MAIN_HAND);
        mc.player.getInventory().selectedSlot = previous;
    }

    private static int hotbar(MinecraftClient mc, TagKey<Item> tag) {
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getStack(i).isIn(tag)) return i;
        }
        return -1;
    }

    private static boolean valid(MinecraftClient mc, Entity e) {
        if (e == mc.player || !(e instanceof LivingEntity living) || e instanceof ArmorStandEntity
                || !living.isAlive() || e.isRemoved() || e.isSpectator() || e.getWorld() != mc.world) return false;
        if (e instanceof PlayerEntity p) {
            if (!Modules.AURA_PLAYERS.on() || p.isCreative()
                    || Tracers.FRIENDS.contains(p.getName().getString())) return false;
        } else {
            SpawnGroup group = e.getType().getSpawnGroup();
            if (group == SpawnGroup.MONSTER) {
                if (!Modules.AURA_MONSTERS.on()) return false;
            } else if (!Modules.AURA_ANIMALS.on() || group == SpawnGroup.MISC) {
                return false;
            }
        }
        double range = Modules.AURA_RANGE.value;
        return e.getBoundingBox().squaredMagnitude(mc.player.getEyePos()) <= range * range
                && mc.player.canSee(e) // bez bicia przez ściany
                && angle(mc, e) <= Modules.AURA_FOV.value / 2;
    }

    /** Kąt w stopniach między kierunkiem patrzenia a celem. */
    private static double angle(MinecraftClient mc, Entity e) {
        Vec3d to = e.getBoundingBox().getCenter().subtract(mc.player.getEyePos()).normalize();
        double dot = Math.max(-1, Math.min(1, to.dotProduct(mc.player.getRotationVec(1f))));
        return Math.toDegrees(Math.acos(dot));
    }

    private static LivingEntity find(MinecraftClient mc) {
        int sort = Math.round(Modules.AURA_SORT.value);
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (Entity e : mc.world.getEntities()) {
            if (!valid(mc, e)) continue;
            LivingEntity living = (LivingEntity) e;
            double score = sort == 0 ? mc.player.squaredDistanceTo(e)
                    : sort == 1 ? living.getHealth() : angle(mc, e);
            if (score < bestScore) {
                best = living;
                bestScore = score;
            }
        }
        return best;
    }

    private static void look(MinecraftClient mc, Entity e) {
        Vec3d d = e.getBoundingBox().getCenter().subtract(mc.player.getEyePos());
        float yaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90;
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        // obrót najkrótszą drogą, bez skoku o 360 stopni
        float delta = ((yaw - mc.player.getYaw()) % 360 + 540) % 360 - 180;
        mc.player.setYaw(mc.player.getYaw() + delta);
        mc.player.setPitch(pitch);
    }
}
