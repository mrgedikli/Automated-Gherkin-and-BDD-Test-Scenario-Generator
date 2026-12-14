package edu.gtu.cse443.gherkingen.output;

import edu.gtu.cse443.gherkingen.model.Feature;
import edu.gtu.cse443.gherkingen.model.OutputFormat;

/** Strategy for one output format (NFR-14). Line ends are always "\n" so that output is reproducible. */
public interface FeatureFormatter {
    OutputFormat format();
    String render(Feature feature);
}
