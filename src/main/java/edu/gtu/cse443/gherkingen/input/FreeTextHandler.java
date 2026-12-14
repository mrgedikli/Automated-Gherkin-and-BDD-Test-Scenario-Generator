package edu.gtu.cse443.gherkingen.input;

import edu.gtu.cse443.gherkingen.model.InputFormat;

/** Free text is rejected unless LLM normalization is enabled (FR-58). */
final class FreeTextHandler extends RequirementHandler {
    @Override
    protected boolean process(PipelineContext context) {
        if (context.raw.format() != InputFormat.FREE_TEXT) return true;
        // With normalization the requirement stays LOADED; the other rules apply to its rewrite.
        if (context.normalizationEnabled) return false;
        return context.reject("free text requires LLM normalization",
                "EARS or " + UserStoryParser.TEMPLATE, "Rewrite the requirement in a supported format or use --llm.");
    }
}
