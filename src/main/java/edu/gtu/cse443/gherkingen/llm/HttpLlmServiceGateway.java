package edu.gtu.cse443.gherkingen.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Objects;

/**
 * Calls an HTTPS endpoint that speaks the widely used "chat completions" protocol. Only the
 * free-text sentence and a fixed instruction are sent; the key goes into the request header only.
 */
public final class HttpLlmServiceGateway implements LlmServiceGateway {
    private static final String INSTRUCTION = "Rewrite the software requirement as exactly one requirement "
            + "in EARS syntax (When/While/Where/If ..., the system shall ...). Reply with that one sentence only.";

    private final LlmSettings settings;
    private final String apiKey;
    private final HttpClient client;
    private final ObjectMapper mapper = new ObjectMapper();

    public HttpLlmServiceGateway(LlmSettings settings, String apiKey) {
        this(settings, apiKey, HttpClient.newBuilder().connectTimeout(settings.timeout()).build());
    }

    HttpLlmServiceGateway(LlmSettings settings, String apiKey, HttpClient client) {
        if (!"https".equalsIgnoreCase(settings.endpoint().getScheme())) {
            throw new IllegalArgumentException("the LLM endpoint must use https: " + settings.endpoint());
        }
        this.settings = settings;
        this.apiKey = Objects.requireNonNull(apiKey, "apiKey");
        this.client = client;
    }

    @Override
    public String requestEarsRewrite(String text) throws LlmUnavailableException {
        try {
            HttpRequest request = HttpRequest.newBuilder(settings.endpoint())
                    .timeout(settings.timeout())
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(body(text)))
                    .build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new LlmUnavailableException(explain(response.statusCode()));
            }
            JsonNode content = mapper.readTree(response.body()).at("/choices/0/message/content");
            if (!content.isTextual() || content.asText().isBlank()) {
                throw new LlmUnavailableException("the answer holds no text");
            }
            return content.asText();
        } catch (HttpTimeoutException e) {
            throw new LlmUnavailableException("no answer within " + settings.timeout().toSeconds() + " seconds");
        } catch (IOException e) {
            // The exception class only: a message could quote parts of the request.
            throw new LlmUnavailableException(e.getClass().getSimpleName());
        } catch (IllegalArgumentException e) {
            throw new LlmUnavailableException("the request could not be built");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmUnavailableException("interrupted");
        }
    }

    /**
     * What a status means for the user. The body of the answer is never quoted: services repeat parts of the
     * key in it (NFR-27).
     */
    private static String explain(int status) {
        return switch (status) {
            case 400 -> "HTTP 400: the request was refused; check llm.model";
            case 401 -> "HTTP 401: the key was refused; check the key and the project it belongs to";
            case 403 -> "HTTP 403: the key may not use this model";
            case 404 -> "HTTP 404: the endpoint or the model name was not found; check llm.endpoint and llm.model";
            case 429 -> "HTTP 429: too many requests or no credit left on the API account";
            default -> status >= 500 ? "HTTP " + status + ": the service has a problem, try again later"
                    : "HTTP status " + status;
        };
    }

    private String body(String text) {
        ObjectNode body = mapper.createObjectNode();
        body.put("model", settings.model());
        var messages = body.putArray("messages");
        messages.addObject().put("role", "system").put("content", INSTRUCTION);
        messages.addObject().put("role", "user").put("content", text);
        return body.toString();
    }
}
