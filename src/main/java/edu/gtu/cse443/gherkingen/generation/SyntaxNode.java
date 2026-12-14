package edu.gtu.cse443.gherkingen.generation;

import java.util.List;

/** Component of the syntax tree between a requirement and its scenarios (Composite). */
interface SyntaxNode {
    List<SyntaxNode> children();
}
