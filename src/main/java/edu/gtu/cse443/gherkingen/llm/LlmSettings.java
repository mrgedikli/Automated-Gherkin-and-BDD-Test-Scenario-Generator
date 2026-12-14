package edu.gtu.cse443.gherkingen.llm;

import java.net.URI;
import java.time.Duration;
import java.util.Objects;

/** Where and how the LLM Service is reached. The key itself is not part of the settings (NFR-27). */
public record LlmSettings(URI endpoint, String model, String apiKeyVariable, Duration timeout) {
    public static final String DEFAULT_KEY_VARIABLE = "GHERKINGEN_LLM_API_KEY";
    public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(30);

    public LlmSettings {
        Objects.requireNonNull(endpoint, "endpoint");
        Objects.requireNonNull(model, "model");
        Objects.requireNonNull(apiKeyVariable, "apiKeyVariable");
        Objects.requireNonNull(timeout, "timeout");
    }
}
