package edu.gtu.cse443.gherkingen.input;

import java.util.Locale;
import java.util.regex.Pattern;
import edu.gtu.cse443.gherkingen.model.Clause;
import edu.gtu.cse443.gherkingen.model.EarsRequirement;
import edu.gtu.cse443.gherkingen.model.InputFormat;
import edu.gtu.cse443.gherkingen.model.StepKeyword;

/** Checks the order and form of the EARS clauses and names the closest pattern (FR-33). */
final class PatternHandler extends RequirementHandler {
    private static final Pattern SHALL = Pattern.compile("(?i)\\bshall[\\s,]+\\S");

    static boolean hasResponseText(String sentence) {
        return SHALL.matcher(sentence).find();
    }

    static String closestPattern(String sentence) {
        return switch (sentence.split("\\s+", 2)[0].toLowerCase(Locale.ROOT)) {
            case "if" -> "If <condition>, then the <system> shall <response>.";
            case "while" -> "While <state>, the <system> shall <response>.";
            case "where" -> "Where <feature>, the <system> shall <response>.";
            case "the" -> "The <system> shall <response>.";
            default -> "When <trigger>, the <system> shall <response>.";
        };
    }

    @Override
    protected boolean process(PipelineContext context) {
        // A missing response is reported by the next handler, which gives a better hint.
        if (context.raw.format() != InputFormat.EARS || !hasResponseText(context.raw.text())) return true;
        String expected = closestPattern(context.raw.text());
        if (!(context.requirement instanceof EarsRequirement ears)) {
            return context.reject("invalid EARS pattern", expected, "Check keywords and comma placement.");
        }
        boolean triggered = false;
        for (Clause clause : ears.preconditionClauses()) {
            if (triggered && clause.kind().stepKeyword() == StepKeyword.GIVEN) {
                return context.reject("invalid clause order", expected, "Place While/Where before When/If.");
            }
            triggered = clause.kind().stepKeyword() == StepKeyword.WHEN;
        }
        return true;
    }
}
