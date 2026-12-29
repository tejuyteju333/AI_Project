package web;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.Properties;

/**
 * Plain-Java HTTPS email client for Brevo's API (POST https://api.brevo.com/v3/smtp/email)
 * with environment-variable configuration and offline console fallback.
 */
public class MailService {
    private static final String BREVO_ENDPOINT = "https://api.brevo.com/v3/smtp/email";

    private final Path propertiesPath;
    private final HttpClient httpClient;

    public MailService() {
        this(Paths.get(DataStore.resolveDataDir(), "email.properties").toString());
    }

    public MailService(String propertiesFile) {
        this.propertiesPath = Paths.get(propertiesFile);
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    /** Resolves config with priority: Environment Variable -> optional properties file -> defaultValue. */
    private String getConfig(Properties props, String envKey, String propKey, String defaultValue) {
        String envVal = System.getenv(envKey);
        if (envVal != null && !envVal.isBlank()) {
            return envVal.trim();
        }
        if (props != null && propKey != null) {
            String propVal = props.getProperty(propKey, "").trim();
            if (!propVal.isEmpty()) {
                return propVal;
            }
        }
        return defaultValue;
    }

    public String getBaseUrl() {
        String url = getConfig(loadProperties(), "BASE_URL", "base.url", "http://localhost:8080");
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    public boolean isConfigured() {
        String apiKey = System.getenv("BREVO_API_KEY");
        String mailFrom = System.getenv("MAIL_FROM");
        return apiKey != null && !apiKey.isBlank()
                && mailFrom != null && !mailFrom.isBlank();
    }

    /** Sends an email on a background thread; falls back to console output if unconfigured or failing. */
    public void sendAsync(String toEmail, String subject, String body, String devFallbackNote) {
        Thread worker = new Thread(() -> {
            try {
                if (!isConfigured()) {
                    System.out.println("DEV MODE: " + devFallbackNote);
                    return;
                }
                sendBrevoEmail(toEmail, subject, body);
            } catch (Exception e) {
                System.err.println("Mail send failed (" + e.getMessage() + "). Falling back to console:");
                System.out.println("DEV MODE: " + devFallbackNote);
            }
        }, "mail-sender");
        worker.setDaemon(true);
        worker.start();
    }

    private void sendBrevoEmail(String toEmail, String subject, String body)
            throws IOException, InterruptedException {
        Properties props = loadProperties();
        String apiKey = System.getenv("BREVO_API_KEY").trim();
        String mailFrom = System.getenv("MAIL_FROM").trim();
        String fromName = getConfig(props, "FROM_NAME", "from.name", "CourseAI Recommender");

        String payload = buildBrevoPayload(fromName, mailFrom, toEmail, subject, body);
        HttpRequest request = HttpRequest.newBuilder(URI.create(BREVO_ENDPOINT))
                .timeout(Duration.ofSeconds(15))
                .header("accept", "application/json")
                .header("content-type", "application/json")
                .header("api-key", apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        int status = response.statusCode();
        if (status < 200 || status >= 300) {
            System.err.println("Brevo API error: status=" + status + ", response=" + response.body());
            throw new IOException("Brevo API returned HTTP " + status);
        }
    }

    public static String buildBrevoPayload(String fromName, String mailFrom, String toEmail,
                                           String subject, String body) {
        return "{"
                + "\"sender\":{\"name\":\"" + escapeJson(fromName) + "\",\"email\":\"" + escapeJson(mailFrom) + "\"},"
                + "\"to\":[{\"email\":\"" + escapeJson(toEmail) + "\"}],"
                + "\"subject\":\"" + escapeJson(subject) + "\","
                + "\"textContent\":\"" + escapeJson(body) + "\""
                + "}";
    }

    /** Escapes backslashes, quotes, and control characters for valid JSON strings. */
    public static String escapeJson(String input) {
        if (input == null) return "";
        StringBuilder sb = new StringBuilder(input.length() + 16);
        for (int i = 0; i < input.length(); i++) {
            char ch = input.charAt(i);
            switch (ch) {
                case '\\': sb.append("\\\\"); break;
                case '"':  sb.append("\\\""); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                default:
                    if (ch < 0x20) {
                        sb.append(String.format("\\u%04x", (int) ch));
                    } else {
                        sb.append(ch);
                    }
                    break;
            }
        }
        return sb.toString();
    }

    private Properties loadProperties() {
        if (!Files.exists(propertiesPath)) return null;
        Properties props = new Properties();
        try (var reader = Files.newBufferedReader(propertiesPath, StandardCharsets.UTF_8)) {
            props.load(reader);
            return props;
        } catch (IOException e) {
            return null;
        }
    }
}
