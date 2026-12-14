package edu.gtu.cse443.gherkingen.output;

import java.util.ArrayList;
import java.util.List;
import edu.gtu.cse443.gherkingen.model.ExamplesTable;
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
                table(result, outline.examples());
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

    /** Columns are padded to one width, as in the usual layout of feature files. */
    private void table(StringBuilder result, ExamplesTable examples) {
        List<List<String>> lines = new ArrayList<>();
        lines.add(escaped(examples.header()));
        examples.rows().forEach(values -> lines.add(escaped(values)));
        int[] widths = new int[examples.header().size()];
        for (List<String> line : lines) {
            for (int i = 0; i < widths.length; i++) widths[i] = Math.max(widths[i], line.get(i).length());
        }
        for (List<String> line : lines) {
            result.append("      |");
            for (int i = 0; i < widths.length; i++) {
                result.append(' ').append(line.get(i)).append(" ".repeat(widths[i] - line.get(i).length()))
                        .append(" |");
            }
            result.append('\n');
        }
    }

    private List<String> escaped(List<String> cells) {
        return cells.stream().map(cell -> cell.replace("\\", "\\\\").replace("|", "\\|")).toList();
    }
}
