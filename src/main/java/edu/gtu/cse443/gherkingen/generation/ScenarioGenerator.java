package edu.gtu.cse443.gherkingen.generation;

import edu.gtu.cse443.gherkingen.model.*;
import java.util.*;

public final class ScenarioGenerator {
    public List<Feature> generate(List<EarsRequirement> requirements) {
        Map<String, List<Scenario>> groups = new LinkedHashMap<>();
        for (EarsRequirement requirement : requirements) {
            var feature = new EarsRequirementAdapter(requirement).toSyntaxTree();
            var scenarios = groups.computeIfAbsent(feature.name(), name -> new ArrayList<>());
            for (var node : feature.scenarios()) {
                var builder = ScenarioBuilder.forRequirement(node.source()).title(node.title());
                for (var step : node.steps()) {
                    builder.step(step.keyword(), step.text(), step.source());
                }
                scenarios.add(builder.build());
            }
            requirement.markTranslated();
        }
        return groups.entrySet().stream().map(e -> new Feature(e.getKey(), "", e.getValue())).toList();
    }
}
