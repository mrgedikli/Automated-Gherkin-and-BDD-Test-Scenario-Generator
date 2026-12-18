package edu.gtu.cse443.gherkingen.llm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.KeyStore;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The real HTTPS exchange against a server on this machine with a certificate made for the test. */
class HttpLlmServiceGatewayTest {
    @TempDir
    static Path temp;

    private static HttpsServer server;
    private static SSLContext ssl;
    private static final AtomicReference<String> authorization = new AtomicReference<>();
    private static final AtomicReference<String> received = new AtomicReference<>();

    @BeforeAll
    static void start() throws Exception {
        Path store = temp.resolve("test.p12");
        String keytool = System.getProperty("java.home") + File.separator + "bin" + File.separator + "keytool";
        Process process = new ProcessBuilder(keytool, "-genkeypair", "-keystore", store.toString(), "-storetype",
                "PKCS12", "-storepass", "changeit", "-keypass", "changeit", "-alias", "test", "-keyalg", "RSA",
                "-dname", "CN=localhost", "-ext", "SAN=dns:localhost", "-validity", "2")
                .redirectErrorStream(true).start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertEquals(0, process.waitFor(), output);
        KeyStore keys = KeyStore.getInstance("PKCS12");
        try (InputStream in = new FileInputStream(store.toFile())) {
            keys.load(in, "changeit".toCharArray());
        }
        KeyManagerFactory keyManagers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        keyManagers.init(keys, "changeit".toCharArray());
        TrustManagerFactory trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        trust.init(keys);
        ssl = SSLContext.getInstance("TLS");
        ssl.init(keyManagers.getKeyManagers(), trust.getTrustManagers(), null);
        server = HttpsServer.create(new InetSocketAddress("localhost", 0), 0);
        server.setHttpsConfigurator(new HttpsConfigurator(ssl));
        server.createContext("/", exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            received.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            String path = exchange.getRequestURI().getPath();
            if (path.equals("/slow")) {
                try {
                    Thread.sleep(1500);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            String answer = switch (path) {
                case "/garbage" -> "<html>oops";
                case "/empty" -> "{\"choices\":[]}";
                default -> "{\"choices\":[{\"message\":{\"content\":\"The system shall \\\"work\\\".\"}}]}";
            };
            byte[] body = answer.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(path.equals("/denied") ? 401 : 200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    @AfterAll
    static void stop() {
        server.stop(0);
    }

    private HttpLlmServiceGateway gateway(String path, Duration timeout) {
        LlmSettings settings = new LlmSettings(
                URI.create("https://localhost:" + server.getAddress().getPort() + path), "test-model", "KEY", timeout);
        return new HttpLlmServiceGateway(settings, "secret", HttpClient.newBuilder().sslContext(ssl).build());
    }

    @Test
    void sendsOnlyTheSentenceAndReadsTheAnswer() throws Exception {
        String answer = gateway("/v1", Duration.ofSeconds(10)).requestEarsRewrite("users want \"speed\"");
        assertEquals("The system shall \"work\".", answer);
        assertEquals("Bearer secret", authorization.get());
        JsonNode body = new ObjectMapper().readTree(received.get());
        assertEquals("test-model", body.get("model").asText());
        assertEquals("users want \"speed\"", body.at("/messages/1/content").asText());
        assertEquals(2, body.get("messages").size());
    }

    @Test
    void everyProblemIsReportedAsUnavailable() {
        for (String path : new String[] {"/denied", "/garbage", "/empty"}) {
            var error = assertThrows(LlmUnavailableException.class,
                    () -> gateway(path, Duration.ofSeconds(10)).requestEarsRewrite("x"), path);
            assertTrue(!error.getMessage().contains("secret"));
        }
        assertThrows(LlmUnavailableException.class,
                () -> gateway("/slow", Duration.ofMillis(300)).requestEarsRewrite("x"));
    }

    @Test
    void theCauseIsExplainedWithoutQuotingTheAnswer() {
        var denied = assertThrows(LlmUnavailableException.class,
                () -> gateway("/denied", Duration.ofSeconds(10)).requestEarsRewrite("x"));
        assertTrue(denied.getMessage().contains("HTTP 401") && denied.getMessage().contains("key was refused"),
                denied.getMessage());
        var slow = assertThrows(LlmUnavailableException.class,
                () -> gateway("/slow", Duration.ofMillis(300)).requestEarsRewrite("x"));
        assertTrue(slow.getMessage().startsWith("no answer within"), slow.getMessage());
        assertTrue(!slow.getMessage().contains("secret"));
    }

    @Test
    void plainHttpIsRefused() {
        LlmSettings settings = new LlmSettings(URI.create("http://localhost/v1"), "m", "KEY", Duration.ofSeconds(1));
        assertThrows(IllegalArgumentException.class, () -> new HttpLlmServiceGateway(settings, "secret"));
    }
}
