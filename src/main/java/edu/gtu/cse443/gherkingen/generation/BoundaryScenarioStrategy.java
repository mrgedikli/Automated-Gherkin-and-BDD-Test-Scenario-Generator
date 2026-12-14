package edu.gtu.cse443.gherkingen.generation;

import edu.gtu.cse443.gherkingen.generation.NumericLimitFinder.NumericLimit;
import edu.gtu.cse443.gherkingen.model.EarsRequirement;
import edu.gtu.cse443.gherkingen.model.ExamplesTable;
import edu.gtu.cse443.gherkingen.model.Scenario;
import edu.gtu.cse443.gherkingen.model.ScenarioBuilder;
import edu.gtu.cse443.gherkingen.model.ScenarioKind;
import edu.gtu.cse443.gherkingen.model.Severity;
import edu.gtu.cse443.gherkingen.model.StepKeyword;
import edu.gtu.cse443.gherkingen.model.ValidationError;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A Scenario Outline with the values below, at and above a numeric limit (FR-29). The limit of a
 * condition decides whether the response occurs; the limit of a response decides whether a
 * measured value is accepted. Only the first limit of a requirement is used.
 */
final class BoundaryScenarioStrategy implements ScenarioStrategy {
    private static final Pattern PLACEHOLDER = Pattern.compile("<[^<>]+>");

    private final NumericLimitFinder finder = new NumericLimitFinder();

    private record Found(StepNode step, NumericLimit limit) {}

    @Override
    public boolean appliesTo(ScenarioNode node) {
        return node.source() instanceof EarsRequirement && placeholder(node).isEmpty() && find(node).isPresent();
    }

    /** A warning when a limit exists but no outline can be made for it. */
    Optional<ValidationError> warning(ScenarioNode node) {
        if (!(node.source() instanceof EarsRequirement) || find(node).isEmpty()) return Optional.empty();
        return placeholder(node).map(name -> new ValidationError(node.source(),
                "boundary scenario skipped: " + name + " would be read as a placeholder of the outline",
                "a requirement without text in angle brackets", "Write the value without < and >.",
                Severity.WARNING));
    }

    private Optional<String> placeholder(ScenarioNode node) {
        return node.steps().stream().map(step -> PLACEHOLDER.matcher(step.text()))
                .filter(Matcher::find).map(Matcher::group).findFirst();
    }

    /** Conditions are looked at before responses. */
    private Optional<Found> find(ScenarioNode node) {
        for (boolean response : new boolean[] {false, true}) {
            for (StepNode step : node.steps()) {
                if (step.source() == null || step.source().kind().isResponse() != response) continue;
                Optional<NumericLimit> limit = finder.find(step.text());
                if (limit.isPresent()) return Optional.of(new Found(step, limit.get()));
            }
        }
        return Optional.empty();
    }

    @Override
    public Scenario create(ScenarioNode node) {
        Found found = find(node).orElseThrow();
        return found.step().source().kind().isResponse() ? responseLimit(node, found) : conditionLimit(node, found);
    }

    private Scenario conditionLimit(ScenarioNode node, Found found) {
        EarsRequirement requirement = (EarsRequirement) node.source();
        NumericLimit limit = found.limit();
        String text = found.step().text();
        String open = limit.replaced(text, "<" + limit.column() + ">");
        // The title follows the condition when it was taken from it.
        String title = node.title().equalsIgnoreCase(text) ? capitalized(open) : node.title() + " - boundary";
        ScenarioBuilder builder = builder(node, title);
        List<String> header = new ArrayList<>(List.of(limit.column()));
        List<StepNode> responses = new ArrayList<>();
        for (StepNode step : node.steps()) {
            if (step.keyword() == StepKeyword.THEN) {
                responses.add(step);
                String column = responses.size() == 1 ? "outcome" : "outcome " + responses.size();
                header.add(column);
                builder.step(StepKeyword.THEN, requirement.subject() + " <" + column + ">", step.source());
            } else {
                builder.step(step.keyword(), step == found.step() ? open : step.text(), step.source());
            }
        }
        List<List<String>> rows = limit.values().stream().map(value -> {
            List<String> row = new ArrayList<>(List.of(value.toPlainString()));
            for (StepNode response : responses) {
                String sentence = limit.holds(value) ? response.text()
                        : ResponsePhraser.negate(requirement.subject(), response.source().text());
                row.add(sentence.substring(requirement.subject().length() + 1));
            }
            return row;
        }).toList();
        return builder.examples(new ExamplesTable(header, rows)).build();
    }

    private Scenario responseLimit(ScenarioNode node, Found found) {
        NumericLimit limit = found.limit();
        ScenarioBuilder builder = builder(node, node.title() + " - boundary");
        node.steps().stream().filter(step -> step.keyword() != StepKeyword.THEN)
                .forEach(step -> builder.step(step.keyword(), step.text(), step.source()));
        String quoted = "\"" + found.step().text().replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
        builder.step(StepKeyword.THEN, "a " + limit.column() + " of <" + limit.column() + "> is <verdict> for "
                + quoted, found.step().source());
        List<List<String>> rows = limit.values().stream()
                .map(value -> List.of(value.toPlainString(), limit.holds(value) ? "accepted" : "rejected"))
                .toList();
        return builder.examples(new ExamplesTable(List.of(limit.column(), "verdict"), rows)).build();
    }

    private ScenarioBuilder builder(ScenarioNode node, String title) {
        ScenarioBuilder builder = ScenarioBuilder.forRequirement(node.source())
                .title(title).kind(ScenarioKind.BOUNDARY);
        node.tags().forEach(builder::tag);
        return builder;
    }

    private String capitalized(String text) {
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
