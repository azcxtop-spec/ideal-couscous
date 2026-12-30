package dev.nebula.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.nebula.client.Modules;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;

@Mixin(World.class)
public class WorldMixin {
    @Inject(method = "getRainGradient", at = @At("HEAD"), cancellable = true)
    private void nebula$clear(float tickDelta, CallbackInfoReturnable<Float> cir) {
        if (Modules.CLEAR_WEATHER.enabled && (Object) this instanceof ClientWorld) cir.setReturnValue(0f);
    }
}
