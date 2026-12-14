package edu.gtu.cse443.gherkingen.output;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.util.DefaultIndenter;
import com.fasterxml.jackson.core.util.DefaultPrettyPrinter;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import java.util.Locale;
import edu.gtu.cse443.gherkingen.model.Feature;
import edu.gtu.cse443.gherkingen.model.OutputFormat;
import edu.gtu.cse443.gherkingen.model.Scenario;
import edu.gtu.cse443.gherkingen.model.ScenarioOutline;
import edu.gtu.cse443.gherkingen.model.Step;

/** JSON output as described by gherkingen-output.schema.json (NFR-26). */
public final class JsonFormatter implements FeatureFormatter {
    private final ObjectMapper mapper = new ObjectMapper();

    @Override
    public OutputFormat format() {
        return OutputFormat.JSON;
    }

    @Override
    public String render(Feature feature) {
        ObjectNode root = mapper.createObjectNode();
        root.put("feature", feature.title());
        root.put("description", feature.description());
        ArrayNode background = root.putArray("background");
        feature.background().ifPresent(value -> steps(background, value.steps()));
        ArrayNode scenarios = root.putArray("scenarios");
        for (Scenario scenario : feature.scenarios()) {
            ObjectNode node = scenarios.addObject();
            node.put("title", scenario.title());
            node.put("kind", scenario.kind().name().toLowerCase(Locale.ROOT));
            node.put("requirementId", scenario.derivedFrom().requirementId());
            scenario.tags().forEach(node.putArray("tags")::add);
            steps(node.putArray("steps"), scenario.steps());
            if (scenario instanceof ScenarioOutline outline) {
                ObjectNode examples = node.putObject("examples");
                outline.examples().header().forEach(examples.putArray("header")::add);
                ArrayNode rows = examples.putArray("rows");
                outline.examples().rows().forEach(values -> values.forEach(rows.addArray()::add));
            }
        }
        // The default printer uses the line end of the operating system (NFR-7).
        DefaultIndenter indenter = new DefaultIndenter("  ", "\n");
        DefaultPrettyPrinter printer = new DefaultPrettyPrinter();
        printer.indentObjectsWith(indenter);
        printer.indentArraysWith(indenter);
        try {
            return mapper.writer(printer).writeValueAsString(root) + "\n";
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("cannot write JSON for " + feature.title(), e);
        }
    }

    private void steps(ArrayNode array, List<Step> steps) {
        steps.forEach(step -> array.addObject().put("keyword", step.keyword().text()).put("text", step.text()));
    }
}
