package edu.gtu.cse443.gherkingen.input;

import java.util.Map;
import edu.gtu.cse443.gherkingen.model.InputFormat;

final class ParsingHandler extends RequirementHandler {
    private final Map<InputFormat, RequirementParser> parsers;

    ParsingHandler(Map<InputFormat, RequirementParser> parsers) {
        this.parsers = Map.copyOf(parsers);
    }

    @Override
    protected boolean process(PipelineContext context) {
        context.requirement = parsers.get(context.raw.format()).parse(context.raw, context.tokens);
        return true;
    }
}
