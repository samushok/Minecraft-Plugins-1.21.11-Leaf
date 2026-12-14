package dev.giddyk.visuals.mixin;

import dev.giddyk.visuals.GiddykVisualsClient;
import dev.giddyk.visuals.VisualFeatureSettings;
import dev.giddyk.visuals.hud.HitRetarget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Retargets the local visual target after the client receives a damage event for the player. */
@Mixin(ClientPacketListener.class)
public abstract class DamageEventRetargetMixin {
    @Inject(method = "handleDamageEvent", at = @At("TAIL"))
    private void giddyk$retargetOnLocalPlayerDamage(
            ClientboundDamageEventPacket packet, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null) return;

        int attackerId = HitRetarget.pickAttacker(
                VisualFeatureSettings.enabled("Retarget On Hit"),
                packet.entityId(),
                client.player.getId(),
                packet.sourceCauseId(),
                packet.sourceDirectId());
        if (attackerId < 0) return;

        Entity attacker = client.level.getEntity(attackerId);
        if (attacker instanceof LivingEntity living && living.isAlive() && living != client.player) {
            GiddykVisualsClient.onLocalPlayerHurtBy(living);
        }
    }
}
