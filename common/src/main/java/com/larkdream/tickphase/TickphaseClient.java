package com.larkdream.tickphase;

import com.larkdream.tickphase.platform.Platform;
import com.larkdream.tickphase.ui.Hud;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Entrypoint. Owns the config, the meter, the two key binds and the HUD registration.
 */
public final class TickphaseClient implements ClientModInitializer {

    public static final String ID = "tickphase";
    public static final Logger LOG = LoggerFactory.getLogger("Tickphase");

    private static final int TICKS_BEFORE_MISSING_ANCHOR_WARNING = 60;

    private static Config config;
    private static TickMeter meter;
    private static Hud hud;
    private static KeyMapping toggleKey;
    private static KeyMapping settingsKey;

    private static int ticksOnServer;
    private static boolean warnedAboutAnchor;
    private static boolean loggedFirstReading;

    public static Config config() {
        return config;
    }

    public static TickMeter meter() {
        return meter;
    }

    public static Hud hud() {
        return hud;
    }

    /**
     * True once the player has been on a server long enough that a tick anchor should have
     * arrived. The overlay uses it to say "no sync" instead of "waiting" forever, which is
     * the difference between "loading" and "this server never sends one".
     */
    public static boolean anchorMissing() {
        return meter != null && !meter.isAnchored() && ticksOnServer > 40;
    }

    @Override
    public void onInitializeClient() {
        config = Config.load();
        meter = new TickMeter();
        hud = new Hud(meter);

        // Its own section in Controls, so both binds are findable without Mod Menu.
        KeyMapping.Category category =
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ID, "main"));
        toggleKey = bind(category, "key.tickphase.toggle", InputConstants.KEY_H);
        settingsKey = bind(category, "key.tickphase.settings", InputConstants.KEY_J);

        Platform.registerOverlay();

        ClientTickEvents.START_CLIENT_TICK.register(client -> meter.onClientTick());
        ClientTickEvents.END_CLIENT_TICK.register(TickphaseClient::onEndTick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> onDisconnect());

        LOG.info("tickphase loaded: H toggles the overlay, J opens settings (Controls > Tickphase)");
    }

    private static KeyMapping bind(KeyMapping.Category category, String name, int keyCode) {
        // Three-arg form on purpose: the Type enum was renamed in 26.3 (KEYSYM -> KEYBOARD).
        return Platform.registerKey(new KeyMapping(name, keyCode, category));
    }

    private static void onDisconnect() {
        meter.reset();
        ticksOnServer = 0;
        warnedAboutAnchor = false;
    }

    private static void onEndTick(Minecraft client) {
        meter.configure(config.smoothing);
        feedLatency(client);

        while (toggleKey.consumeClick()) {
            config.enabled = !config.enabled;
            config.save();
        }
        while (settingsKey.consumeClick()) {
            Platform.openSettings();
        }

        if (client.level == null) {
            ticksOnServer = 0;
            return;
        }
        ticksOnServer++;
        if (!loggedFirstReading && meter.hasReading()) {
            loggedFirstReading = true;
            LOG.info("first reading: {} ms with a {}-tick, {} TPS server",
                    String.format(java.util.Locale.ROOT, "%.1f", meter.latest()),
                    String.format(java.util.Locale.ROOT, "%.1f ms", meter.tickMillis()),
                    Math.round(1000.0f / meter.tickMillis()));
        }
        if (!warnedAboutAnchor && ticksOnServer > TICKS_BEFORE_MISSING_ANCHOR_WARNING && !meter.isAnchored()) {
            warnedAboutAnchor = true;
            LOG.warn("no time update has arrived yet; the overlay shows nothing until the server sends one");
        }
    }

    /**
     * Hands the meter the round trip time so it can take half of it off the anchor. Vanilla
     * only refreshes this on keep-alives, which is plenty 鈥?it moves slowly.
     */
    private static void feedLatency(Minecraft client) {
        if (client.getConnection() == null || client.player == null) {
            return;
        }
        PlayerInfo info = client.getConnection().getPlayerInfo(client.player.getUUID());
        if (info != null) {
            meter.setLatency(info.getLatency());
        }
    }
}
