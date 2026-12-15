package edu.gtu.cse443.gherkingen.jira;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Talks to the REST interface (version 2) of Jira Cloud, Server or Data Center. The token goes into the
 * request header only; it is never part of a message, a log line or an address.
 */
public final class HttpJiraGateway implements JiraGateway {
    /** More issues than this are refused so that a careless query does not read a whole Jira. */
    static final int MAXIMUM_ISSUES = 500;
    private static final int PAGE = 100;
    private static final Pattern KEY = Pattern.compile("[A-Z][A-Z0-9_]*-\\d+");
    private static final String FIELDS = "summary,description,issuetype,parent";

    private final JiraSettings settings;
    private final String authorization;
    private final HttpClient client;
    private final ObjectMapper mapper = new ObjectMapper();

    public HttpJiraGateway(JiraSettings settings, String token) {
        this(settings, token, HttpClient.newBuilder().connectTimeout(settings.timeout()).build());
    }

    HttpJiraGateway(JiraSettings settings, String token, HttpClient client) {
        String scheme = settings.url().getScheme();
        if (!"https".equalsIgnoreCase(scheme) && !(settings.isLocal() && "http".equalsIgnoreCase(scheme))) {
            throw new IllegalArgumentException("the Jira address must use https: " + settings.url());
        }
        Objects.requireNonNull(token, "token");
        this.settings = settings;
        this.authorization = settings.user().isEmpty() ? "Bearer " + token
                : "Basic " + Base64.getEncoder().encodeToString(
                        (settings.user() + ":" + token).getBytes(StandardCharsets.UTF_8));
        this.client = client;
    }

    @Override
    public List<JiraIssue> search(String jql) throws JiraUnavailableException {
        if (jql == null || jql.isBlank()) throw new JiraUnavailableException("the query is empty");
        List<JiraIssue> found = new ArrayList<>();
        String nextToken = null;
        int start = 0;
        while (true) {
            ObjectNode body = mapper.createObjectNode();
            body.put("jql", jql);
            body.put("maxResults", PAGE);
            body.set("fields", mapper.createArrayNode().add("summary").add("description")
                    .add("issuetype").add("parent"));
            boolean cloud = settings.flavor() == JiraSettings.Flavor.CLOUD;
            if (cloud && nextToken != null) body.put("nextPageToken", nextToken);
            if (!cloud) body.put("startAt", start);
            JsonNode answer = send(post(cloud ? "/rest/api/2/search/jql" : "/rest/api/2/search", body.toString(),
                    "application/json"));
            JsonNode issues = answer.path("issues");
            for (JsonNode issue : issues) found.add(read(issue));
            if (found.size() > MAXIMUM_ISSUES) {
                throw new JiraUnavailableException("the query finds more than " + MAXIMUM_ISSUES
                        + " issues; narrow it down");
            }
            if (cloud) {
                nextToken = answer.path("nextPageToken").asText("");
                if (nextToken.isEmpty() || answer.path("isLast").asBoolean(false) || issues.isEmpty()) break;
            } else {
                start += issues.size();
                if (issues.isEmpty() || start >= answer.path("total").asInt(0)) break;
            }
        }
        return List.copyOf(found);
    }

    @Override
    public JiraIssue issue(String key) throws JiraUnavailableException {
        checkKey(key);
        HttpRequest request = request("/rest/api/2/issue/" + key + "?fields=" + FIELDS).GET().build();
        return read(send(request));
    }

