package edu.gtu.cse443.gherkingen.generation;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import edu.gtu.cse443.gherkingen.model.Feature;
import edu.gtu.cse443.gherkingen.model.OutputFormat;
import edu.gtu.cse443.gherkingen.model.Requirement;
import edu.gtu.cse443.gherkingen.model.Scenario;
import edu.gtu.cse443.gherkingen.model.UserStory;

/** Groups scenarios into features (FR-25, FR-26) and numbers duplicate titles (FR-27). */
final class FeatureAssembler {
    private record Group(String name, String description, List<Scenario> scenarios, Set<String> titles) {}

    private final Map<Object, Group> groups = new LinkedHashMap<>();
    private final BackgroundExtractor backgrounds = new BackgroundExtractor();

    /** Every user story is a feature of its own; EARS requirements are grouped by feature name. */
    void add(Requirement source, FeatureNode node, List<Scenario> scenarios) {
        Object key = source instanceof UserStory ? source : node.name();
        Group group = groups.computeIfAbsent(key,
                ignored -> new Group(node.name(), node.description(), new ArrayList<>(), new HashSet<>()));
        for (Scenario scenario : scenarios) {
            String title = scenario.title();
            for (int suffix = 2; !group.titles().add(title); suffix++) {
                title = scenario.title() + " " + suffix;
            }
            group.scenarios().add(title.equals(scenario.title()) ? scenario : scenario.withTitle(title));
        }
    }

    List<Feature> assemble() {
        List<Feature> features = new ArrayList<>();
        Set<String> fileNames = new HashSet<>();
        for (Group group : groups.values()) {
            Feature feature = new Feature(group.name(), group.description(), group.scenarios());
            for (int suffix = 2; !fileNames.add(feature.fileName(OutputFormat.GHERKIN)); suffix++) {
                feature = new Feature(group.name() + " " + suffix, group.description(), group.scenarios());
            }
            features.add(backgrounds.extract(feature));
        }
        return List.copyOf(features);
    }
}
