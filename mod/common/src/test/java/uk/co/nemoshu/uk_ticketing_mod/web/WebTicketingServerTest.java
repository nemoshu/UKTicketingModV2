package uk.co.nemoshu.uk_ticketing_mod.web;

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.servlet.ServletContextHandler;
import org.eclipse.jetty.servlet.ServletHolder;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class WebTicketingServerTest {
    @Test
    void acceptsFullDeviceNumberOnGetAndPostWithOrdinaryHeaders() throws Exception {
        Server server = WebTicketingServer.createServer(new java.net.InetSocketAddress("127.0.0.1", 0));
        String path = "/admin/devices/" + "Z".repeat(32_767) + "/delete";
        ServletContextHandler context = new ServletContextHandler(ServletContextHandler.NO_SESSIONS);
        context.addServlet(new ServletHolder(new HttpServlet() {
            @Override
            protected void service(HttpServletRequest request, HttpServletResponse response) throws IOException {
                response.getWriter().write(request.getMethod() + " " + request.getRequestURI());
            }
        }), "/*");
        server.setHandler(context);
        try {
            server.start();
            ServerConnector connector = (ServerConnector) server.getConnectors()[0];
            assertEquals(65_536, connector.getConnectionFactory(org.eclipse.jetty.server.HttpConnectionFactory.class)
                    .getHttpConfiguration().getRequestHeaderSize());
            URI uri = URI.create("http://127.0.0.1:" + connector.getLocalPort() + path);
            HttpClient client = HttpClient.newHttpClient();
            for (String method : new String[]{"GET", "POST"}) {
                HttpRequest request = HttpRequest.newBuilder(uri).header("Cookie", "test=" + "a".repeat(1024))
                        .method(method, HttpRequest.BodyPublishers.noBody()).build();
                var response = client.send(request, HttpResponse.BodyHandlers.ofString());
                assertEquals(200, response.statusCode());
                assertEquals(method + " " + path, response.body());
            }
        } finally {
            server.stop();
            server.destroy();
        }
    }

    @Test
    void acceptsRepositoryConfigurationBundleAboveJettyDefaultFormLimit() throws Exception {
        String bundle = new String(
                getClass().getResourceAsStream("/v1-migrated-configuration-bundle.json").readAllBytes(),
                StandardCharsets.UTF_8
        );
        String formBody = "bundleJson=" + URLEncoder.encode(bundle, StandardCharsets.UTF_8);
        assertTrue(formBody.getBytes(StandardCharsets.UTF_8).length > 200_000);
        assertTrue(formBody.getBytes(StandardCharsets.UTF_8).length < WebTicketingServer.MAX_FORM_CONTENT_SIZE_BYTES);

        Server server = new Server(0);
        ServletContextHandler context = new ServletContextHandler(ServletContextHandler.NO_SESSIONS);
        WebTicketingServer.configureFormHandling(context);
        context.addServlet(new ServletHolder(new EchoFormLengthServlet()), "/*");
        server.setHandler(context);

        try {
            server.start();
            int port = ((ServerConnector) server.getConnectors()[0]).getLocalPort();
            HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/"))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(formBody))
                    .build();

            HttpResponse<String> response = HttpClient.newHttpClient()
                    .send(request, HttpResponse.BodyHandlers.ofString());

            assertEquals(HttpServletResponse.SC_OK, response.statusCode());
            assertEquals(Integer.toString(bundle.length()), response.body());
        } finally {
            server.stop();
            server.destroy();
        }
    }

    @Test
    void transportAdmitsAControlledApplicationOversizeForRecovery() throws Exception {
        String bundle = "a".repeat(WebTicketingServer.MAX_CONFIGURATION_IMPORT_FORM_SIZE_BYTES);
        String formBody = "bundleJson=" + bundle;
        int formSize = formBody.getBytes(StandardCharsets.UTF_8).length;
        assertTrue(formSize > WebTicketingServer.MAX_CONFIGURATION_IMPORT_FORM_SIZE_BYTES);
        assertTrue(formSize < WebTicketingServer.MAX_FORM_CONTENT_SIZE_BYTES);

        Server server = new Server(0);
        ServletContextHandler context = new ServletContextHandler(ServletContextHandler.NO_SESSIONS);
        WebTicketingServer.configureFormHandling(context);
        context.addServlet(new ServletHolder(new EchoFormLengthServlet()), "/*");
        server.setHandler(context);

        try {
            server.start();
            int port = ((ServerConnector) server.getConnectors()[0]).getLocalPort();
            HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/"))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(formBody))
                    .build();

            HttpResponse<String> response = HttpClient.newHttpClient()
                    .send(request, HttpResponse.BodyHandlers.ofString());

            assertEquals(HttpServletResponse.SC_OK, response.statusCode());
            assertEquals(Integer.toString(bundle.length()), response.body());
        } finally {
            server.stop();
            server.destroy();
        }
    }

    private static final class EchoFormLengthServlet extends HttpServlet {
        @Override
        protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
            response.getWriter().write(Integer.toString(request.getParameter("bundleJson").length()));
        }
    }
}
