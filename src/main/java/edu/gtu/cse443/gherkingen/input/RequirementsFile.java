package edu.gtu.cse443.gherkingen.input;

import edu.gtu.cse443.gherkingen.input.RequirementsFileReader.RawRequirement;
import java.nio.charset.Charset;
import java.nio.file.Path;
import java.util.List;

/** A loaded requirements file. */
public record RequirementsFile(Path path, Charset encoding, List<RawRequirement> requirements) {
    public RequirementsFile {
        requirements = List.copyOf(requirements);
    }
}
