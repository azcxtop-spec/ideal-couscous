package dev.nebula.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class NebulaClient implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("Nebula");

    @Override
    public void onInitializeClient() {
        KeyBinding menu = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.nebulaclient.menu", InputUtil.Type.KEYSYM,
                InputUtil.GLFW_KEY_RIGHT_SHIFT, "Nebula Client"));
        Config.load();
        ClientLifecycleEvents.CLIENT_STOPPING.register(Modules::restoreGamma);
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (menu.wasPressed()) mc.setScreen(new ClickGuiScreen());
            Modules.tick(mc);
            Hud.tick(mc);
        });
        HudRenderCallback.EVENT.register(Hud::render);
    }
}
