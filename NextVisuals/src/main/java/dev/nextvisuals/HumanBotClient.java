package dev.nextvisuals;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import dev.nextvisuals.dummy.DummyMath;
import dev.nextvisuals.dummy.HumanBotState;

/** A client-only player-shaped practice target. It is never added to ClientLevel or sent to the server. */
public final class HumanBotClient {
    public static final HumanBotState STATE = new HumanBotState();
    private static RemotePlayer renderEntity;
    private HumanBotClient() {}

    public static boolean isSpawned() { return STATE.isSpawned(); }

    public static void toggle(Minecraft client) {
        LocalPlayer player = client.player;
        if (player == null || client.level == null) return;
        if (STATE.isSpawned()) {
            STATE.despawn();
            renderEntity = null;
            player.displayClientMessage(net.minecraft.network.chat.Component.literal("Human-Bot: OFF"), true);
            return;
        }
        double[] pos = DummyMath.spawnPosition(player.getX(), player.getY(), player.getZ(), player.getYRot(), 3.0);
        float facing = DummyMath.facingBack(player.getYRot());
        STATE.spawn(pos[0], pos[1], pos[2], facing, 20.0f);
        renderEntity = buildRenderEntity(player, client.level, pos, facing);
        player.displayClientMessage(net.minecraft.network.chat.Component.literal("Human-Bot: ON — hit the dummy to test effects"), true);
    }

    private static RemotePlayer buildRenderEntity(LocalPlayer player, ClientLevel level, double[] pos, float facing) {
        GameProfile profile = player.getGameProfile();
        RemotePlayer dummy = new RemotePlayer(level, profile);
        dummy.setPos(pos[0], pos[1], pos[2]);
        dummy.setYRot(facing);
        dummy.setYHeadRot(facing);
        dummy.setYBodyRot(facing);
        dummy.setXRot(0.0f);
        copyEquipment(player, dummy);
        return dummy;
    }

    private static void copyEquipment(LocalPlayer source, RemotePlayer target) {
        for (EquipmentSlot slot : EquipmentSlot.values()) target.setItemSlot(slot, source.getItemBySlot(slot).copy());
    }

    public static void tick(Minecraft client) {
        if (!STATE.isSpawned()) return;
        if (client.player == null || client.level == null || renderEntity == null || renderEntity.level() != client.level) {
            STATE.despawn(); renderEntity = null; return;
        }
        if (STATE.tick(System.nanoTime())) renderEntity.setHealth(STATE.maxHealth());
        // Keep the mannequin's armor and held items in sync with the player while it is active.
        copyEquipment(client.player, renderEntity);
        renderEntity.setPos(STATE.x(), STATE.y(), STATE.z());
        renderEntity.setYRot(STATE.yaw());
        renderEntity.setYHeadRot(STATE.yaw());
        renderEntity.setYBodyRot(STATE.yaw());
    }

    public static void render(WorldRenderContext context) {
        if (!STATE.isAlive() || renderEntity == null || context == null) return;
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null || context.worldState() == null
                || context.worldState().cameraRenderState == null || context.worldState().cameraRenderState.pos == null) return;
        Vec3 camera = context.worldState().cameraRenderState.pos;
        var dispatcher = context.gameRenderer().getEntityRenderDispatcher();
        EntityRenderState state = dispatcher.extractEntity(renderEntity, 1.0f);
        dispatcher.submit(state, context.worldState().cameraRenderState,
                renderEntity.getX() - camera.x, renderEntity.getY() - camera.y, renderEntity.getZ() - camera.z,
                context.matrices(), context.commandQueue());
    }

    /** Called from Minecraft.startAttack HEAD. Returns true only when the dummy consumes the swing. */
    public static boolean tryAttack(Minecraft client) {
        if (!STATE.isAlive() || renderEntity == null || client.player == null || client.level == null) return false;
        LocalPlayer player = client.player;
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        double hitDistance = DummyMath.rayHitsDummy(eye.x, eye.y, eye.z, look.x, look.y, look.z,
                STATE.x(), STATE.y(), STATE.z(), 4.5);
        if (hitDistance < 0.0) return false;
        if (client.hitResult instanceof BlockHitResult block
                && eye.distanceTo(block.getLocation()) + 1.0e-4 < hitDistance) return false;

        boolean critical = player.fallDistance > 0.0f && player.getDeltaMovement().y < -0.02
                && !player.onGround() && !player.onClimbable() && !player.isInWater()
                && !player.isPassenger();
        HumanBotState.HitOutcome outcome = STATE.hit(critical ? 6.0f : 3.0f, System.nanoTime());
        if (!outcome.applied) return true;
        renderEntity.setHealth(outcome.healthAfter);
        NextVisualsClient.onHumanBotHit(renderEntity, critical, outcome.killedThisHit);
        return true;
    }
}
