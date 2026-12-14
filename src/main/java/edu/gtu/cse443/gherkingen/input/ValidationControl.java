package edu.gtu.cse443.gherkingen.input;

import edu.gtu.cse443.gherkingen.input.RequirementsFileReader.RawRequirement;
import edu.gtu.cse443.gherkingen.model.*;

import java.time.Instant;
import java.util.*;
import java.util.regex.Pattern;

/** Each chain runs once per line. Only IDs and the report are shared across lines. */
public final class ValidationControl {
    public record ValidationResult(List<EarsRequirement> valid, ErrorReport report) {}

    private static final Pattern SHALL = Pattern.compile("(?i)\\bshall\\s+\\S");
    private final EarsParser parser = new EarsParser();

    private static final class PipelineContext {
        final RawRequirement raw;
        List<String> tokens;
        Requirement requirement;

        PipelineContext(RawRequirement raw) {
            this.raw = raw;
        }

        ValidationError reject(String reason, String expected, String hint) {
            requirement.markInvalid();
            return new ValidationError(requirement, reason, expected, hint, Severity.ERROR);
        }
    }

    @FunctionalInterface
    private interface RequirementHandler {
        ValidationError handle(PipelineContext context);

        default RequirementHandler then(RequirementHandler next) {
            return context -> {
                ValidationError error = handle(context);
                return error == null ? next.handle(context) : error;
            };
        }
    }

    public ValidationResult validate(List<RawRequirement> rows) {
        Map<String, Integer> seen = new HashMap<>();
        ErrorReport report = new ErrorReport(Instant.now());
        List<EarsRequirement> valid = new ArrayList<>();
        RequirementHandler tokenize = c -> {
            c.tokens = parser.tokenize(c.raw.text());
            return null;
        };
        RequirementHandler chain = tokenize.then(c -> {
            c.requirement = parser.parse(c.raw, c.tokens);
            return null;
        }).then(c -> {
            Integer first = seen.putIfAbsent(c.raw.id(), c.raw.line());
            return first == null ? null : c.reject("duplicate requirement ID (first used on line " + first + ")",
                    "unique ID: requirement", "Choose a different ID.");
        }).then(this::checkPattern).then(this::checkResponse);

        for (RawRequirement row : rows) {
            PipelineContext context = new PipelineContext(row);
            ValidationError error = chain.handle(context);
            if (error != null) {
                report.add(error);
            } else {
                context.requirement.markValid();
                valid.add((EarsRequirement) context.requirement);
            }
        }
        return new ValidationResult(List.copyOf(valid), report);
    }

    private ValidationError checkPattern(PipelineContext c) {
        String expected = switch (c.raw.text().split("\\s+", 2)[0].toLowerCase(Locale.ROOT)) {
            case "if" -> "If <condition>, then the <system> shall <response>.";
            case "while" -> "While <state>, the <system> shall <response>.";
            case "where" -> "Where <feature>, the <system> shall <response>.";
            case "the" -> "The <system> shall <response>.";
            default -> "When <trigger>, the <system> shall <response>.";
        };
        if (!SHALL.matcher(c.raw.text()).find()) {
            return c.reject("missing response clause", expected, "Add 'the system shall' and a response.");
        }
        if (c.requirement instanceof EarsRequirement ears) {
            boolean triggered = false;
            for (Clause clause : ears.preconditionClauses()) {
                if (triggered && clause.kind().stepKeyword() == StepKeyword.GIVEN) {
                    return c.reject("invalid clause order", expected, "Place While/Where before When/If.");
                }
                triggered = clause.kind().stepKeyword() == StepKeyword.WHEN;
            }
            return null;
        }
        return c.reject("invalid EARS pattern", expected, "Check keywords and comma placement.");
    }

    private ValidationError checkResponse(PipelineContext c) {
        if (c.requirement instanceof EarsRequirement ears && ears.hasResponse()) return null;
        return c.reject("missing response clause", "The <system> shall <response>.",
                "Separate the response from the trigger with a comma.");
    }
}
