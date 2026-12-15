package edu.gtu.cse443.gherkingen.jira;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A Jira on this computer for the tests: it speaks the parts of the REST interface that the generator
 * uses and records what it receives, so the tests run real HTTP requests without any real Jira.
 */
public final class FakeJira implements AutoCloseable {
    /** One request as the server saw it. */
    public record Seen(String method, String path, String authorization, String atlassianToken, String body) {}

    public final List<Seen> requests = new ArrayList<>();
    private final Map<String, JiraIssue> issues = new LinkedHashMap<>();
    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpServer server;
    private String expectedAuthorization;

    public FakeJira(String expectedAuthorization) throws IOException {
        this.expectedAuthorization = expectedAuthorization;
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", this::handle);
        server.start();
    }

    public URI url() {
        return URI.create("http://127.0.0.1:" + server.getAddress().getPort());
    }

    public FakeJira with(JiraIssue issue) {
        issues.put(issue.key(), issue);
        return this;
    }

    public List<Seen> seen(String method, String pathStart) {
        return requests.stream().filter(r -> r.method().equals(method) && r.path().startsWith(pathStart)).toList();
    }

    @Override
    public void close() {
        server.stop(0);
    }

    private void handle(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();
        String authorization = exchange.getRequestHeaders().getFirst("Authorization");
        synchronized (requests) {
            requests.add(new Seen(method, exchange.getRequestURI().toString(), authorization,
                    exchange.getRequestHeaders().getFirst("X-Atlassian-Token"), body));
        }
        if (expectedAuthorization != null && !expectedAuthorization.equals(authorization)) {
            reply(exchange, 401, "{}");
            return;
        }
        if (method.equals("GET") && path.startsWith("/rest/api/2/issue/")) {
            JiraIssue issue = issues.get(path.substring("/rest/api/2/issue/".length()));
            if (issue == null) reply(exchange, 404, "{\"errorMessages\":[\"Issue does not exist\"]}");
            else reply(exchange, 200, issueJson(issue).toString());
        } else if (method.equals("POST") && path.equals("/rest/api/2/search/jql")) {
            search(exchange, body, true);
        } else if (method.equals("POST") && path.equals("/rest/api/2/search")) {
            search(exchange, body, false);
        } else if (method.equals("POST") && path.endsWith("/attachments")) {
            reply(exchange, issues.containsKey(key(path)) ? 200 : 404, "[{\"id\":\"1\"}]");
        } else if (method.equals("POST") && path.endsWith("/comment")) {
            reply(exchange, issues.containsKey(key(path)) ? 201 : 404, "{\"id\":\"2\"}");
        } else {
            reply(exchange, 404, "{}");
        }
    }

    private static String key(String path) {
        String[] parts = path.split("/");
        return parts[parts.length - 2];
    }

    private void search(HttpExchange exchange, String body, boolean cloud) throws IOException {
        JsonNode request = mapper.readTree(body);
        String jql = request.path("jql").asText();
        if (jql.contains("bad")) {
            reply(exchange, 400, "{\"errorMessages\":[\"Error in the JQL Query: unknown field 'bad'.\"]}");
            return;
        }
        List<JiraIssue> found = issues.values().stream()
                .filter(issue -> !jql.startsWith("project = ") || issue.key().startsWith(jql.substring(10).strip() + "-"))
                .toList();
        int size = request.path("maxResults").asInt(50);
        int from = cloud ? request.path("nextPageToken").asInt(0) : request.path("startAt").asInt(0);
        int to = Math.min(found.size(), from + size);
        ArrayNode page = mapper.createArrayNode();
        found.subList(from, to).forEach(issue -> page.add(issueJson(issue)));
        ObjectNode answer = mapper.createObjectNode();
        answer.set("issues", page);
        if (cloud) {
            answer.put("isLast", to >= found.size());
            if (to < found.size()) answer.put("nextPageToken", String.valueOf(to));
        } else {
            answer.put("startAt", from).put("total", found.size());
        }
        reply(exchange, 200, answer.toString());
    }

    private ObjectNode issueJson(JiraIssue issue) {
        ObjectNode result = mapper.createObjectNode().put("key", issue.key());
        ObjectNode fields = result.putObject("fields");
        fields.put("summary", issue.summary());
        if (!issue.description().isEmpty()) fields.put("description", issue.description());
        fields.putObject("issuetype").put("name", issue.type());
        if (!issue.parent().isEmpty()) fields.putObject("parent").putObject("fields").put("summary", issue.parent());
        return result;
    }

    private void reply(HttpExchange exchange, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }
}
