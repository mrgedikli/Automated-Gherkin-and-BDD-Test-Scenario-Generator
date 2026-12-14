package edu.gtu.cse443.gherkingen.output;

import edu.gtu.cse443.gherkingen.model.*;

public final class GherkinFormatter {
    public String render(Feature feature) {
        StringBuilder result = new StringBuilder("Feature: ").append(feature.title()).append('\n');
        if (!feature.description().isBlank()) {
            result.append("  ").append(feature.description()).append('\n');
        }
        for (Scenario scenario : feature.scenarios()) {
            result.append("\n  ").append(String.join(" ", scenario.tags())).append('\n');
            result.append("  Scenario: ").append(scenario.title()).append('\n');
            Step previous = null;
            for (Step step : scenario.steps()) {
                result.append("    ").append(step.displayKeyword(previous).text())
                        .append(' ').append(step.text()).append('\n');
                previous = step;
            }
        }
        return result.toString();
    }
}
