package edu.gtu.cse443.gherkingen.control;

import edu.gtu.cse443.gherkingen.model.Feature;
import edu.gtu.cse443.gherkingen.model.OutputFormat;
import edu.gtu.cse443.gherkingen.output.SafeFileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Predicate;

public final class ExportControl {
    private final SafeFileWriter writer = new SafeFileWriter();

    public boolean export(Feature feature, String content, Path directory, Predicate<Path> overwrite)
            throws IOException {
        Path target = directory.resolve(feature.fileName(OutputFormat.GHERKIN));
        if (Files.exists(target) && !overwrite.test(target)) return false;
        writer.write(target, content);
        return true;
    }
}
