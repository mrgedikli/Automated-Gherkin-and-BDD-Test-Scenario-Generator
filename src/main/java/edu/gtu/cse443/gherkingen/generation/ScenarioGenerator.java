package edu.gtu.cse443.gherkingen.generation;

import edu.gtu.cse443.gherkingen.model.*;
import java.util.*;

public final class ScenarioGenerator {
    private record FeatureGroup(String name, String description, List<Scenario> scenarios, Set<String> titles) {}

    public List<Feature> generate(List<? extends Requirement> requirements) {
        return generate(requirements, false);
    }

    public List<Feature> generate(List<? extends Requirement> requirements, boolean includeNegative) {
        List<ScenarioStrategy> strategies = new ArrayList<>();
        strategies.add(new PositiveScenarioStrategy());
        if (includeNegative) {
            strategies.add(new NegativeScenarioStrategy());
        }
        Map<Object, FeatureGroup> groups = new LinkedHashMap<>();
        for (Requirement requirement : requirements) {
            var feature = adapterFor(requirement).toSyntaxTree();
            Object key = requirement instanceof UserStory ? requirement : feature.name();
            var group = groups.computeIfAbsent(key,
                    ignored -> new FeatureGroup(feature.name(), feature.description(), new ArrayList<>(), new HashSet<>()));
            for (var node : feature.scenarios()) {
                for (ScenarioStrategy strategy : strategies) {
                    if (strategy.appliesTo(node)) {
                        addScenario(group, strategy.create(node));
                    }
                }
            }
            requirement.markTranslated();
        }
        List<Feature> features = new ArrayList<>();
        Set<String> fileNames = new HashSet<>();
        for (FeatureGroup group : groups.values()) {
            Feature feature = new Feature(group.name(), group.description(), group.scenarios());
            for (int suffix = 2; !fileNames.add(feature.fileName(OutputFormat.GHERKIN)); suffix++) {
                feature = new Feature(group.name() + " " + suffix, group.description(), group.scenarios());
            }
            features.add(feature);
        }
        return List.copyOf(features);
    }

    private void addScenario(FeatureGroup group, Scenario scenario) {
        String title = scenario.title();
        for (int suffix = 2; !group.titles().add(title); suffix++) {
            title = scenario.title() + " " + suffix;
        }
        group.scenarios().add(title.equals(scenario.title()) ? scenario : scenario.withTitle(title));
    }

    private RequirementAdapter adapterFor(Requirement requirement) {
        if (requirement instanceof EarsRequirement ears) {
            return new EarsRequirementAdapter(ears);
        }
        if (requirement instanceof UserStory story) {
            return new UserStoryAdapter(story);
        }
        throw new IllegalArgumentException("Unsupported requirement format: " + requirement.inputFormat());
    }
}
