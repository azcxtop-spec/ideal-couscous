package dev.nebula.client;

import dev.nebula.client.mixin.SimpleOptionAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.text.Text;
import net.minecraft.client.util.InputUtil;

import java.util.List;

import static dev.nebula.client.Module.Category.*;

public final class Modules {
    public static final Module WATERMARK = new Module("Watermark", "Logo, FPS and clock", HUD, true);
    public static final Module LIST = new Module("Module List", "List of enabled modules", HUD, true);
    public static final Module EFFECTS = new Module("Effects", "Potion effects", HUD, true);
    public static final Module COOLDOWNS = new Module("Cooldowns", "Item cooldowns", HUD, true);
    public static final Module COORDS = new Module("Coords", "Coordinates and speed", HUD, true);
    public static final Module BINDS = new Module("Binds", "Assigned keybinds", HUD, true);
    public static final Module TARGET = new Module("Target HUD", "HP of the player/mob in your crosshair", HUD, true);
    public static final Module INVENTORY = new Module("Inventory HUD", "Inventory preview", HUD, true);
    public static final Module SPRINT = new Module("AutoSprint", "Sprint without holding the key", MOVEMENT, false);
    public static final Module KEYSTROKES = new Module("Keystrokes", "WASD keys and CPS", HUD, false);
    public static final Module ARMOR = new Module("Armor HUD", "Armor and its durability", HUD, false);

    public static final Module SNEAK = new Module("ToggleSneak", "Sneak without holding the key", MOVEMENT, false);

    public static final Setting BF_SPEED = Setting.slider("Speed", 5, 40, 15).unit(" b/s");
    public static final Setting BF_VERTICAL = Setting.slider("Up/Down", 2, 20, 6).unit(" b/s");
    public static final Setting BF_GLIDE = Setting.slider("Glide", 0, 10, 0).unit(" b/s");
    public static final Module BOAT_FLY = new Module("BoatFly", "Space to go up, Shift to go down. Disable to get out", MOVEMENT, false)
            .with(BF_SPEED, BF_VERTICAL, BF_GLIDE);

    public static final Module RESPAWN = new Module("AutoRespawn", "Respawns instantly after death", PLAYER, false);
    public static final Setting DURA_LIMIT = Setting.slider("Threshold", 5, 50, 10).unit("%");
    public static final Module DURABILITY = new Module("Durability Alert", "Warns when an item is about to break", PLAYER, false)
            .with(DURA_LIMIT);

    public static final Module FULLBRIGHT = new Module("Fullbright", "Brightens dark places", RENDER, false);
    public static final Module NO_HURT_CAM = new Module("NoHurtCam", "No camera shake when hurt", RENDER, false);
    public static final Module CLEAR_WEATHER = new Module("Clear Weather", "Hides rain and snow", RENDER, false);
    public static final Setting TIME_MODE = Setting.mode("Time", "Day", "Sunset", "Night");
    public static final Module TIME = new Module("Time Changer", "Custom time of day (client-side only)", RENDER, false)
            .with(TIME_MODE);

