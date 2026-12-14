package edu.gtu.cse443.gherkingen.generation;

import edu.gtu.cse443.gherkingen.generation.NumericLimitFinder.NumericLimit;
import edu.gtu.cse443.gherkingen.model.EarsRequirement;
import edu.gtu.cse443.gherkingen.model.ExamplesTable;
import edu.gtu.cse443.gherkingen.model.Scenario;
import edu.gtu.cse443.gherkingen.model.ScenarioBuilder;
import edu.gtu.cse443.gherkingen.model.ScenarioKind;
import edu.gtu.cse443.gherkingen.model.StepKeyword;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A Scenario Outline with the values below, at and above a numeric limit (FR-29). The limit of a
 * condition decides whether the response occurs; the limit of a response decides whether a
 * measured value is accepted. Only the first limit of a requirement is used.
 */
final class BoundaryScenarioStrategy implements ScenarioStrategy {
    private final NumericLimitFinder finder = new NumericLimitFinder();

    private record Found(StepNode step, NumericLimit limit) {}

    @Override
    public boolean appliesTo(ScenarioNode node) {
        // "<name>" in a requirement would be taken for a column of the Examples table.
        return node.source() instanceof EarsRequirement
                && node.steps().stream().noneMatch(step -> step.text().matches(".*<[^<>]+>.*"))
                && find(node).isPresent();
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
        String open = text.substring(0, limit.start()) + limit.lead() + "<" + limit.column() + ">"
                + text.substring(limit.end());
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
