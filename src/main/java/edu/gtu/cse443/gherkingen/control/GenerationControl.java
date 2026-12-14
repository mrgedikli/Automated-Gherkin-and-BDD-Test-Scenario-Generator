package edu.gtu.cse443.gherkingen.control;

import edu.gtu.cse443.gherkingen.generation.ScenarioGenerator;
import edu.gtu.cse443.gherkingen.input.RequirementsFile;
import edu.gtu.cse443.gherkingen.input.RequirementsFileReader;
import edu.gtu.cse443.gherkingen.input.ValidationControl;
import edu.gtu.cse443.gherkingen.llm.NormalizationControl;
import edu.gtu.cse443.gherkingen.model.Feature;
import edu.gtu.cse443.gherkingen.model.FreeTextRequirement;
import edu.gtu.cse443.gherkingen.model.GenerationSession;
import edu.gtu.cse443.gherkingen.model.Requirement;
import edu.gtu.cse443.gherkingen.model.RequirementStatus;
import edu.gtu.cse443.gherkingen.model.SessionState;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Facade for loading, validating, normalizing and generating (UC-1 to UC-4, UC-9). */
public final class GenerationControl {
    private final NormalizationControl normalization;
    private final Consumer<String> log;

    public GenerationControl() {
        this(null, message -> {});
    }

    /** The normalization is null when the session does not use the LLM Service. */
    public GenerationControl(NormalizationControl normalization, Consumer<String> log) {
        this.normalization = normalization;
        this.log = log;
    }

    public RequirementsFile load(GenerationSession session) throws IOException {
        log.accept("reading " + session.inputFile());
        try {
            var requirements = new RequirementsFileReader().read(session.inputFile(), session.inputFormat());
            session.moveTo(SessionState.VALIDATING);
            return new RequirementsFile(session.inputFile(), StandardCharsets.UTF_8, requirements);
        } catch (IOException e) {
            session.moveTo(SessionState.FAILED);
            throw e;
        }
    }

    public GenerationResult generate(GenerationSession session, RequirementsFile file) {
        boolean llm = session.llmNormalizationEnabled();
        if (llm && normalization == null) throw new IllegalStateException("no normalization is configured");
        log.accept("validating " + file.requirements().size() + " requirements");
        var validation = new ValidationControl().validate(file.requirements(), llm);
        List<Requirement> usable = new ArrayList<>();
        int normalized = 0;
        for (Requirement requirement : validation.all()) {
            if (requirement.isValid()) {
                usable.add(requirement);
            } else if (requirement instanceof FreeTextRequirement text
                    && text.status() == RequirementStatus.LOADED
                    && normalization.normalize(text, validation.report()).isPresent()) {
                usable.add(text);
                normalized++;
            }
        }
        session.moveTo(usable.isEmpty() ? SessionState.FAILED : SessionState.GENERATING);
        log.accept("generating scenarios for " + usable.size() + " requirements");
        List<Feature> features = new ScenarioGenerator().generate(usable, session,
                validation.report()::add);
        if (!usable.isEmpty()) session.moveTo(SessionState.PREVIEWING);
        int read = file.requirements().size();
        int scenarios = features.stream().mapToInt(feature -> feature.scenarios().size()).sum();
        return new GenerationResult(features, validation.report(),
                new Summary(read, usable.size(), read - usable.size(), normalized, scenarios));
    }
}
