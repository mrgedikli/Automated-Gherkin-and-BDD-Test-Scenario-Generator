package edu.gtu.cse443.gherkingen.model;

import java.nio.file.Path;
import java.time.Instant;
import java.util.Objects;

/** The choices and the state of one run, from loading the file to the export (RAD Figure 12). */
public class GenerationSession {
    private final Path inputFile;
    private final Instant startedAt = Instant.now();
    private InputFormat inputFormat;
    private OutputFormat outputFormat = OutputFormat.defaultFormat();
    private boolean llmNormalizationEnabled;
    private boolean negativeScenariosEnabled;
    private boolean boundaryScenariosEnabled;
    private SessionState state = SessionState.initial();

    public GenerationSession(Path inputFile) {
        this.inputFile = Objects.requireNonNull(inputFile, "inputFile");
    }

    /**
     * The requirements file of this run; it never changes.
     */
    public Path inputFile() {
        return inputFile;
    }

    /** Null means that the format of each requirement is detected (FR-11). */
    public InputFormat inputFormat() {
        return inputFormat;
    }

    public void setInputFormat(InputFormat inputFormat) {
        this.inputFormat = inputFormat;
    }

    public OutputFormat outputFormat() {
        return outputFormat;
    }

    public void setOutputFormat(OutputFormat outputFormat) {
        this.outputFormat = Objects.requireNonNull(outputFormat, "outputFormat");
    }

    public boolean llmNormalizationEnabled() {
        return llmNormalizationEnabled;
    }

    public void setLlmNormalizationEnabled(boolean enabled) {
        this.llmNormalizationEnabled = enabled;
    }

    public boolean negativeScenariosEnabled() {
        return negativeScenariosEnabled;
    }

    public void setNegativeScenariosEnabled(boolean enabled) {
        this.negativeScenariosEnabled = enabled;
    }

    public boolean boundaryScenariosEnabled() {
        return boundaryScenariosEnabled;
    }

    public void setBoundaryScenariosEnabled(boolean enabled) {
        this.boundaryScenariosEnabled = enabled;
    }

    public Instant startedAt() {
        return startedAt;
    }

    public SessionState state() {
        return state;
    }

    /**
     * Moves the session along the state machine of the RAD (Figure 12).
     *
     * <p>Pre: {@link SessionState#canMoveTo} allows the move.<br>
     * Post: {@link #state()} is {@code target}.
     *
     * @throws IllegalStateException if the move is not allowed; the state is then unchanged
     */
    public void moveTo(SessionState target) {
        if (!state.canMoveTo(target)) {
            throw new IllegalStateException("the session cannot move from " + state + " to " + target);
        }
        state = target;
    }
}
