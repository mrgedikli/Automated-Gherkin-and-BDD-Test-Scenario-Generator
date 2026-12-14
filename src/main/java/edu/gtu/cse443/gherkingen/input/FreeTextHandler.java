package edu.gtu.cse443.gherkingen.input;

import edu.gtu.cse443.gherkingen.model.InputFormat;

/** Free text is rejected as long as LLM normalization is not available (FR-58). */
final class FreeTextHandler extends RequirementHandler {
    @Override
    protected boolean process(PipelineContext context) {
        return context.raw.format() != InputFormat.FREE_TEXT
                || context.reject("free text requires LLM normalization",
                        "EARS or " + UserStoryParser.TEMPLATE, "Rewrite the requirement in a supported format.");
    }
}
