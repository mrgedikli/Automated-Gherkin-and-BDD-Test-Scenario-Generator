package edu.gtu.cse443.gherkingen.control;

import edu.gtu.cse443.gherkingen.generation.ScenarioGenerator;
import edu.gtu.cse443.gherkingen.input.RequirementsFileReader;
import edu.gtu.cse443.gherkingen.input.ValidationControl;
import edu.gtu.cse443.gherkingen.model.ErrorReport;
import edu.gtu.cse443.gherkingen.model.Feature;
import edu.gtu.cse443.gherkingen.model.InputFormat;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public final class GenerationControl {
    public record GenerationResult(int read, int valid, List<Feature> features, ErrorReport report) {}

    public GenerationResult generate(Path input) throws IOException {
        return generate(input, null);
    }

    public GenerationResult generate(Path input, InputFormat inputFormat) throws IOException {
        return generate(input, inputFormat, false);
    }

    public GenerationResult generate(Path input, InputFormat inputFormat, boolean includeNegative)
            throws IOException {
        return generate(input, inputFormat, includeNegative, false);
    }

    public GenerationResult generate(Path input, InputFormat inputFormat, boolean includeNegative,
                                     boolean includeBoundary) throws IOException {
        var rows = new RequirementsFileReader().read(input, inputFormat);
        var validation = new ValidationControl().validate(rows);
        var features = new ScenarioGenerator().generate(validation.valid(), includeNegative,
                includeBoundary, validation.report()::add);
        return new GenerationResult(rows.size(), validation.valid().size(), features, validation.report());
    }
}
