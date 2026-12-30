package web;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Embedded HTTP server entry point binding to 0.0.0.0 on PORT (default 8080).
 */
public class WebServer {
    private final HttpServer server;
    private final ExecutorService executor;
    private final DataStore dataStore;
    private final AuthService authService;
    private final SessionManager sessionManager;
    private final MailService mailService;

    public WebServer(int port, DataStore dataStore) throws IOException {
        this(port, dataStore, new MailService());
    }

    public WebServer(int port, DataStore dataStore, MailService mailService) throws IOException {
        this.dataStore = dataStore;
        this.dataStore.initialize();
        this.authService = new AuthService(this.dataStore);
        this.sessionManager = new SessionManager();
        this.mailService = mailService;

        boolean seeded = this.authService.seedAdminIfMissing();
        String adminEmail = this.dataStore.getUsers().stream()
                .filter(User::isAdmin).map(User::getEmail).findFirst().orElse("admin@group15.com");
        String envAdminPass = System.getenv("ADMIN_PASSWORD");
        boolean customAdminPass = envAdminPass != null && !envAdminPass.isBlank();
        if (customAdminPass) {
            System.out.println((seeded ? "Seeded" : "Loaded")
                    + " admin account -> " + adminEmail + " (password configured via ADMIN_PASSWORD)");
        } else {
            System.out.println((seeded ? "Seeded" : "Loaded") + " admin account -> " + adminEmail);
        }

        this.server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        PublicHandler publicHandler = new PublicHandler(authService, sessionManager, mailService);
        StudentHandler studentHandler = new StudentHandler(dataStore, sessionManager);
        AssessmentHandler assessmentHandler = new AssessmentHandler(dataStore, sessionManager);
        AdminHandler adminHandler = new AdminHandler(dataStore, authService, sessionManager);

        server.createContext("/health", exchange -> {
            byte[] body = "OK".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=UTF-8");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        });

        server.createContext("/", publicHandler);
        server.createContext("/login", publicHandler);
        server.createContext("/register", publicHandler);
        server.createContext("/logout", publicHandler);
        server.createContext("/student/login", publicHandler);
        server.createContext("/student/register", publicHandler);
        server.createContext("/student/forgot", publicHandler);
        server.createContext("/student/reset", publicHandler);
        server.createContext("/admin/login", publicHandler);

        server.createContext("/courses", studentHandler);
        server.createContext("/rules", studentHandler);
        server.createContext("/student", studentHandler);
        server.createContext("/student/assess", assessmentHandler);
        server.createContext("/student/skills-form", assessmentHandler);
        server.createContext("/admin", adminHandler);

        this.executor = Executors.newFixedThreadPool(8);
        server.setExecutor(this.executor);
    }

    public void start() {
        server.start();
    }

    public void stop() {
        server.stop(0);
        executor.shutdownNow();
    }

    public int getPort() {
        return server.getAddress().getPort();
    }

    public AuthService getAuthService() { return authService; }
    public SessionManager getSessionManager() { return sessionManager; }
    public DataStore getDataStore() { return dataStore; }
    public MailService getMailService() { return mailService; }

    public static int resolvePort() {
        String envPort = System.getenv("PORT");
        if (envPort != null && !envPort.isBlank()) {
            try {
                int parsed = Integer.parseInt(envPort.trim());
                if (parsed > 0 && parsed <= 65535) {
                    return parsed;
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return 8080;
    }

    public static void main(String[] args) throws IOException {
        int port = resolvePort();
        WebServer webServer = new WebServer(port, new DataStore());
        webServer.start();
        System.out.println("Course Recommender Web Server running at http://0.0.0.0:" + port);
    }
}
