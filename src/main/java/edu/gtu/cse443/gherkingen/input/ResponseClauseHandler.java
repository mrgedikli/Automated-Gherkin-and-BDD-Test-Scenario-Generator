package edu.gtu.cse443.gherkingen.input;

import edu.gtu.cse443.gherkingen.model.EarsRequirement;
import edu.gtu.cse443.gherkingen.model.InputFormat;

/** The last handler: requires a response (FR-32), warns about compound requirements (FR-36). */
final class ResponseClauseHandler extends RequirementHandler {
    @Override
    protected boolean process(PipelineContext context) {
        boolean ears = context.raw.format() == InputFormat.EARS;
        if (ears && !PatternHandler.hasResponseText(context.raw.text())) {
            return context.reject("missing response clause", PatternHandler.closestPattern(context.raw.text()),
                    "Add 'the system shall' and a response.");
        }
        if (ears && !(context.requirement instanceof EarsRequirement r && r.hasResponse())) {
            return context.reject("missing response clause", "The <system> shall <response>.",
                    "Separate the response from the trigger with a comma.");
        }
        context.requirement.markValid();
        if (context.requirement instanceof EarsRequirement r && r.isCompound()) {
            context.warn("compound requirement", "one \"shall\" response per requirement",
                    "Consider one requirement for each response.");
        }
        return true;
    }
}