    @Override
    public void attach(String key, String fileName, String content) throws JiraUnavailableException {
        checkKey(key);
        String boundary = "gherkingen-" + UUID.randomUUID();
        String safeName = fileName.replaceAll("[\"\\r\\n\\\\]", "_");
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        write(body, "--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\""
                + safeName + "\"\r\nContent-Type: text/plain; charset=UTF-8\r\n\r\n");
        body.writeBytes(content.getBytes(StandardCharsets.UTF_8));
        write(body, "\r\n--" + boundary + "--\r\n");
        HttpRequest request = request("/rest/api/2/issue/" + key + "/attachments")
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                // Jira refuses an upload without this header (protection against forged requests).
                .header("X-Atlassian-Token", "no-check")
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())).build();
        send(request);
    }

    @Override
    public void comment(String key, String text) throws JiraUnavailableException {
        checkKey(key);
        ObjectNode body = mapper.createObjectNode();
        body.put("body", text);
        send(post("/rest/api/2/issue/" + key + "/comment", body.toString(), "application/json"));
    }

    private static void checkKey(String key) throws JiraUnavailableException {
        if (key == null || !KEY.matcher(key).matches()) {
            throw new JiraUnavailableException("\"" + key + "\" is not an issue key such as SHOP-12");
        }
    }

    private static void write(ByteArrayOutputStream stream, String text) {
        stream.writeBytes(text.getBytes(StandardCharsets.UTF_8));
    }

    private HttpRequest post(String path, String json, String contentType) {
        return request(path).header("Content-Type", contentType)
                .POST(HttpRequest.BodyPublishers.ofString(json)).build();
    }

    private HttpRequest.Builder request(String path) {
        String base = settings.url().toString().replaceAll("/+$", "");
        return HttpRequest.newBuilder(URI.create(base + path)).timeout(settings.timeout())
                .header("Authorization", authorization).header("Accept", "application/json");
    }

    private JsonNode send(HttpRequest request) throws JiraUnavailableException {
        try {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            int status = response.statusCode();
            if (status >= 200 && status < 300) {
                return response.body().isBlank() ? mapper.createObjectNode() : mapper.readTree(response.body());
            }
            throw new JiraUnavailableException(explain(status, response.body()));
        } catch (IOException e) {
            // The class only: a message could quote parts of the request.
            throw new JiraUnavailableException("no usable answer (" + e.getClass().getSimpleName() + ")");
        } catch (IllegalArgumentException e) {
            throw new JiraUnavailableException("the request could not be built");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new JiraUnavailableException("interrupted");
        }
    }

    private String explain(int status, String body) {
        return switch (status) {
            case 401 -> "Jira refused the login (HTTP 401); check the user and the token";
            case 403 -> "Jira refused the access (HTTP 403); the account may lack the permission";
            case 404 -> "Jira does not know this issue or address (HTTP 404)";
            case 400 -> "Jira rejected the request (HTTP 400)" + reason(body);
            case 429 -> "Jira asks to wait before the next request (HTTP 429)";
            default -> "HTTP status " + status;
        };
    }

    /** What Jira says about a rejected query (it explains the mistake in the JQL). */
    private String reason(String body) {
        try {
            JsonNode messages = mapper.readTree(body).path("errorMessages");
            if (messages.isArray() && !messages.isEmpty()) return ": " + messages.get(0).asText();
        } catch (IOException e) {
            // No usable explanation; the status alone is reported.
        }
        return "";
    }

    private JiraIssue read(JsonNode issue) throws JiraUnavailableException {
        String key = issue.path("key").asText("");
        // The key ends up as a requirement ID and in a comment line of the file, so a line break or
        // another requirement in the answer must not get through.
        if (!KEY.matcher(key).matches()) {
            throw new JiraUnavailableException("the answer holds no usable issue key");
        }
        JsonNode fields = issue.path("fields");
        String base = settings.url().toString().replaceAll("/+$", "");
        return new JiraIssue(key, fields.path("summary").asText(""), text(fields.path("description")),
                fields.path("parent").path("fields").path("summary").asText(""),
                fields.path("issuetype").path("name").asText(""), base + "/browse/" + key);
    }

    /** The description is a string in version 2; the document format of version 3 is flattened to text. */
    private static String text(JsonNode node) {
        if (node.isTextual()) return node.asText();
        if (!node.isObject() && !node.isArray()) return "";
        StringBuilder result = new StringBuilder();
        collect(node, result);
        return result.toString().strip();
    }

    private static void collect(JsonNode node, StringBuilder result) {
        if (node.isArray()) {
            node.forEach(child -> collect(child, result));
            return;
        }
        if (node.has("text")) result.append(node.get("text").asText());
        collect(node.path("content"), result);
        String type = node.path("type").asText("");
        if (type.equals("paragraph") || type.equals("heading") || type.equals("listItem")) result.append('\n');
    }
}
