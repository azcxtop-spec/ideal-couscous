package dev.nebula.client.mixin;

import dev.nebula.client.Esp;
import dev.nebula.client.Modules;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public class OutlineColorMixin {
    @Inject(method = "getTeamColorValue", at = @At("HEAD"), cancellable = true)
    private void nebula$color(CallbackInfoReturnable<Integer> cir) {
        if (!Modules.ESP.enabled || !Modules.ESP_GLOW.on()) return;
        Integer color = Esp.color((Entity) (Object) this);
        if (color != null) cir.setReturnValue(color & 0xFFFFFF);
    }
}
