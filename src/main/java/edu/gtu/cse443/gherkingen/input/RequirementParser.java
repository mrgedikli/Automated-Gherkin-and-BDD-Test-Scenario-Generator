package edu.gtu.cse443.gherkingen.input;

import java.util.List;
import edu.gtu.cse443.gherkingen.input.RequirementsFileReader.RawRequirement;
import edu.gtu.cse443.gherkingen.model.Requirement;

/** Builds the requirement object of one input format (NFR-13). */
interface RequirementParser {
    Requirement parse(RawRequirement raw, List<String> tokens);
}
