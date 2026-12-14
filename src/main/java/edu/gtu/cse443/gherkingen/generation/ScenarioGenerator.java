package edu.gtu.cse443.gherkingen.generation;

import edu.gtu.cse443.gherkingen.model.*;
import java.util.*;

public final class ScenarioGenerator {
    private record FeatureGroup(String name, String description, List<Scenario> scenarios) {}

    public List<Feature> generate(List<? extends Requirement> requirements) {
        Map<Object, FeatureGroup> groups = new LinkedHashMap<>();
        for (Requirement requirement : requirements) {
            var feature = adapterFor(requirement).toSyntaxTree();
            Object key = requirement instanceof UserStory ? requirement : feature.name();
            var group = groups.computeIfAbsent(key,
                    ignored -> new FeatureGroup(feature.name(), feature.description(), new ArrayList<>()));
            Set<String> storyTitles = new HashSet<>();
            for (var node : feature.scenarios()) {
                String title = node.title();
                for (int suffix = 2; !storyTitles.add(title); suffix++) {
                    title = node.title() + " " + suffix;
                }
                var builder = ScenarioBuilder.forRequirement(node.source()).title(title);
                for (var step : node.steps()) {
                    builder.step(step.keyword(), step.text(), step.source());
                }
                group.scenarios().add(builder.build());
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
