package edu.gtu.cse443.gherkingen.input;

import java.util.List;
import edu.gtu.cse443.gherkingen.input.RequirementsFileReader.RawRequirement;
import edu.gtu.cse443.gherkingen.model.FreeTextRequirement;
import edu.gtu.cse443.gherkingen.model.Requirement;

final class FreeTextParser implements RequirementParser {
    @Override
    public Requirement parse(RawRequirement raw, List<String> tokens) {
        return new FreeTextRequirement(raw.id(), raw.text(), raw.line(), raw.feature());
    }
}
