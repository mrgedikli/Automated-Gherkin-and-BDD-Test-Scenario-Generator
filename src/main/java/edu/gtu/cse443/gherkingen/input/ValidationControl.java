package edu.gtu.cse443.gherkingen.input;

import edu.gtu.cse443.gherkingen.input.RequirementsFileReader.RawRequirement;
import edu.gtu.cse443.gherkingen.model.EarsRequirement;
import edu.gtu.cse443.gherkingen.model.ErrorReport;
import edu.gtu.cse443.gherkingen.model.InputFormat;
import edu.gtu.cse443.gherkingen.model.Requirement;
import edu.gtu.cse443.gherkingen.model.ValidationError;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Each chain runs once per line. Only IDs and the report are shared across lines. */
public final class ValidationControl {
    /** All requirements in input order, the valid ones among them and what was found. */
    public record ValidationResult(List<Requirement> all, List<Requirement> valid, ErrorReport report) {}

    /** A rewritten sentence: either a valid EARS requirement or the finding against it. */
    public record CandidateResult(Optional<EarsRequirement> requirement, Optional<ValidationError> error) {}

    private final RequirementHandler first = buildChain();

    /** A new rule is a new handler linked here; the existing handlers stay unchanged (NFR-15). */
    private static RequirementHandler buildChain() {
        UserStoryParser stories = new UserStoryParser();
        RequirementHandler tokenization = new TokenizationHandler();
        tokenization.setNext(new ParsingHandler(Map.of(
                        InputFormat.EARS, new EarsParser(),
                        InputFormat.USER_STORY, stories,
                        InputFormat.FREE_TEXT, new FreeTextParser())))
                .setNext(new DuplicateIdHandler())
                .setNext(new FreeTextHandler())
                .setNext(new UserStoryHandler(stories))
                .setNext(new PatternHandler())
                .setNext(new ResponseClauseHandler());
        return tokenization;
    }

    /**
     * Checks every requirement with the chain of handlers.
     *
     * <p>Post: {@code all} keeps the input order, {@code valid} holds the ones without an INPUT ERROR and
     * the report holds every error and warning by line. A requirement with an error never stops the
     * others (FR-35).
     */
    public ValidationResult validate(List<RawRequirement> rows) {
        return validate(rows, false);
    }

    /** With normalization enabled, free text stays LOADED and is left for the LLM Service (FR-53). */
    public ValidationResult validate(List<RawRequirement> rows, boolean normalizationEnabled) {
        Map<String, Integer> seen = new HashMap<>();
        ErrorReport report = new ErrorReport(Instant.now());
        List<Requirement> all = new ArrayList<>();
        List<Requirement> valid = new ArrayList<>();
        for (RawRequirement row : rows) {
            PipelineContext context = new PipelineContext(row, seen, report);
            context.normalizationEnabled = normalizationEnabled;
            first.handle(context);
            all.add(context.requirement);
            if (context.requirement.isValid()) valid.add(context.requirement);
        }
        return new ValidationResult(List.copyOf(all), List.copyOf(valid), report);
    }

    /**
     * Checks a sentence that replaces a free-text requirement with the parsing, pattern and response
     * handlers. It keeps the ID of its source, so there is no duplicate check.
     */
    public CandidateResult validateCandidate(String sentence, Requirement source) {
        RawRequirement raw = new RawRequirement(source.requirementId(), sentence, source.lineNumber(),
                source.featureName().orElse(null), InputFormat.EARS, List.of());
        ErrorReport report = new ErrorReport(Instant.now());
        PipelineContext context = new PipelineContext(raw, new HashMap<>(), report);
        first.handle(context);
        return context.requirement instanceof EarsRequirement ears && ears.isValid()
                ? new CandidateResult(Optional.of(ears), Optional.empty())
                : new CandidateResult(Optional.empty(), report.errors().stream().findFirst());
    }
}
