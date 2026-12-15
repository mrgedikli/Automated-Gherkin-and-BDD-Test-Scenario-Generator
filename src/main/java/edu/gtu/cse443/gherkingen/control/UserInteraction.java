package edu.gtu.cse443.gherkingen.control;

import edu.gtu.cse443.gherkingen.llm.NormalizationDialog;
import java.nio.file.Path;

/** What the control objects may ask; the command line and the window both answer it. */
public interface UserInteraction extends NormalizationDialog {
    /**
     * Asks whether the existing file {@code path} may be replaced (FR-48).
     *
     * <p>Pre: {@code path} is an existing regular file.<br>
     * Post: false means that the file stays as it is; when no person can answer, the answer is false.
     *
     * @return true only if the user agreed
     */
    boolean confirmOverwrite(Path path);
}
