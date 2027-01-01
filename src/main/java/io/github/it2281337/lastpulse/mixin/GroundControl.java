package io.github.it2281337.lastpulse.mixin;

import io.github.it2281337.lastpulse.mobility.Downed;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class GroundControl {
    @Shadow public ServerPlayer player;
    @Shadow private Vec3 awaitingPositionFromClient;

    // Leave pending teleports, falls, currents and external impulses to vanilla.
    @Inject(method="handleMovePlayer", at=@At("HEAD"), cancellable=true)
    private void lastpulse$guard(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
        if (!packet.hasPosition() || !player.serverLevel().getServer().isSameThread()
                || awaitingPositionFromClient != null || !Downed.state(player).locked()
                || !player.isAlive() || !player.onGround() || player.isInWaterOrBubble() || player.isInLava()
                || player.getDeltaMovement().horizontalDistanceSqr() > 1e-5 || player.getDeltaMovement().y > 0) return;
        double dx = packet.getX(player.getX()) - player.getX();
        double dz = packet.getZ(player.getZ()) - player.getZ();
        double dy = packet.getY(player.getY()) - player.getY();
        if (!Double.isFinite(dx + dy + dz) || !Float.isFinite(packet.getYRot(0))
                || !Float.isFinite(packet.getXRot(0))) return;
        if (dx != 0 || dz != 0 || dy > 0) {
            player.connection.teleport(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
            ci.cancel();
        }
    }
}
