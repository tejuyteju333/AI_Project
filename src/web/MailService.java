package web;

import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.Properties;

/**
 * Plain-Java SSL SMTP client (port 465, AUTH LOGIN) with env-var overrides and offline console fallback.
 */
public class MailService {
    private final Path propertiesPath;

    public MailService() {
        this(Paths.get(DataStore.resolveDataDir(), "email.properties").toString());
    }

    public MailService(String propertiesFile) {
        this.propertiesPath = Paths.get(propertiesFile);
    }

    /** Resolves config with priority: Environment Variable -> email.properties -> defaultValue. */
    private String getConfig(Properties props, String envKey, String propKey, String defaultValue) {
        String envVal = System.getenv(envKey);
        if (envVal != null && !envVal.isBlank()) {
            return envVal.trim();
        }
        if (props != null) {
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
        Properties props = loadProperties();
        String user = getConfig(props, "SMTP_USERNAME", "smtp.username", "");
        String pass = getConfig(props, "SMTP_PASSWORD", "smtp.password", "");
        return !user.isEmpty() && !pass.isEmpty()
                && !user.contains("your.email") && !pass.contains("your-16-char");
    }

    /** Sends an email on a background thread; falls back to console output if unconfigured or failing. */
    public void sendAsync(String toEmail, String subject, String body, String devFallbackNote) {
        Thread worker = new Thread(() -> {
            try {
                if (!isConfigured()) {
                    System.out.println("DEV MODE: " + devFallbackNote);
                    return;
                }
                sendSmtpEmail(toEmail, subject, body);
            } catch (Exception e) {
                System.err.println("Mail send failed (" + e.getMessage() + "). Falling back to console:");
                System.out.println("DEV MODE: " + devFallbackNote);
            }
        }, "mail-sender");
        worker.setDaemon(true);
        worker.start();
    }

    private void sendSmtpEmail(String toEmail, String subject, String body) throws IOException {
        Properties props = loadProperties();
        String host = getConfig(props, "SMTP_HOST", "smtp.host", "smtp.gmail.com");
        int port = Integer.parseInt(getConfig(props, "SMTP_PORT", "smtp.port", "465"));
        String username = getConfig(props, "SMTP_USERNAME", "smtp.username", "");
        String password = getConfig(props, "SMTP_PASSWORD", "smtp.password", "");
        String fromName = getConfig(props, "FROM_NAME", "from.name", "CourseAI Recommender");

        if (username.isEmpty() || password.isEmpty()) {
            throw new IOException("SMTP credentials not configured");
        }

        SSLSocketFactory factory = (SSLSocketFactory) SSLSocketFactory.getDefault();
        try (SSLSocket socket = (SSLSocket) factory.createSocket(host, port)) {
            socket.setSoTimeout(10000);
            BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));

            expectCode(reader, 220);
            sendCommand(writer, reader, "EHLO localhost", 250);
            sendCommand(writer, reader, "AUTH LOGIN", 334);
            sendCommand(writer, reader, encodeB64(username), 334);
            sendCommand(writer, reader, encodeB64(password), 235);
            sendCommand(writer, reader, "MAIL FROM:<" + username + ">", 250);
            sendCommand(writer, reader, "RCPT TO:<" + toEmail + ">", 250);
            sendCommand(writer, reader, "DATA", 354);

            String dateHeader = DateTimeFormatter.RFC_1123_DATE_TIME.format(ZonedDateTime.now());
            StringBuilder msg = new StringBuilder();
            msg.append("From: ").append(fromName).append(" <").append(username).append(">\r\n");
            msg.append("To: <").append(toEmail).append(">\r\n");
            msg.append("Subject: ").append(subject).append("\r\n");
            msg.append("Date: ").append(dateHeader).append("\r\n");
            msg.append("MIME-Version: 1.0\r\n");
            msg.append("Content-Type: text/plain; charset=UTF-8\r\n\r\n");
            msg.append(body.replace("\n.", "\n..")).append("\r\n.\r\n");

            writer.write(msg.toString());
            writer.flush();
            expectCode(reader, 250);
            sendCommand(writer, reader, "QUIT", 221);
        }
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

    private static String encodeB64(String s) {
        return Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8));
    }

    private static void sendCommand(BufferedWriter writer, BufferedReader reader,
                                    String cmd, int expectedCode) throws IOException {
        writer.write(cmd + "\r\n");
        writer.flush();
        expectCode(reader, expectedCode);
    }

    private static void expectCode(BufferedReader reader, int expectedCode) throws IOException {
        String line;
        String lastLine = null;
        while ((line = reader.readLine()) != null) {
            lastLine = line;
            if (line.length() < 4 || line.charAt(3) != '-') {
                break;
            }
        }
        if (lastLine == null || !lastLine.startsWith(String.valueOf(expectedCode))) {
            throw new IOException("Unexpected SMTP response: " + lastLine);
        }
    }
}
