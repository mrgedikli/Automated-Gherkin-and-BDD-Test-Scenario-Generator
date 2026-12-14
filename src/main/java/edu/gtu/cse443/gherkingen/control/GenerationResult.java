package edu.gtu.cse443.gherkingen.control;

import edu.gtu.cse443.gherkingen.model.ErrorReport;
import edu.gtu.cse443.gherkingen.model.Feature;
import edu.gtu.cse443.gherkingen.model.ScenarioKind;
import java.util.List;

public record GenerationResult(List<Feature> features, ErrorReport report, Summary summary) {
    public long count(ScenarioKind kind) {
        return features.stream().flatMap(feature -> feature.scenarios().stream())
                .filter(scenario -> scenario.kind() == kind).count();
    }
}
