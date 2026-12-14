package edu.gtu.cse443.gherkingen.input;

import edu.gtu.cse443.gherkingen.input.RequirementsFileReader.RawRequirement;
import edu.gtu.cse443.gherkingen.model.*;

import java.time.Instant;
import java.util.*;
import java.util.regex.Pattern;

/** Each chain runs once per line. Only IDs and the report are shared across lines. */
public final class ValidationControl {
    public record ValidationResult(List<Requirement> valid, ErrorReport report) {}

    private static final Pattern SHALL = Pattern.compile("(?i)\\bshall[\\s,]+\\S");
    private final EarsParser parser = new EarsParser();
    private final UserStoryParser storyParser = new UserStoryParser();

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
        List<Requirement> valid = new ArrayList<>();
        RequirementHandler tokenize = c -> {
            if (c.raw.format() == InputFormat.EARS) {
                c.tokens = parser.tokenize(c.raw.text());
            }
            return null;
        };
        RequirementHandler chain = tokenize.then(c -> {
            c.requirement = switch (c.raw.format()) {
                case EARS -> parser.parse(c.raw, c.tokens);
                case USER_STORY -> storyParser.parse(c.raw);
                case FREE_TEXT -> new FreeTextRequirement(c.raw.id(), c.raw.text(), c.raw.line(), c.raw.feature());
            };
            return null;
        }).then(c -> {
            Integer first = seen.putIfAbsent(c.raw.id(), c.raw.line());
            return first == null ? null : c.reject("duplicate requirement ID (first used on line " + first + ")",
                    "unique ID: requirement", "Choose a different ID.");
        }).then(this::checkFormat);

        for (RawRequirement row : rows) {
            PipelineContext context = new PipelineContext(row);
            ValidationError error = chain.handle(context);
            if (error != null) {
                report.add(error);
            } else {
                context.requirement.markValid();
                valid.add(context.requirement);
                if (context.requirement instanceof EarsRequirement ears && ears.isCompound()) {
                    report.add(new ValidationError(ears, "compound requirement",
                            "one \"shall\" response per requirement",
                            "Consider one requirement for each response.", Severity.WARNING));
                }
            }
        }
        return new ValidationResult(List.copyOf(valid), report);
    }

    private ValidationError checkFormat(PipelineContext context) {
        return switch (context.raw.format()) {
            case EARS -> {
                ValidationError error = checkPattern(context);
                yield error == null ? checkResponse(context) : error;
            }
            case USER_STORY -> checkStory(context, (UserStory) context.requirement);
            case FREE_TEXT -> context.reject("free text requires LLM normalization",
                    "EARS or " + UserStoryParser.TEMPLATE, "Rewrite the requirement in a supported format.");
        };
    }

    private ValidationError checkStory(PipelineContext context, UserStory story) {
        if (!story.isComplete()) {
            return context.reject("incomplete user story", UserStoryParser.TEMPLATE, "Provide a role and a goal.");
        }
        String error = storyParser.readCriteria(context.raw, story);
        return error == null ? null : context.reject(error, UserStoryParser.CRITERION,
                "Complete each criterion with a Then step and place And after a step.");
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
