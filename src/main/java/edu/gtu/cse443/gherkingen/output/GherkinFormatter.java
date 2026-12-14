package edu.gtu.cse443.gherkingen.output;

import java.util.List;
import edu.gtu.cse443.gherkingen.model.Feature;
import edu.gtu.cse443.gherkingen.model.OutputFormat;
import edu.gtu.cse443.gherkingen.model.Scenario;
import edu.gtu.cse443.gherkingen.model.ScenarioOutline;
import edu.gtu.cse443.gherkingen.model.Step;

public final class GherkinFormatter implements FeatureFormatter {
    @Override
    public OutputFormat format() {
        return OutputFormat.GHERKIN;
    }

    @Override
    public String render(Feature feature) {
        StringBuilder result = new StringBuilder("Feature: ").append(feature.title()).append('\n');
        if (!feature.description().isBlank()) {
            result.append("  ").append(feature.description()).append('\n');
        }
        feature.background().ifPresent(background -> {
            result.append("\n  Background:\n");
            steps(result, background.steps());
        });
        for (Scenario scenario : feature.scenarios()) {
            result.append("\n  ").append(String.join(" ", scenario.tags())).append('\n');
            result.append(scenario.isOutline() ? "  Scenario Outline: " : "  Scenario: ")
                    .append(scenario.title()).append('\n');
            steps(result, scenario.steps());
            if (scenario instanceof ScenarioOutline outline) {
                result.append("\n    Examples:\n");
                row(result, outline.examples().header());
                outline.examples().rows().forEach(values -> row(result, values));
            }
        }
        return result.toString();
    }

    private void steps(StringBuilder result, List<Step> steps) {
        Step previous = null;
        for (Step step : steps) {
            result.append("    ").append(step.displayKeyword(previous).text())
                    .append(' ').append(step.text()).append('\n');
            previous = step;
        }
    }

    private void row(StringBuilder result, List<String> cells) {
        result.append("      |");
        cells.forEach(cell -> result.append(' ').append(cell.replace("\\", "\\\\").replace("|", "\\|")).append(" |"));
        result.append('\n');
    }
}
