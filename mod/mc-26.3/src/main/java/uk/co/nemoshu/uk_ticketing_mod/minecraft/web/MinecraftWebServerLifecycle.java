package uk.co.nemoshu.uk_ticketing_mod.minecraft.web;

import uk.co.nemoshu.uk_ticketing_mod.UKTicketingMod;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.ServerTicketingServices;
import uk.co.nemoshu.uk_ticketing_mod.web.WebTicketingServer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;

import java.util.WeakHashMap;

public final class MinecraftWebServerLifecycle {
    private static final WeakHashMap<MinecraftServer, WebTicketingServer> WEB_SERVERS = new WeakHashMap<>();

    private MinecraftWebServerLifecycle() {
    }

    public static void register() {
        ServerLifecycleEvents.SERVER_STARTED.register(MinecraftWebServerLifecycle::start);
        ServerLifecycleEvents.SERVER_STOPPING.register(MinecraftWebServerLifecycle::stop);
    }

    private static synchronized void start(MinecraftServer server) {
        WebTicketingServer webServer = new WebTicketingServer(ServerTicketingServices.forServer(server).webServices());
        try {
            WebTicketingServer.StartResult result = webServer.start();
            WEB_SERVERS.put(server, webServer);
            if (result.started()) {
                UKTicketingMod.LOGGER.info("UK Ticketing web server listening at {}", result.url());
            } else {
                UKTicketingMod.LOGGER.info("UK Ticketing web server is disabled by config.");
            }
        } catch (Exception exception) {
            UKTicketingMod.LOGGER.warn("UK Ticketing web server did not start; Minecraft server will continue.", exception);
        }
    }

    private static synchronized void stop(MinecraftServer server) {
        WebTicketingServer webServer = WEB_SERVERS.remove(server);
        if (webServer == null) {
            return;
        }
        try {
            webServer.stop();
            UKTicketingMod.LOGGER.info("UK Ticketing web server stopped.");
        } catch (Exception exception) {
            UKTicketingMod.LOGGER.warn("UK Ticketing web server failed to stop cleanly.", exception);
        }
    }
}