    public static final Setting TB_COOLDOWN = Setting.slider("Cooldown", 50, 100, 95).unit("%");
    public static final Setting TB_PLAYERS = Setting.check("Players Only", true);
    public static final Setting TB_ONLY_WEAPON = Setting.check("Weapon Only", false);
    public static final Module TRIGGER = new Module("Trigger Bot", "Attacks the target in your crosshair", COMBAT, false)
            .with(TB_COOLDOWN, TB_PLAYERS, TB_ONLY_WEAPON);
    public static final Module TOTEM = new Module("AutoTotem", "Puts a totem in your off hand", COMBAT, false);
    public static final Setting AURA_RANGE = Setting.slider("Range", 2, 6, 3).decimals(1);
    public static final Setting AURA_FOV = Setting.slider("FOV", 30, 360, 180).unit("°");
    public static final Setting AURA_SORT = Setting.mode("Priority", "Closest", "Lowest HP", "Crosshair");
    public static final Setting AURA_WEAPON = Setting.mode("Auto Weapon", "Off", "Sword", "Axe");
    public static final Setting AURA_ONLY_WEAPON = Setting.check("Weapon Only", true);
    public static final Setting AURA_CRIT = Setting.check("Criticals", true);
    public static final Setting AURA_SHIELD = Setting.check("Break Shield", true);
    public static final Setting AURA_PAUSE = Setting.check("Pause While Eating", true);
    public static final Setting AURA_LOCK = Setting.check("Lock Target", true);
    public static final Setting AURA_ROTATE = Setting.check("Rotate Camera", true);
    public static final Setting AURA_PLAYERS = Setting.check("Players", true);
    public static final Setting AURA_MONSTERS = Setting.check("Monsters", false);
    public static final Setting AURA_ANIMALS = Setting.check("Animals", false);
    public static final Module AURA = new Module("Aura", "Automatically attacks visible targets in range", COMBAT, false)
            .with(AURA_RANGE, AURA_FOV, AURA_SORT, AURA_WEAPON, AURA_ONLY_WEAPON, AURA_CRIT, AURA_SHIELD,
                    AURA_PAUSE, AURA_LOCK, AURA_ROTATE, AURA_PLAYERS, AURA_MONSTERS, AURA_ANIMALS);

    public static final Setting ESP_STYLE = Setting.mode("Box", "Corners", "Full");
    public static final Setting ESP_FILL = Setting.check("Fill", false);
    public static final Setting ESP_HEALTH = Setting.check("Health Bar", true);
    public static final Setting ESP_NAME = Setting.check("Name and Distance", true);
    public static final Setting ESP_MOBS = Setting.check("Include Mobs", false);
    public static final Setting ESP_GLOW = Setting.check("Glow", false);
    public static final Setting ESP_RANGE = Setting.slider("Range", 16, 256, 128).unit(" m");
    public static final Module ESP = new Module("ESP", "Player boxes visible through walls", RENDER, false)
            .with(ESP_STYLE, ESP_FILL, ESP_HEALTH, ESP_NAME, ESP_MOBS, ESP_GLOW, ESP_RANGE);

    public static final Setting TR_HEIGHT = Setting.slider("Height", 0, 100, 0).unit("%");
    public static final Setting TR_COLOR = Setting.mode("Color", "Red", "Theme", "White", "Yellow", "Blue");
    public static final Setting TR_FRIENDS = Setting.check("Friends", true);
    public static final Module TRACERS = new Module("Tracers", "Lines to players; middle-click a player = friend", RENDER, false)
            .with(TR_HEIGHT, TR_COLOR, TR_FRIENDS);

    public static final List<Module> ALL = List.of(
            AURA, TRIGGER, TOTEM, ESP, TRACERS,
            SPRINT, SNEAK, BOAT_FLY, RESPAWN, DURABILITY, FULLBRIGHT, NO_HURT_CAM, CLEAR_WEATHER, TIME,
            WATERMARK, LIST, EFFECTS, COOLDOWNS, COORDS, BINDS, TARGET, KEYSTROKES, ARMOR, INVENTORY);

    private static boolean sneakHeld;
    private static Double oldGamma;
    private static int alertDelay;
    private static AbstractBoatEntity flyingBoat;

