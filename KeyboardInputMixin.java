package dev.nebula.client.mixin;

import dev.nebula.client.Modules;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.util.PlayerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Podczas BoatFly gra nie dostaje shifta, więc serwer nie wysadza z łódki. */
@Mixin(KeyboardInput.class)
public class KeyboardInputMixin extends Input {
    @Inject(method = "tick", at = @At("TAIL"))
    private void nebula$keepInBoat(CallbackInfo ci) {
        if (!Modules.flyingInBoat()) return;
        PlayerInput p = this.playerInput;
        this.playerInput = new PlayerInput(p.forward(), p.backward(), p.left(), p.right(),
                p.jump(), false, p.sprint());
    }
}
