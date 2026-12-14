package edu.gtu.cse443.gherkingen.input;

import java.util.List;
import java.util.Map;
import edu.gtu.cse443.gherkingen.input.RequirementsFileReader.RawRequirement;
import edu.gtu.cse443.gherkingen.model.ErrorReport;
import edu.gtu.cse443.gherkingen.model.Requirement;
import edu.gtu.cse443.gherkingen.model.Severity;
import edu.gtu.cse443.gherkingen.model.ValidationError;

/** What the handlers of one chain run share; only the seen IDs and the report outlive a line. */
final class PipelineContext {
    final RawRequirement raw;
    final Map<String, Integer> seenIds;
    final ErrorReport report;
    List<String> tokens = List.of();
    Requirement requirement;
    boolean normalizationEnabled;

    PipelineContext(RawRequirement raw, Map<String, Integer> seenIds, ErrorReport report) {
        this.raw = raw;
        this.seenIds = seenIds;
        this.report = report;
    }

    /** Marks the requirement invalid, records why and returns false to stop the chain. */
    boolean reject(String reason, String expected, String hint) {
        requirement.markInvalid();
        report.add(new ValidationError(requirement, reason, expected, hint, Severity.ERROR));
        return false;
    }

    void warn(String reason, String expected, String hint) {
        report.add(new ValidationError(requirement, reason, expected, hint, Severity.WARNING));
    }
}
