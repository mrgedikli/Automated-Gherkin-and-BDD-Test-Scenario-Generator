package edu.gtu.cse443.gherkingen.generation;

import java.util.List;
import edu.gtu.cse443.gherkingen.model.Clause;
import edu.gtu.cse443.gherkingen.model.StepKeyword;

/** Leaf of the syntax tree. The clause is null when the step does not come from an EARS clause. */
record StepNode(StepKeyword keyword, String text, Clause source) implements SyntaxNode {
    @Override
    public List<SyntaxNode> children() {
        return List.of();
    }
}
