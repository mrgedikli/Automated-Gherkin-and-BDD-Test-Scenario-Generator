package edu.gtu.cse443.gherkingen.output;

import java.util.List;
import java.util.stream.Collectors;
import edu.gtu.cse443.gherkingen.model.Feature;
import edu.gtu.cse443.gherkingen.model.OutputFormat;
import edu.gtu.cse443.gherkingen.model.Scenario;
import edu.gtu.cse443.gherkingen.model.ScenarioOutline;
import edu.gtu.cse443.gherkingen.model.Step;

/** Readable Markdown; text from the requirements is escaped so that it cannot turn into markup. */
public final class MarkdownFormatter implements FeatureFormatter {
    @Override
    public OutputFormat format() {
        return OutputFormat.MARKDOWN;
    }

    @Override
    public String render(Feature feature) {
        StringBuilder result = new StringBuilder("# Feature: ").append(escape(feature.title())).append('\n');
        if (!feature.description().isBlank()) {
            result.append('\n').append(escape(feature.description())).append('\n');
        }
        feature.background().ifPresent(background -> {
            result.append("\n## Background\n\n");
            steps(result, background.steps());
        });
        for (Scenario scenario : feature.scenarios()) {
            result.append(scenario.isOutline() ? "\n## Scenario Outline: " : "\n## Scenario: ")
                    .append(escape(scenario.title())).append("\n\n");
            result.append("Tags: ").append(scenario.tags().stream().map(tag -> "`" + tag + "`")
                    .collect(Collectors.joining(" "))).append("\n\n");
            steps(result, scenario.steps());
            if (scenario instanceof ScenarioOutline outline) {
                result.append("\nExamples:\n\n");
                row(result, outline.examples().header());
                result.append("|").append(" --- |".repeat(outline.examples().header().size())).append('\n');
                outline.examples().rows().forEach(values -> row(result, values));
            }
        }
        return result.toString();
    }

    private void steps(StringBuilder result, List<Step> steps) {
        Step previous = null;
        for (Step step : steps) {
            result.append("- **").append(step.displayKeyword(previous).text()).append("** ")
                    .append(escape(step.text())).append('\n');
            previous = step;
        }
    }

    private void row(StringBuilder result, List<String> cells) {
        result.append("|");
        cells.forEach(cell -> result.append(' ').append(escape(cell)).append(" |"));
        result.append('\n');
    }

    private String escape(String text) {
        return text.replaceAll("([\\\\`*_\\[\\]<>|&#~])", "\\\\$1");
    }
}
