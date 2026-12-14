package edu.gtu.cse443.gherkingen.output;

import edu.gtu.cse443.gherkingen.model.OutputFormat;

public final class FormatterFactory {
    public FeatureFormatter create(OutputFormat format) {
        return switch (format) {
            case GHERKIN -> new GherkinFormatter();
            case MARKDOWN -> new MarkdownFormatter();
            case JSON -> new JsonFormatter();
        };
    }
}
