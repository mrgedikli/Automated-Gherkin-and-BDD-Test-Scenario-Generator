package edu.gtu.cse443.gherkingen.control;

import edu.gtu.cse443.gherkingen.model.ErrorReport;
import edu.gtu.cse443.gherkingen.model.Feature;
import edu.gtu.cse443.gherkingen.model.GenerationSession;
import edu.gtu.cse443.gherkingen.model.OutputFile;
import edu.gtu.cse443.gherkingen.model.OutputFormat;
import edu.gtu.cse443.gherkingen.model.SessionState;
import edu.gtu.cse443.gherkingen.output.ErrorReportFormatter;
import edu.gtu.cse443.gherkingen.output.FeatureFormatter;
import edu.gtu.cse443.gherkingen.output.FormatterFactory;
import edu.gtu.cse443.gherkingen.output.SafeFileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Facade for writing the output files and the error report (UC-5, UC-7, UC-8). */
public final class ExportControl {
    private final SafeFileWriter writer = new SafeFileWriter();
    private final FormatterFactory formatters = new FormatterFactory();
    private final UserInteraction user;
    private final Consumer<String> log;

    public ExportControl(UserInteraction user) {
        this(user, message -> {});
    }

    public ExportControl(UserInteraction user, Consumer<String> log) {
        this.user = user;
        this.log = log;
    }

    /**
     * Writes the features in the output format of the session.
     *
     * <p>Pre: the session is in the state PREVIEWING.<br>
     * Post: the session is in the state FINISHED. A file that exists is replaced only after the user
     * confirmed it; a refused file is listed as skipped.
     */
    public ExportResult export(GenerationSession session, List<Feature> features, Path directory) {
        session.moveTo(SessionState.EXPORTING);
        ExportResult result = export(features, session.outputFormat(), directory, session);
        session.moveTo(SessionState.FINISHED);
        return result;
    }

    /**
     * Writes the features in the given format, for example to save a result again in another format.
     *
     * <p>Stops at the first file that cannot be written; the files written before stay (FR-49).
     * A write failure is reported in the result and is not thrown.
     */

    public ExportResult export(List<Feature> features, OutputFormat format, Path directory) {
        return export(features, format, directory, null);
    }

    private ExportResult export(List<Feature> features, OutputFormat format, Path directory,
                                GenerationSession session) {
        FeatureFormatter formatter = formatters.create(format);
        List<OutputFile> written = new ArrayList<>();
        List<Path> skipped = new ArrayList<>();
        for (Feature feature : features) {
            Path target = directory.resolve(feature.fileName(format));
            // Only a file can be overwritten; anything else in the way is a failed write (FR-49).
            if (Files.isRegularFile(target) && !confirmed(target, session)) {
                skipped.add(target);
                continue;
            }
            log.accept("writing " + target);
            try {
                writer.write(target, formatter.render(feature));
            } catch (IOException e) {
                return new ExportResult(List.copyOf(written), List.copyOf(skipped),
                        "cannot write " + target + ": " + e.getMessage());
            }
            written.add(new OutputFile(target, format));
        }
        return new ExportResult(List.copyOf(written), List.copyOf(skipped), null);
    }

    private boolean confirmed(Path target, GenerationSession session) {
        if (session != null) session.moveTo(SessionState.WAITING_FOR_CONFIRMATION);
        boolean answer = user.confirmOverwrite(target);
        if (session != null) session.moveTo(SessionState.EXPORTING);
        return answer;
    }

    /**
     * Saves the error report to the file the user named (FR-41).
     *
     * <p>Post: the file holds the whole report and the report knows its path.
     *
     * @throws IOException if the file cannot be written; the old file is then unchanged (NFR-8)
     */

    public void saveReport(ErrorReport report, Path path) throws IOException {
        writer.write(path, new ErrorReportFormatter().render(report));
        report.markSavedTo(path);
    }
}
