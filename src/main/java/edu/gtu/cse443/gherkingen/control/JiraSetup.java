package edu.gtu.cse443.gherkingen.control;

import edu.gtu.cse443.gherkingen.jira.HttpJiraGateway;
import edu.gtu.cse443.gherkingen.jira.JiraGateway;
import edu.gtu.cse443.gherkingen.jira.JiraSettings;
import java.io.IOException;
import java.nio.file.Path;
import java.util.function.BiFunction;
import java.util.function.Function;

/** Where the Jira settings and the token come from; both interfaces reach Jira through it. */
public record JiraSetup(Path configurationFile, Function<String, String> environment,
                        BiFunction<JiraSettings, String, JiraGateway> gateways) {

    public static JiraSetup system() {
        return new JiraSetup(Path.of(ConfigurationLoader.FILE_NAME), System::getenv, HttpJiraGateway::new);
    }

    /** The address of Jira as written in the configuration, for the questions asked before anything is sent. */
    public String address() throws IOException {
        return new JiraConfigurationLoader().load(configurationFile).url().toString();
    }

    /** Fails before anything is sent when the configuration file or the token is missing. */
    public JiraGateway gateway() throws IOException {
        JiraSettings settings = new JiraConfigurationLoader().load(configurationFile);
        String token = environment.apply(settings.tokenVariable());
        if (token == null || token.isBlank()) {
            throw new IOException("the environment variable " + settings.tokenVariable() + " is not set");
        }
        return gateways.apply(settings, token.strip());
    }
}
