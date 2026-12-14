package edu.gtu.cse443.gherkingen.cli;

import edu.gtu.cse443.gherkingen.control.ExportControl;
import edu.gtu.cse443.gherkingen.control.FileProblems;
import edu.gtu.cse443.gherkingen.model.ErrorReport;
import edu.gtu.cse443.gherkingen.output.ErrorReportFormatter;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Path;

/** Shows the error report and saves it on request (UC-5). */
final class ErrorReportView {
    private final PrintWriter out;
    private final PrintWriter err;

    ErrorReportView(PrintWriter out, PrintWriter err) {
        this.out = out;
        this.err = err;
    }

    void show(ErrorReport report) {
        if (!report.isEmpty()) out.print(new ErrorReportFormatter().render(report));
    }

    /** False when the report should have been written but could not be. */
    boolean save(ErrorReport report, Path file, ExportControl export) {
        if (report.isEmpty()) {
            out.println("No errors: no error report was written.");
            return true;
        }
        try {
            export.saveReport(report, file);
            out.println("Report saved to " + file);
            return true;
        } catch (IOException e) {
            err.println("INPUT ERROR: cannot write " + file + ": " + FileProblems.explain(e));
            return false;
        }
    }
}
