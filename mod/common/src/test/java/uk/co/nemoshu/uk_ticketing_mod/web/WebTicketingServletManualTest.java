package uk.co.nemoshu.uk_ticketing_mod.web;

import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintWriter;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class WebTicketingServletManualTest {
    private final WebTicketingServlet servlet = new WebTicketingServlet(null);

    @Test
    void redirectsManualRootToTrailingSlash() throws Exception {
        CapturedResponse response = get("/manual");

        assertEquals(HttpServletResponse.SC_SEE_OTHER, response.status);
        assertEquals("/manual/", response.headers.get("Location"));
    }

    @Test
    void servesOnlyAllowListedPackagedManualResources() throws Exception {
        CapturedResponse index = get("/manual/");
        CapturedResponse style = get("/manual/style.css");
        CapturedResponse script = get("/manual/manual.js");
        CapturedResponse manifest = get("/manual/manifest.sha256");
        CapturedResponse traversal = get("/manual/../fabric.mod.json");

        assertEquals("text/html; charset=UTF-8", index.contentType);
        assertTrue(index.body().contains("id=\"manual-search\""));
        assertEquals("text/css; charset=UTF-8", style.contentType);
        assertTrue(style.body().contains(".layout"));
        assertEquals("application/javascript; charset=UTF-8", script.contentType);
        assertTrue(script.body().contains("manual-search-data"));
        assertEquals(HttpServletResponse.SC_NOT_FOUND, manifest.status);
        assertEquals(HttpServletResponse.SC_NOT_FOUND, traversal.status);
    }

    private CapturedResponse get(String path) throws Exception {
        CapturedResponse response = new CapturedResponse();
        servlet.doGet(request(path), response.proxy());
        return response;
    }

    private static HttpServletRequest request(String path) {
        return (HttpServletRequest) Proxy.newProxyInstance(
                HttpServletRequest.class.getClassLoader(),
                new Class<?>[]{HttpServletRequest.class},
                (proxy, method, arguments) -> switch (method.getName()) {
                    case "getPathInfo", "getServletPath" -> path;
                    case "getContextPath" -> "";
                    default -> defaultValue(method.getReturnType());
                }
        );
    }

    private static Object defaultValue(Class<?> type) {
        if (!type.isPrimitive()) {
            return null;
        }
        if (type == boolean.class) {
            return false;
        }
        if (type == char.class) {
            return '\0';
        }
        return 0;
    }

    private static final class CapturedResponse {
        private final ByteArrayOutputStream body = new ByteArrayOutputStream();
        private final PrintWriter writer = new PrintWriter(body, true, StandardCharsets.UTF_8);
        private final Map<String, String> headers = new HashMap<>();
        private int status = HttpServletResponse.SC_OK;
        private String contentType = "";

        private HttpServletResponse proxy() {
            ServletOutputStream outputStream = new ServletOutputStream() {
                @Override
                public boolean isReady() {
                    return true;
                }

                @Override
                public void setWriteListener(WriteListener writeListener) {
                }

                @Override
                public void write(int value) {
                    body.write(value);
                }
            };
            return (HttpServletResponse) Proxy.newProxyInstance(
                    HttpServletResponse.class.getClassLoader(),
                    new Class<?>[]{HttpServletResponse.class},
                    (proxy, method, arguments) -> {
                        switch (method.getName()) {
                            case "getWriter" -> {
                                return writer;
                            }
                            case "getOutputStream" -> {
                                return outputStream;
                            }
                            case "setStatus" -> status = (int) arguments[0];
                            case "sendError" -> status = (int) arguments[0];
                            case "setContentType" -> contentType = (String) arguments[0];
                            case "setHeader", "addHeader" -> headers.put((String) arguments[0], (String) arguments[1]);
                            default -> {
                                return defaultValue(method.getReturnType());
                            }
                        }
                        return null;
                    }
            );
        }

        private String body() {
            writer.flush();
            return body.toString(StandardCharsets.UTF_8);
        }
    }
}
