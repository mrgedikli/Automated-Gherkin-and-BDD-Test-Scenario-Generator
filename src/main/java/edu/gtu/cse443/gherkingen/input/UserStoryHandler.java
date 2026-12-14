package edu.gtu.cse443.gherkingen.input;

import edu.gtu.cse443.gherkingen.model.UserStory;

/** A user story needs a role and a goal (FR-34) and complete acceptance criteria. */
final class UserStoryHandler extends RequirementHandler {
    private final UserStoryParser parser;

    UserStoryHandler(UserStoryParser parser) {
        this.parser = parser;
    }

    @Override
    protected boolean process(PipelineContext context) {
        if (!(context.requirement instanceof UserStory story)) return true;
        if (!story.isComplete()) {
            return context.reject("incomplete user story", UserStoryParser.TEMPLATE, "Provide a role and a goal.");
        }
        String error = parser.readCriteria(context.raw, story);
        return error == null || context.reject(error, UserStoryParser.CRITERION,
                "Complete each criterion with a Then step and place And after a step.");
    }
}
