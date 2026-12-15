package edu.gtu.cse443.gherkingen.control;

import edu.gtu.cse443.gherkingen.llm.LlmSettings;
import java.io.IOException;
import java.io.Reader;
import java.net.URI;
import java.nio.charset.CharacterCodingException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Reads the LLM settings; a mistake here ends the run before anything is sent. */
public final class ConfigurationLoader {
    public static final String FILE_NAME = "gherkingen.properties";

    /**
     * Reads the LLM settings from a properties file.
     *
     * <p>Post: the endpoint is an https address and the model is not empty. The key itself is never
     * read from the file, only the name of the environment variable that holds it.
     *
     * @throws IOException if the file is missing, is not valid UTF-8, has a broken escape or lacks a
     *         required key (reported as an INPUT ERROR, NFR-9)
     */
    public LlmSettings load(Path path) throws IOException {
        if (!Files.isRegularFile(path)) {
            throw new IOException("the configuration file " + path + " does not exist");
        }
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(path)) {
            properties.load(reader);
        } catch (IllegalArgumentException e) {
            // Properties.load reports a broken \\uXXXX escape this way; it is a mistake of the user (NFR-9).
            throw new IOException("the configuration file " + path + " has a broken \\u escape");
        } catch (CharacterCodingException e) {
            throw new IOException("the configuration file " + path + " is not valid UTF-8");
        }
        URI endpoint;
        try {
            endpoint = URI.create(required(properties, "llm.endpoint", path));
        } catch (IllegalArgumentException e) {
            throw new IOException("llm.endpoint in " + path + " is not a valid address");
        }
        if (!"https".equalsIgnoreCase(endpoint.getScheme()) || endpoint.getHost() == null) {
            throw new IOException("llm.endpoint in " + path + " must be an https address");
        }
        String variable = properties.getProperty("llm.apiKeyVariable", "").strip();
        return new LlmSettings(endpoint, required(properties, "llm.model", path),
                variable.isEmpty() ? LlmSettings.DEFAULT_KEY_VARIABLE : variable, LlmSettings.DEFAULT_TIMEOUT);
    }

    private String required(Properties properties, String key, Path path) throws IOException {
        String value = properties.getProperty(key, "").strip();
        if (value.isEmpty()) throw new IOException(key + " is missing in " + path);
        return value;
    }
}
