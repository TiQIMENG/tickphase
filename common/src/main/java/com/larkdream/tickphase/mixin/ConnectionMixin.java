package com.larkdream.tickphase.mixin;

import com.larkdream.tickphase.TickMeter;
import com.larkdream.tickphase.TickphaseClient;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Stamps the time packet on the netty thread. The packet handler would be too late — it
 * runs on the main thread, where every arrival gets rounded to a frame.
 */
@Mixin(Connection.class)
abstract class ConnectionMixin {

    private static final long AUDIT_WINDOW_NANOS = 10_000_000_000L;
    private static final long CONNECTION_GAP_NANOS = 30_000_000_000L;

    private static long auditStart;
    private static long lastPacketNanos;
    private static int totalPackets;
    private static int timePackets;
    private static int keepAlivePackets;
    private static boolean auditReported;

    @Inject(method = "channelRead0", at = @At("HEAD"), require = 0)
    private void tickphase$stampServerTick(ChannelHandlerContext context, Packet<?> packet, CallbackInfo info) {
        TickMeter meter = TickphaseClient.meter();
        if (meter == null) {
            return;
        }
        long now = System.nanoTime();
        audit(now, packet);
        if (packet instanceof ClientboundSetTimePacket time) {
            meter.onTimeAnchor(now, time.gameTime());
        }
    }

    /**
     * One line, ten seconds after a connection opens, saying what arrived. It separates
     * "the hook never fired" from "the server never sent a tick anchor", which look
     * identical from the overlay.
     */
    private static void audit(long now, Packet<?> packet) {
        if (now - lastPacketNanos > CONNECTION_GAP_NANOS) {
            auditStart = now;
            totalPackets = 0;
            timePackets = 0;
            keepAlivePackets = 0;
            auditReported = false;
        }
        lastPacketNanos = now;
        if (auditReported) {
            return;
        }
        totalPackets++;
        if (packet instanceof ClientboundSetTimePacket) {
            timePackets++;
        } else if (packet instanceof ClientboundKeepAlivePacket) {
            keepAlivePackets++;
        }
        if (now - auditStart >= AUDIT_WINDOW_NANOS) {
            auditReported = true;
            TickphaseClient.LOG.info(
                    "connection audit, 10 s: {} packets, {} time updates, {} keep-alives{}",
                    totalPackets, timePackets, keepAlivePackets,
                    timePackets == 0 ? " -- no tick anchor, the readout stays empty" : "");
        }
    }
}
