package uk.co.nemoshu.uk_ticketing_mod.web;

import uk.co.nemoshu.uk_ticketing_mod.web.service.WebTicketingServices;
import org.eclipse.jetty.server.HttpConnectionFactory;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.servlet.ServletContextHandler;
import org.eclipse.jetty.servlet.ServletHolder;

import java.net.InetSocketAddress;

public final class WebTicketingServer {
    static final int MAX_CONFIGURATION_IMPORT_FORM_SIZE_BYTES = 4 * 1024 * 1024;
    static final int MAX_FORM_CONTENT_SIZE_BYTES = 8 * 1024 * 1024;

    private final WebTicketingServices services;
    private Server server;
    private WebConfig config;

    public WebTicketingServer(WebTicketingServices services) {
        this.services = services;
    }

    public synchronized StartResult start() throws Exception {
        if (server != null && server.isStarted()) {
            return StartResult.started(config);
        }
        config = services.configRepository().load();
        if (!config.enabled()) {
            return StartResult.disabled(config);
        }
        server = createServer(new InetSocketAddress(config.host(), config.port()));
        ServletContextHandler context = new ServletContextHandler(ServletContextHandler.NO_SESSIONS);
        context.setContextPath("/");
        configureFormHandling(context);
        context.addServlet(new ServletHolder(new WebTicketingServlet(services)), "/*");
        server.setHandler(context);
        server.start();
        return StartResult.started(config);
    }

    public synchronized void stop() throws Exception {
        if (server == null) {
            return;
        }
        server.stop();
        server.destroy();
        server = null;
    }

    public synchronized boolean isStarted() {
        return server != null && server.isStarted();
    }

    static Server createServer(InetSocketAddress address) {
        Server server = new Server(address);
        // Jetty includes the request line. Leave space for headers alongside a full device number.
        ServerConnector connector = (ServerConnector) server.getConnectors()[0];
        connector.getConnectionFactory(HttpConnectionFactory.class).getHttpConfiguration()
                .setRequestHeaderSize(64 * 1024);
        return server;
    }

    static void configureFormHandling(ServletContextHandler context) {
        context.setMaxFormContentSize(MAX_FORM_CONTENT_SIZE_BYTES);
    }

    public record StartResult(boolean started, WebConfig config) {
        public static StartResult started(WebConfig config) {
            return new StartResult(true, config);
        }

        public static StartResult disabled(WebConfig config) {
            return new StartResult(false, config);
        }

        public String url() {
            if (config == null) {
                return "";
            }
            return "http://" + config.host() + ":" + config.port() + config.basePath();
        }
    }
}
