package edu.gtu.cse443.gherkingen.output;

import edu.gtu.cse443.gherkingen.model.ErrorReport;
import edu.gtu.cse443.gherkingen.model.Feature;
import edu.gtu.cse443.gherkingen.model.OutputFormat;
import edu.gtu.cse443.gherkingen.model.Requirement;
import edu.gtu.cse443.gherkingen.model.Scenario;
import edu.gtu.cse443.gherkingen.model.ScenarioKind;
import edu.gtu.cse443.gherkingen.model.ValidationError;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The traceability matrix as a Markdown table: for each requirement the file and the number of
 * scenarios of each kind, or the reason why no scenario exists. Audits and reviews ask for this.
 */
public final class TraceabilityFormatter {
    private record Row(Requirement requirement, String file, int[] counts, String reason) {}

    /**
     * Renders the matrix.
     *
     * <p>Post: every requirement that has a scenario or an INPUT ERROR is in the table, ordered by its line
     * in the requirements file; the same input always gives the same text.
     */
    public String render(List<Feature> features, ErrorReport report, OutputFormat format) {
        Map<Requirement, Row> rows = new LinkedHashMap<>();
        for (Feature feature : features) {
            for (Scenario scenario : feature.scenarios()) {
                Row row = rows.computeIfAbsent(scenario.derivedFrom(), requirement ->
                        new Row(requirement, feature.fileName(format), new int[ScenarioKind.values().length], ""));
                row.counts()[scenario.kind().ordinal()]++;
            }
        }
        List<Row> all = new ArrayList<>(rows.values());
        for (ValidationError error : report.errors()) {
            boolean covered = rows.keySet().stream().anyMatch(requirement -> requirement == error.requirement());
            if (!covered) all.add(new Row(error.requirement(), "", new int[ScenarioKind.values().length], error.reason()));
        }
        all.sort(Comparator.comparingInt(row -> row.requirement().lineNumber()));
        StringBuilder result = new StringBuilder("# Traceability matrix\n\n")
                .append("| Requirement | Line | Text | File | Positive | Negative | Boundary | Status |\n")
                .append("| --- | ---: | --- | --- | ---: | ---: | ---: | --- |\n");
        int covered = 0;
        for (Row row : all) {
            boolean has = row.reason().isEmpty();
            if (has) covered++;
            result.append("| ").append(cell(row.requirement().requirementId()))
                    .append(" | ").append(row.requirement().lineNumber())
                    .append(" | ").append(cell(row.requirement().text()))
                    .append(" | ").append(has ? cell(row.file()) : "")
                    .append(" | ").append(row.counts()[ScenarioKind.POSITIVE.ordinal()])
                    .append(" | ").append(row.counts()[ScenarioKind.NEGATIVE.ordinal()])
                    .append(" | ").append(row.counts()[ScenarioKind.BOUNDARY.ordinal()])
                    .append(" | ").append(has ? "covered" : "not covered: " + cell(row.reason()))
                    .append(" |\n");
        }
        return result.append("\n").append(covered).append(" of ").append(all.size())
                .append(" requirements are covered by scenarios.\n").toString();
    }

    private static String cell(String text) {
        return text.replace("\\", "\\\\").replace("|", "\\|").replaceAll("\\s+", " ").strip();
    }
}
