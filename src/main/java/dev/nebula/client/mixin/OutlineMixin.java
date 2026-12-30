package dev.nebula.client.mixin;

import dev.nebula.client.Esp;
import dev.nebula.client.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MinecraftClient.class)
public class OutlineMixin {
    @Inject(method = "hasOutline", at = @At("HEAD"), cancellable = true)
    private void nebula$esp(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (!Modules.ESP.enabled || !Modules.ESP_GLOW.on()) return;
        if (Esp.color(entity) != null) {
            cir.setReturnValue(true);
        }
    }
}
