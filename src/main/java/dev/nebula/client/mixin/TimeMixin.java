package dev.nebula.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.nebula.client.Modules;
import net.minecraft.client.world.ClientWorld;

@Mixin(ClientWorld.Properties.class)
public class TimeMixin {
    @Inject(method = "getTimeOfDay", at = @At("HEAD"), cancellable = true)
    private void nebula$time(CallbackInfoReturnable<Long> cir) {
        if (!Modules.TIME.enabled) return;
        long[] times = {6000L, 12800L, 18000L};
        cir.setReturnValue(times[Math.round(Modules.TIME_MODE.value)]);
    }
}
