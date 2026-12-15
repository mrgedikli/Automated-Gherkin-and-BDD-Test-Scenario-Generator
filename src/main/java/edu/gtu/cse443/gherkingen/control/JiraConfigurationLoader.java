package edu.gtu.cse443.gherkingen.control;

import edu.gtu.cse443.gherkingen.jira.JiraSettings;
import java.io.IOException;
import java.io.Reader;
import java.net.URI;
import java.nio.charset.CharacterCodingException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

/** Reads the Jira settings from the same file as the LLM settings; a mistake here ends the run (NFR-9). */
public final class JiraConfigurationLoader {
    /**
     * Reads {@code jira.url} (required), {@code jira.user} (the account e-mail of Jira Cloud),
     * {@code jira.tokenVariable} and {@code jira.flavor} (cloud or server; guessed from the address).
     *
     * <p>Post: the address uses https. The token itself is never read from the file.
     *
     * @throws IOException if the file is missing or broken or a setting is missing or wrong
     */
    public JiraSettings load(Path path) throws IOException {
        if (!Files.isRegularFile(path)) {
            throw new IOException("the configuration file " + path + " does not exist");
        }
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(path)) {
            properties.load(reader);
        } catch (IllegalArgumentException e) {
            throw new IOException("the configuration file " + path + " has a broken \\u escape");
        } catch (CharacterCodingException e) {
            throw new IOException("the configuration file " + path + " is not valid UTF-8");
        }
        String address = properties.getProperty("jira.url", "").strip();
        if (address.isEmpty()) throw new IOException("jira.url is missing in " + path);
        URI url;
        try {
            url = URI.create(address);
        } catch (IllegalArgumentException e) {
            throw new IOException("jira.url in " + path + " is not a valid address");
        }
        if (url.getHost() == null || url.getScheme() == null) {
            throw new IOException("jira.url in " + path + " is not a valid address");
        }
        String scheme = url.getScheme().toLowerCase(Locale.ROOT);
        boolean local = "localhost".equalsIgnoreCase(url.getHost()) || "127.0.0.1".equals(url.getHost());
        if (!scheme.equals("https") && !(scheme.equals("http") && local)) {
            throw new IOException("jira.url in " + path + " must be an https address");
        }
        String variable = properties.getProperty("jira.tokenVariable", "").strip();
        String flavor = properties.getProperty("jira.flavor", "").strip().toLowerCase(Locale.ROOT);
        JiraSettings.Flavor chosen = switch (flavor) {
            case "" -> JiraSettings.Flavor.guess(url);
            case "cloud" -> JiraSettings.Flavor.CLOUD;
            case "server" -> JiraSettings.Flavor.SERVER;
            default -> throw new IOException("jira.flavor in " + path + " must be cloud or server");
        };
        return new JiraSettings(url, properties.getProperty("jira.user", "").strip(),
                variable.isEmpty() ? JiraSettings.DEFAULT_TOKEN_VARIABLE : variable, chosen,
                JiraSettings.DEFAULT_TIMEOUT);
    }
}
