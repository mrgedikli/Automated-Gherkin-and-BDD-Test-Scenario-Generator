package edu.gtu.cse443.gherkingen.generation;

import edu.gtu.cse443.gherkingen.model.EarsRequirement;
import edu.gtu.cse443.gherkingen.model.FreeTextRequirement;
import edu.gtu.cse443.gherkingen.model.Requirement;
import edu.gtu.cse443.gherkingen.model.UserStory;
import java.util.List;

/** The only place that knows which adapter belongs to which requirement. */
final class RequirementAdapterFactory {
    RequirementAdapter adapterFor(Requirement requirement) {
        if (requirement instanceof EarsRequirement ears) return new EarsRequirementAdapter(ears);
        if (requirement instanceof UserStory story) return new UserStoryAdapter(story);
        // An accepted rewrite is translated like any EARS requirement and tagged (FR-57).
        if (requirement instanceof FreeTextRequirement text && text.accepted().orElse(false)) {
            return new EarsRequirementAdapter(text.normalized().orElseThrow(), List.of("@llm-normalized"));
        }
        throw new IllegalArgumentException("Unsupported requirement format: " + requirement.inputFormat());
    }
}
