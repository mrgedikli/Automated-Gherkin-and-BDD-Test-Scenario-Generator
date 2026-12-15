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

    /**
     * Asks whether files may be sent to Jira. Nothing is sent without a yes.
     *
     * <p>Pre: the files exist.<br>
     * Post: false means that nothing leaves the computer; an interface that cannot ask answers false.
     *
     * @param address the Jira address the files go to
     * @param key     the issue that receives them
     */
    default boolean confirmJiraUpload(String address, String key, java.util.List<Path> files) {
        return false;
    }
}
