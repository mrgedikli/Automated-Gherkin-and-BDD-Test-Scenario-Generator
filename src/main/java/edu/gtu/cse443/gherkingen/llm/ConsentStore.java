package edu.gtu.cse443.gherkingen.llm;

import edu.gtu.cse443.gherkingen.output.SafeFileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/** Remembers that the Test Engineer agreed to send free text to the LLM Service. */
public final class ConsentStore {
    private final Path marker;

    public ConsentStore(Path marker) {
        this.marker = Objects.requireNonNull(marker, "marker");
    }

    public static Path defaultMarker() {
        return Path.of(System.getProperty("user.home"), ".gherkingen", "llm-consent");
    }

    public boolean isGranted() {
        return Files.exists(marker);
    }

    public void grant() throws IOException {
        new SafeFileWriter().write(marker, "Free-text requirements may be sent to the configured LLM Service.\n");
    }
}
