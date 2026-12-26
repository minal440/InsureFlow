package com.insureflow.portal;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The application under test: an InsureFlow policy portal with a web UI and a REST API,
 * built on the JDK's HttpServer so it starts in milliseconds inside the test suite.
 *
 * API
 *   POST   /api/auth/login        {"username","password"} -> 200 {"token"} | 401
 *   GET    /api/policies          list (Bearer token required)
 *   GET    /api/policies/{id}     one policy | 404
 *   POST   /api/policies          {"holder","type","premium"} -> 201 | 400 {"errors":[...]}
 *   DELETE /api/policies/{id}     204 | 404
 *   POST   /api/test/reset        restores seed data (test data management)
 */
public class PortalServer {

    private static final Map<String, String> USERS = Map.of("agent", "Agent@123");

    private final PolicyStore store = new PolicyStore();
    private final Set<String> tokens = ConcurrentHashMap.newKeySet();
    private final HttpServer server;

    public PortalServer(int port) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/api/", this::handleApi);
        server.createContext("/", this::handleStatic);
    }

    public void start() {
        server.start();
    }

    public void stop() {
        server.stop(0);
    }

    public int port() {
        return server.getAddress().getPort();
    }

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        PortalServer s = new PortalServer(port);
        s.start();
        System.out.println("InsureFlow portal running at http://localhost:" + s.port()
                + "  (login: agent / Agent@123)");
    }

    // ---------------------------------------------------------------- API

    private void handleApi(HttpExchange ex) throws IOException {
        try {
            String method = ex.getRequestMethod();
            String path = ex.getRequestURI().getPath();

            if (path.equals("/api/auth/login") && method.equals("POST")) {
                login(ex);
                return;
            }
            if (path.equals("/api/test/reset") && method.equals("POST")) {
                store.reset();
                tokens.clear();
                send(ex, 204, null);
                return;
            }
            if (path.equals("/api/policies") || path.startsWith("/api/policies/")) {
                if (!authorised(ex)) {
                    send(ex, 401, Map.of("error", "missing or invalid token"));
                    return;
                }
                String id = path.length() > "/api/policies/".length()
                        ? path.substring("/api/policies/".length()) : null;
                policies(ex, method, id);
                return;
            }
            send(ex, 404, Map.of("error", "not found"));
        } catch (IllegalArgumentException bad) {
            send(ex, 400, Map.of("errors", List.of("malformed JSON: " + bad.getMessage())));
        } catch (RuntimeException unexpected) {
            send(ex, 500, Map.of("error", "internal error"));
        }
    }

    private void login(HttpExchange ex) throws IOException {
        Map<String, Object> body = Json.parseObject(readBody(ex));
        Object user = body.get("username");
        Object pass = body.get("password");
        if (user instanceof String u && pass instanceof String p && p.equals(USERS.get(u))) {
            String token = UUID.randomUUID().toString();
            tokens.add(token);
            send(ex, 200, Map.of("token", token, "username", u));
        } else {
            send(ex, 401, Map.of("error", "invalid username or password"));
        }
    }

    private void policies(HttpExchange ex, String method, String id) throws IOException {
        if (id == null) {
            switch (method) {
                case "GET" -> send(ex, 200, store.all().stream().map(PolicyStore.Policy::toMap).toList());
                case "POST" -> {
                    Map<String, Object> body = Json.parseObject(readBody(ex));
                    List<String> errors = PolicyStore.validate(body);
                    if (!errors.isEmpty()) {
                        send(ex, 400, Map.of("errors", errors));
                        return;
                    }
                    PolicyStore.Policy p = store.add((String) body.get("holder"),
                            (String) body.get("type"), (Double) body.get("premium"));
                    ex.getResponseHeaders().set("Location", "/api/policies/" + p.id());
                    send(ex, 201, p.toMap());
                }
                default -> send(ex, 405, Map.of("error", "method not allowed"));
            }
            return;
        }
        switch (method) {
            case "GET" -> store.find(id).ifPresentOrElse(
                    p -> sendQuietly(ex, 200, p.toMap()),
                    () -> sendQuietly(ex, 404, Map.of("error", "policy " + id + " not found")));
            case "DELETE" -> {
                if (store.delete(id)) {
                    send(ex, 204, null);
                } else {
                    send(ex, 404, Map.of("error", "policy " + id + " not found"));
                }
            }
            default -> send(ex, 405, Map.of("error", "method not allowed"));
        }
    }

    private boolean authorised(HttpExchange ex) {
        String header = ex.getRequestHeaders().getFirst("Authorization");
        return header != null && header.startsWith("Bearer ")
                && tokens.contains(header.substring("Bearer ".length()));
    }

    // ------------------------------------------------------------- static

    private void handleStatic(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        if (path.equals("/")) {
            path = "/login.html";
        }
        if (path.contains("..")) {
            send(ex, 400, Map.of("error", "bad path"));
            return;
        }
        try (InputStream in = PortalServer.class.getResourceAsStream("/web" + path)) {
            if (in == null) {
                send(ex, 404, Map.of("error", "not found"));
                return;
            }
            byte[] bytes = in.readAllBytes();
            String type = path.endsWith(".css") ? "text/css"
                    : path.endsWith(".js") ? "application/javascript" : "text/html";
            ex.getResponseHeaders().set("Content-Type", type + "; charset=utf-8");
            ex.sendResponseHeaders(200, bytes.length);
            try (OutputStream out = ex.getResponseBody()) {
                out.write(bytes);
            }
        }
    }

    // ------------------------------------------------------------ helpers

    private static String readBody(HttpExchange ex) throws IOException {
        try (InputStream in = ex.getRequestBody()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static void sendQuietly(HttpExchange ex, int status, Object body) {
        try {
            send(ex, status, body);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private static void send(HttpExchange ex, int status, Object body) throws IOException {
        if (body == null) {
            ex.sendResponseHeaders(status, -1);
            ex.close();
            return;
        }
        byte[] bytes = Json.write(body).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(bytes);
        }
    }
}
