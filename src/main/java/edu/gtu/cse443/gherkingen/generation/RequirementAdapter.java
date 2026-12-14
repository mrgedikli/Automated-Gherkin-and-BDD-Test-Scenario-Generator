package edu.gtu.cse443.gherkingen.generation;

/** Target of the Adapter pattern: every requirement format is turned into the same syntax tree. */
interface RequirementAdapter {
    FeatureNode toSyntaxTree();
}
