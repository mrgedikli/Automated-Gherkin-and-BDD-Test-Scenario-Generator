package edu.gtu.cse443.gherkingen.output;

import edu.gtu.cse443.gherkingen.model.ErrorReport;
import edu.gtu.cse443.gherkingen.model.ValidationError;

/** The text of the error report, both as displayed and as saved (FR-39 to FR-41). */
public final class ErrorReportFormatter {
    /**
     * Renders the report in the order of its entries: line number, ID, reason, the sentence,
     * the expected pattern and a hint. An empty report gives only the heading.
     */
    public String render(ErrorReport report) {
        StringBuilder result = new StringBuilder("ERROR REPORT\n");
        for (ValidationError error : report.entries()) {
            result.append("Line ").append(error.lineNumber()).append(' ').append(error.requirementId())
                    .append(error.isError() ? " INPUT ERROR: " : " WARNING: ").append(error.reason())
                    .append("\n  ").append(error.requirementText())
                    .append("\n  expected: ").append(error.expectedPattern())
                    .append("\n  hint: ").append(error.hint()).append('\n');
        }
        return result.toString();
    }
}
