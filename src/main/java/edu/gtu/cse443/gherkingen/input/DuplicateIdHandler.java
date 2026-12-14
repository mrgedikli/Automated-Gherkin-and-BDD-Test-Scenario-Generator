package edu.gtu.cse443.gherkingen.input;

/** Rejects the second requirement with the same ID (FR-35). */
final class DuplicateIdHandler extends RequirementHandler {
    @Override
    protected boolean process(PipelineContext context) {
        Integer first = context.seenIds.putIfAbsent(context.raw.id(), context.raw.line());
        return first == null || context.reject("duplicate requirement ID (first used on line " + first + ")",
                "unique ID: requirement", "Choose a different ID.");
    }
}
