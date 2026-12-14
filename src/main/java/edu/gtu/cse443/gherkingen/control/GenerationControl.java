package edu.gtu.cse443.gherkingen.control;

import edu.gtu.cse443.gherkingen.generation.ScenarioGenerator;
import edu.gtu.cse443.gherkingen.input.RequirementsFileReader;
import edu.gtu.cse443.gherkingen.input.ValidationControl;
import edu.gtu.cse443.gherkingen.model.ErrorReport;
import edu.gtu.cse443.gherkingen.model.Feature;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public final class GenerationControl {
    public record GenerationResult(int read, int valid, List<Feature> features, ErrorReport report) {}

    public GenerationResult generate(Path input) throws IOException {
        var rows = new RequirementsFileReader().read(input);
        var validation = new ValidationControl().validate(rows);
        var features = new ScenarioGenerator().generate(validation.valid());
        return new GenerationResult(rows.size(), validation.valid().size(), features, validation.report());
    }
}
