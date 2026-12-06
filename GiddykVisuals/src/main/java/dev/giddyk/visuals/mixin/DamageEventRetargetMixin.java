package dev.giddyk.visuals.mixin;

import dev.giddyk.visuals.GiddykVisualsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class DamageEventRetargetMixin {
    @Inject(method = "handleDamageEvent", at = @At("TAIL"))
    private void giddyk$retargetOnLocalPlayerDamage(
            ClientboundDamageEventPacket packet, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null
                || packet.entityId() != client.player.getId()) {
            return;
        }

        // The protocol encodes optional entity IDs as entityId + 1; zero means absent.
        int encodedCauseId = packet.sourceCauseId();
        if (encodedCauseId <= 0) return;
        int attackerId = encodedCauseId - 1;
        Entity attacker = client.level.getEntity(attackerId);
        if (attacker == null) return;

        GiddykVisualsClient.onLocalPlayerHurtBy(attacker);
    }
}
