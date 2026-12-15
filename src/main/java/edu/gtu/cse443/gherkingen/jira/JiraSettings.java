package edu.gtu.cse443.gherkingen.jira;

import java.net.URI;
import java.time.Duration;
import java.util.Locale;
import java.util.Objects;

/**
 * Where and how Jira is reached. The token itself is not part of the settings: only the name of the
 * environment variable that holds it (NFR-27).
 *
 * @param url           the base address, for example {@code https://company.atlassian.net}
 * @param user          the account e-mail for Jira Cloud; empty for a personal access token (Server, Data Center)
 * @param tokenVariable the environment variable that holds the API token
 * @param flavor        which search interface Jira offers
 * @param timeout       the time to wait for one answer
 */
public record JiraSettings(URI url, String user, String tokenVariable, Flavor flavor, Duration timeout) {
    public static final String DEFAULT_TOKEN_VARIABLE = "GHERKINGEN_JIRA_TOKEN";
    public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(30);

    /** Jira Cloud and Jira Server or Data Center search with different interfaces. */
    public enum Flavor {
        CLOUD, SERVER;

        /** Cloud sites end in atlassian.net; every other address is taken as Server or Data Center. */
        public static Flavor guess(URI url) {
            String host = url.getHost() == null ? "" : url.getHost().toLowerCase(Locale.ROOT);
            return host.endsWith(".atlassian.net") ? CLOUD : SERVER;
        }
    }

    public JiraSettings {
        Objects.requireNonNull(url, "url");
        Objects.requireNonNull(user, "user");
        Objects.requireNonNull(tokenVariable, "tokenVariable");
        Objects.requireNonNull(flavor, "flavor");
        Objects.requireNonNull(timeout, "timeout");
    }

    /** True for an address on this computer, where tests may use plain http. */
    public boolean isLocal() {
        return isLocalHost(url.getHost());
    }

    /** True for the names of this computer; the one rule for the settings file and for the gateway. */
    public static boolean isLocalHost(String host) {
        return "localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host) || "[::1]".equals(host)
                || "::1".equals(host);
    }
}
