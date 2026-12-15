package edu.gtu.cse443.gherkingen.output;

import edu.gtu.cse443.gherkingen.model.Feature;
import edu.gtu.cse443.gherkingen.model.OutputFormat;

/** Strategy for one output format (NFR-14). Line ends are always "\n" so that output is reproducible. */
public interface FeatureFormatter {
    OutputFormat format();
    /**
     * Renders a feature as text.
     *
     * <p>Pre: the feature has at least one scenario.<br>
     * Post: the same feature always gives the same text, with "\n" line ends.
     */
    String render(Feature feature);
}
