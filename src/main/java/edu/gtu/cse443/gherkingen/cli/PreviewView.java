package edu.gtu.cse443.gherkingen.cli;

import edu.gtu.cse443.gherkingen.control.GenerationResult;
import edu.gtu.cse443.gherkingen.model.GenerationSession;
import edu.gtu.cse443.gherkingen.model.ScenarioKind;
import edu.gtu.cse443.gherkingen.output.GherkinFormatter;
import java.io.PrintWriter;

/** The preview and the summary (UC-6). The preview is always Gherkin, whatever format is exported. */
final class PreviewView {
    private final PrintWriter out;

    PreviewView(PrintWriter out) {
        this.out = out;
    }

    void show(GenerationResult result, GenerationSession session) {
        var gherkin = new GherkinFormatter();
        result.features().forEach(feature -> out.print(gherkin.render(feature)));
        out.println("Summary: " + result.summary());
        if (session.negativeScenariosEnabled() || session.boundaryScenariosEnabled()) {
            long negative = result.count(ScenarioKind.NEGATIVE);
            long boundary = result.count(ScenarioKind.BOUNDARY);
            out.printf("  positive: %d | negative: %d%s%n", result.summary().scenarios() - negative - boundary,
                    negative, session.boundaryScenariosEnabled() ? " | boundary outlines: " + boundary : "");
        }
        for (var feature : result.features()) {
            feature.background().ifPresent(background -> out.printf("Background created for feature \"%s\" (%d %s)%n",
                    feature.title(), background.steps().size(), background.steps().size() == 1 ? "step" : "steps"));
        }
    }
}
