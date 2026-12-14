package edu.gtu.cse443.gherkingen.input;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import edu.gtu.cse443.gherkingen.input.RequirementsFileReader.RawRequirement;
import edu.gtu.cse443.gherkingen.model.ErrorReport;
import edu.gtu.cse443.gherkingen.model.InputFormat;
import edu.gtu.cse443.gherkingen.model.Requirement;

/** Each chain runs once per line. Only IDs and the report are shared across lines. */
public final class ValidationControl {
    public record ValidationResult(List<Requirement> valid, ErrorReport report) {}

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

    public ValidationResult validate(List<RawRequirement> rows) {
        Map<String, Integer> seen = new HashMap<>();
        ErrorReport report = new ErrorReport(Instant.now());
        List<Requirement> valid = new ArrayList<>();
        for (RawRequirement row : rows) {
            PipelineContext context = new PipelineContext(row, seen, report);
            first.handle(context);
            if (context.requirement.isValid()) valid.add(context.requirement);
        }
        return new ValidationResult(List.copyOf(valid), report);
    }
}
