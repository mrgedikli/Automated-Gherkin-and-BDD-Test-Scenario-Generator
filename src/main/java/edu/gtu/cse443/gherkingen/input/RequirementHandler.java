package edu.gtu.cse443.gherkingen.input;

/** One step of the validation chain (Chain of Responsibility, NFR-21). */
abstract class RequirementHandler {
    private RequirementHandler next;

    /** Returns the given handler so that a chain can be written in execution order. */
    final RequirementHandler setNext(RequirementHandler next) {
        this.next = next;
        return next;
    }

    final void handle(PipelineContext context) {
        if (process(context) && next != null) next.handle(context);
    }

    /** False ends the processing of this requirement. */
    protected abstract boolean process(PipelineContext context);
}
