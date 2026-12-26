package dev.nextvisuals.mixin;

import dev.nextvisuals.HumanBotClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class HumanBotAttackMixin {
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void nextvisuals$interceptHumanBotAttack(CallbackInfoReturnable<Boolean> cir) {
        if (HumanBotClient.tryAttack((Minecraft) (Object) this)) cir.setReturnValue(true);
    }
}
