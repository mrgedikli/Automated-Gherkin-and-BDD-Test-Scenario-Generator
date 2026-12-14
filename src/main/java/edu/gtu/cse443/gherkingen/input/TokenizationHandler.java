package edu.gtu.cse443.gherkingen.input;

import edu.gtu.cse443.gherkingen.model.InputFormat;

final class TokenizationHandler extends RequirementHandler {
    private final Tokenizer tokenizer = new Tokenizer();

    @Override
    protected boolean process(PipelineContext context) {
        if (context.raw.format() == InputFormat.EARS) {
            context.tokens = tokenizer.tokenize(context.raw.text());
        }
        return true;
    }
}
