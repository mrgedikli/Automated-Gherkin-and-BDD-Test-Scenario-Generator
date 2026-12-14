package edu.gtu.cse443.gherkingen.generation;

import edu.gtu.cse443.gherkingen.model.Clause;
import edu.gtu.cse443.gherkingen.model.Requirement;
import edu.gtu.cse443.gherkingen.model.StepKeyword;
import java.util.List;

interface RequirementAdapter {
    record StepNode(StepKeyword keyword, String text, Clause source) {}
    record ScenarioNode(Requirement source, String title, List<StepNode> steps) {}
    record FeatureNode(String name, String description, List<ScenarioNode> scenarios) {}

    FeatureNode toSyntaxTree();
}
