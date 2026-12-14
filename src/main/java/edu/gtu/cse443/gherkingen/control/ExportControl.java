package edu.gtu.cse443.gherkingen.control;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Predicate;
import edu.gtu.cse443.gherkingen.model.ErrorReport;
import edu.gtu.cse443.gherkingen.model.Feature;
import edu.gtu.cse443.gherkingen.model.OutputFile;
import edu.gtu.cse443.gherkingen.model.OutputFormat;
import edu.gtu.cse443.gherkingen.output.ErrorReportFormatter;
import edu.gtu.cse443.gherkingen.output.FormatterFactory;
import edu.gtu.cse443.gherkingen.output.SafeFileWriter;

public final class ExportControl {
    private final SafeFileWriter writer = new SafeFileWriter();
    private final FormatterFactory formatters = new FormatterFactory();

    /** Writes one feature; the result is empty when the user refuses to overwrite a file. */
    public Optional<OutputFile> export(Feature feature, OutputFormat format, Path directory,
                                       Predicate<Path> overwrite) throws IOException {
        Path target = directory.resolve(feature.fileName(format));
        // Only a file can be overwritten; anything else in the way is reported as a failed write (FR-49).
        if (Files.isRegularFile(target) && !overwrite.test(target)) return Optional.empty();
        writer.write(target, formatters.create(format).render(feature));
        return Optional.of(new OutputFile(target, format));
    }

    /** Saves the error report to the file the user named (FR-41). */
    public void saveReport(ErrorReport report, Path path) throws IOException {
        writer.write(path, new ErrorReportFormatter().render(report));
        report.markSavedTo(path);
    }
}
