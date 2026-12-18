package edu.gtu.cse443.gherkingen.control;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Writes the two LLM settings that the window asks for into the configuration file. Every other line of the
 * file (Jira settings, comments) stays as it is. The key is not a setting of the file (NFR-27).
 */
public final class LlmConfigurationWriter {
    /**
     * Pre: the endpoint is an https address and the model is not empty.
     *
     * @throws IOException if a value is not acceptable (reported as an INPUT ERROR) or the file cannot be written
     */
    public void save(Path file, String endpoint, String model) throws IOException {
        String address = endpoint == null ? "" : endpoint.strip();
        String name = model == null ? "" : model.strip();
        URI uri;
        try {
            uri = URI.create(address);
        } catch (IllegalArgumentException e) {
            throw new IOException("the LLM endpoint is not a valid address");
        }
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
            throw new IOException("the LLM endpoint must be an https address");
        }
        if (name.isEmpty() || name.chars().anyMatch(Character::isISOControl) || name.contains("\\")) {
            throw new IOException("the model name is empty or holds characters that are not allowed");
        }
        List<String> lines = Files.isRegularFile(file)
                ? new ArrayList<>(Files.readAllLines(file, StandardCharsets.UTF_8)) : new ArrayList<>();
        set(lines, "llm.endpoint", address);
        set(lines, "llm.model", name);
        Files.write(file, lines, StandardCharsets.UTF_8);
    }

    private void set(List<String> lines, String key, String value) {
        String line = key + "=" + value;
        for (int i = 0; i < lines.size(); i++) {
            String current = lines.get(i).stripLeading();
            if (current.startsWith(key + "=") || current.startsWith(key + " ") || current.startsWith(key + ":")) {
                lines.set(i, line);
                return;
            }
        }
        lines.add(line);
    }
}
