package edu.gtu.cse443.gherkingen.generation;

import java.util.List;
import edu.gtu.cse443.gherkingen.model.Background;
import edu.gtu.cse443.gherkingen.model.Feature;
import edu.gtu.cse443.gherkingen.model.Scenario;
import edu.gtu.cse443.gherkingen.model.Step;

/** Moves the Given steps that all scenarios of a feature start with into a Background (FR-30). */
final class BackgroundExtractor {
    Feature extract(Feature feature) {
        List<Scenario> scenarios = feature.scenarios();
        // A single scenario shares nothing, so its set-up stays where it is read.
        if (scenarios.size() < 2) return feature;
        List<Step> first = scenarios.get(0).leadingGivenSteps();
        int shared = first.size();
        for (Scenario scenario : scenarios) {
            List<Step> given = scenario.leadingGivenSteps();
            int same = 0;
            while (same < Math.min(shared, given.size()) && given.get(same).text().equals(first.get(same).text())
                    && !(scenario.isOutline() && given.get(same).text().contains("<"))) {
                same++;
            }
            shared = same;
        }
        if (shared == 0) return feature;
        int count = shared;
        return new Feature(feature.title(), feature.description(), new Background(first.subList(0, count)),
                scenarios.stream().map(scenario -> scenario.withoutFirstSteps(count)).toList());
    }
}
