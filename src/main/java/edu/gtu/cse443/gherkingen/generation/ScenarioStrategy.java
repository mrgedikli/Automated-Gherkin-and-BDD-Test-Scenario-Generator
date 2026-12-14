package edu.gtu.cse443.gherkingen.generation;

import edu.gtu.cse443.gherkingen.generation.RequirementAdapter.ScenarioNode;
import edu.gtu.cse443.gherkingen.model.Scenario;

interface ScenarioStrategy {
    boolean appliesTo(ScenarioNode node);
    Scenario create(ScenarioNode node);
}