    /** Czy gracz właśnie steruje łódką z włączonym BoatFly. */
    public static boolean flyingInBoat() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return BOAT_FLY.enabled && mc.player != null
                && mc.player.getVehicle() instanceof AbstractBoatEntity b
                && b.getControllingPassenger() == mc.player;
    }

    private static void boatFly(MinecraftClient mc) {
        AbstractBoatEntity boat = BOAT_FLY.enabled && mc.player.getVehicle() instanceof AbstractBoatEntity b
                && b.getControllingPassenger() == mc.player ? b : null;
        // po wyłączeniu lub wyjściu z łódki wraca grawitacja
        if (flyingBoat != null && flyingBoat != boat) flyingBoat.setNoGravity(false);
        flyingBoat = boat;
        if (boat == null) return;
        boat.setNoGravity(true);

        double forward = 0, up = 0;
        if (mc.currentScreen == null) {
            if (mc.options.forwardKey.isPressed()) forward += 1;
            if (mc.options.backKey.isPressed()) forward -= 1;
            if (mc.options.jumpKey.isPressed()) up += 1;
            if (mc.options.sneakKey.isPressed()) up -= 1;
        }
        double yaw = Math.toRadians(boat.getYaw());
        double speed = forward * BF_SPEED.value / 20; // bloki na tick
        double x = -Math.sin(yaw) * speed, z = Math.cos(yaw) * speed;
        double y = up != 0 ? up * BF_VERTICAL.value / 20 : -BF_GLIDE.value / 20;
        boat.setVelocity(x, y, z);
    }

    static void restoreGamma(MinecraftClient mc) {
        if (oldGamma == null) return;
        ((SimpleOptionAccessor) (Object) mc.options.getGamma()).nebula$setValue(oldGamma);
        oldGamma = null;
    }

    static void tick(MinecraftClient mc) {
        if (mc.player == null) return;
        long window = mc.getWindow().getHandle();
        for (Module m : ALL) {
            boolean down = m.category != HUD && m.key >= 0 && InputUtil.isKeyPressed(window, m.key);
            if (down && !m.keyWasDown && mc.currentScreen == null) {
                m.enabled = !m.enabled;
                Config.save();
            }
            m.keyWasDown = down;
        }
        if (SPRINT.enabled && mc.options.forwardKey.isPressed()
                && !mc.player.isSneaking() && !mc.player.isUsingItem()
                && !mc.player.horizontalCollision
                && mc.player.getHungerManager().getFoodLevel() > 6) {
            mc.player.setSprinting(true);
        }

        boolean flying = flyingInBoat();
        if (SNEAK.enabled && mc.currentScreen == null && !flying) {
            mc.options.sneakKey.setPressed(true);
            sneakHeld = true;
        } else if ((!SNEAK.enabled || flying) && sneakHeld) {
            mc.options.sneakKey.setPressed(false);
            sneakHeld = false;
        }

        boatFly(mc);
        Aura.tick(mc);
        Tracers.tick(mc);

        if (RESPAWN.enabled && mc.currentScreen instanceof DeathScreen) {
            mc.player.requestRespawn();
            mc.setScreen(null);
        }

        if (FULLBRIGHT.enabled) {
            if (oldGamma == null) oldGamma = mc.options.getGamma().getValue();
            ((SimpleOptionAccessor) (Object) mc.options.getGamma()).nebula$setValue(16.0);
        } else {
            restoreGamma(mc);
        }

        if (TRIGGER.enabled && mc.currentScreen == null && !mc.player.isUsingItem()
                && mc.targetedEntity instanceof LivingEntity target && target.isAlive()
                && (!TB_PLAYERS.on() || target instanceof PlayerEntity)
                && (!TB_ONLY_WEAPON.on() || mc.player.getMainHandStack().isIn(ItemTags.SWORDS)
                        || mc.player.getMainHandStack().isIn(ItemTags.AXES))
                && mc.player.getAttackCooldownProgress(0.5f) * 100 >= TB_COOLDOWN.value) {
            mc.interactionManager.attackEntity(mc.player, target);
            mc.player.swingHand(Hand.MAIN_HAND);
        }

        if (TOTEM.enabled && mc.currentScreen == null
                && !mc.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) {
            for (int i = 0; i < 36; i++) {
                if (!mc.player.getInventory().getStack(i).isOf(Items.TOTEM_OF_UNDYING)) continue;
                // sloty 0-8 (hotbar) w ekranie ekwipunku to 36-44; 40 = druga ręka
                mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId,
                        i < 9 ? i + 36 : i, 40, SlotActionType.SWAP, mc.player);
                break;
            }
        }

        if (alertDelay > 0) alertDelay--;
        ItemStack held = mc.player.getMainHandStack();
        if (DURABILITY.enabled && alertDelay == 0 && held.isDamageable()) {
            int left = (held.getMaxDamage() - held.getDamage()) * 100 / held.getMaxDamage();
            if (left <= DURA_LIMIT.value) {
                mc.player.sendMessage(Text.literal("Warning: " + held.getName().getString() + " is at " + left + "%"), true);
                alertDelay = 40;
            }
        }
    }
}
