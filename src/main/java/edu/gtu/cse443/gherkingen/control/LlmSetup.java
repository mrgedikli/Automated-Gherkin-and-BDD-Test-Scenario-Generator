package edu.gtu.cse443.gherkingen.control;

import edu.gtu.cse443.gherkingen.llm.ConsentStore;
import edu.gtu.cse443.gherkingen.llm.HttpLlmServiceGateway;
import edu.gtu.cse443.gherkingen.llm.LlmServiceGateway;
import edu.gtu.cse443.gherkingen.llm.LlmSettings;
import edu.gtu.cse443.gherkingen.llm.NormalizationControl;
import edu.gtu.cse443.gherkingen.llm.NormalizationDialog;
import java.io.IOException;
import java.nio.file.Path;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;

/** Where the LLM settings, the key and the consent come from; both interfaces start the normalization here. */
public record LlmSetup(Path configurationFile, Path consentMarker, Function<String, String> environment,
                       BiFunction<LlmSettings, String, LlmServiceGateway> gateways) {

    public static LlmSetup system() {
        return new LlmSetup(Path.of(ConfigurationLoader.FILE_NAME), ConsentStore.defaultMarker(), System::getenv,
                HttpLlmServiceGateway::new);
    }

    /** The settings of the file, or empty if there are none yet or they are wrong. */
    public java.util.Optional<LlmSettings> currentSettings() {
        try {
            return java.util.Optional.of(new ConfigurationLoader().load(configurationFile));
        } catch (IOException e) {
            return java.util.Optional.empty();
        }
    }

    /** True if the variable holds a key. The key itself is never shown. */
    public boolean keyIsSet(String variable) {
        String key = environment.apply(variable);
        return key != null && !key.isBlank();
    }

    /** Fails before anything is sent when the configuration file or the key is missing. */
    public NormalizationControl normalization(NormalizationDialog dialog, Consumer<String> log) throws IOException {
        LlmSettings settings = new ConfigurationLoader().load(configurationFile);
        String key = environment.apply(settings.apiKeyVariable());
        if (key == null || key.isBlank()) {
            throw new IOException("the environment variable " + settings.apiKeyVariable() + " is not set");
        }
        return new NormalizationControl(gateways.apply(settings, key.strip()), new ConsentStore(consentMarker),
                dialog, log);
    }
}
