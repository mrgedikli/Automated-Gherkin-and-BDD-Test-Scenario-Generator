package edu.gtu.cse443.gherkingen.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.gtu.cse443.gherkingen.control.LlmConfigurationWriter;
import edu.gtu.cse443.gherkingen.control.LlmSetup;
import edu.gtu.cse443.gherkingen.llm.HttpLlmServiceGateway;
import java.awt.Component;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** "File > LLM settings" without a window on the screen. */
class LlmGuiTest {
    private static final String KEY = "sk-secret-key-123";

    @TempDir
    Path temp;

    private final List<String> shown = new ArrayList<>();
    private final List<String> notes = new ArrayList<>();
    private LlmChoice choice = new LlmChoice("https://api.example.test/v1/chat/completions", "small-model");

    private final Dialogs dialogs = new Dialogs() {
        @Override
        public boolean confirm(Component parent, String title, String message, String yes, String no) {
            return true;
        }

        @Override
        public void show(Component parent, String title, String message) {
            shown.add(title + ": " + message);
        }

        @Override
        public Optional<Path> chooseInput(Component parent) {
            return Optional.empty();
        }

        @Override
        public Optional<Path> chooseDirectory(Component parent) {
            return Optional.empty();
        }

        @Override
        public Optional<Path> chooseReportFile(Component parent) {
            return Optional.empty();
        }

        @Override
        public Optional<LlmChoice> askLlmSettings(Component parent, String endpoint, String model, String keyNote) {
            notes.add(endpoint + " | " + model + " | " + keyNote);
            return Optional.ofNullable(choice);
        }
    };

    private GraphicalInterface window(Path file, boolean keySet) throws Exception {
        var setup = new LlmSetup(file, temp.resolve("consent"), name -> keySet ? KEY : null,
                HttpLlmServiceGateway::new);
        GraphicalInterface[] window = new GraphicalInterface[1];
        SwingUtilities.invokeAndWait(() -> window[0] = new GraphicalInterface(dialogs, setup));
        return window[0];
    }

    @Test
    void theSettingsAreSavedAndTheOtherLinesStay() throws Exception {
        Path file = Files.writeString(temp.resolve("gherkingen.properties"),
                "# my settings\njira.url=https://x.atlassian.net\nllm.model=old\n");
        var window = window(file, true);
        SwingUtilities.invokeAndWait(window.llmItem::doClick);
        String text = Files.readString(file);
        assertTrue(text.contains("# my settings") && text.contains("jira.url=https://x.atlassian.net"), text);
        assertTrue(text.contains("llm.endpoint=https://api.example.test/v1/chat/completions"), text);
        assertTrue(text.contains("llm.model=small-model") && !text.contains("llm.model=old"), text);
        assertTrue(window.status.getText().startsWith("LLM settings saved"), window.status.getText());
    }

    @Test
    void theKeyIsReportedOnlyAsSetOrNotSet() throws Exception {
        Path file = temp.resolve("gherkingen.properties");
        SwingUtilities.invokeAndWait(window(file, true).llmItem::doClick);
        SwingUtilities.invokeAndWait(window(temp.resolve("other.properties"), false).llmItem::doClick);
        assertTrue(notes.get(0).contains("GHERKINGEN_LLM_API_KEY: it is set."), notes.toString());
        assertTrue(notes.get(1).contains("it is NOT set."), notes.toString());
        assertFalse(notes.toString().contains(KEY));
        assertFalse(Files.readString(file).contains(KEY));
    }

    @Test
    void aWrongAddressIsRefusedAndTheFileStaysAsItWas() throws Exception {
        Path file = Files.writeString(temp.resolve("gherkingen.properties"), "llm.model=old\n");
        choice = new LlmChoice("http://api.example.test/v1", "m");
        SwingUtilities.invokeAndWait(window(file, true).llmItem::doClick);
        assertEquals("llm.model=old\n", Files.readString(file));
        assertTrue(shown.stream().anyMatch(s -> s.contains("must be an https address")), shown.toString());
    }

    @Test
    void cancellingChangesNothing() throws Exception {
        Path file = temp.resolve("gherkingen.properties");
        choice = null;
        SwingUtilities.invokeAndWait(window(file, true).llmItem::doClick);
        assertFalse(Files.exists(file));
        assertTrue(shown.isEmpty());
    }

    @Test
    void theWriterRefusesAnEmptyModelAndKeepsComments() throws IOException {
        Path file = Files.writeString(temp.resolve("c.properties"), "# c\nllm.endpoint = https://a.test/x\n");
        var writer = new LlmConfigurationWriter();
        try {
            writer.save(file, "https://a.test/x", " ");
            throw new AssertionError("an empty model was accepted");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("model name"), expected.getMessage());
        }
        writer.save(file, "https://b.test/y", "m1");
        String text = Files.readString(file);
        assertTrue(text.contains("# c") && text.contains("llm.endpoint=https://b.test/y")
                && text.contains("llm.model=m1"), text);
        assertEquals(1, text.lines().filter(l -> l.startsWith("llm.endpoint")).count(), text);
    }
}
