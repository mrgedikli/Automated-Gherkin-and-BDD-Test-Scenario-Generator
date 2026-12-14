package edu.gtu.cse443.gherkingen.control;

import edu.gtu.cse443.gherkingen.llm.NormalizationDialog;
import java.nio.file.Path;

/** What the control objects may ask; the command line and the window both answer it. */
public interface UserInteraction extends NormalizationDialog {
    boolean confirmOverwrite(Path path);
}
