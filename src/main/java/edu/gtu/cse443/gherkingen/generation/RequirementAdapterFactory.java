package edu.gtu.cse443.gherkingen.generation;

import edu.gtu.cse443.gherkingen.model.EarsRequirement;
import edu.gtu.cse443.gherkingen.model.Requirement;
import edu.gtu.cse443.gherkingen.model.UserStory;

/** The only place that knows which adapter belongs to which requirement. */
final class RequirementAdapterFactory {
    RequirementAdapter adapterFor(Requirement requirement) {
        if (requirement instanceof EarsRequirement ears) return new EarsRequirementAdapter(ears);
        if (requirement instanceof UserStory story) return new UserStoryAdapter(story);
        throw new IllegalArgumentException("Unsupported requirement format: " + requirement.inputFormat());
    }
}
