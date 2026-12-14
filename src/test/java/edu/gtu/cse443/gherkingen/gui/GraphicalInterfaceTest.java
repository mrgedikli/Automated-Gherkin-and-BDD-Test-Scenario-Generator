package edu.gtu.cse443.gherkingen.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.gtu.cse443.gherkingen.control.LlmSetup;
import java.awt.Component;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The window's actions without opening a window, so that the tests also run without a display. */
class GraphicalInterfaceTest {
    @TempDir
    Path temp;

    private static final class FakeDialogs implements Dialogs {
        final List<String> shown = new ArrayList<>();
        final List<String> asked = new ArrayList<>();
        boolean answer = true;
        Path reportFile;

        @Override
        public boolean confirm(Component parent, String title, String message, String yes, String no) {
            asked.add(title);
            return answer;
        }

        @Override
        public void show(Component parent, String title, String message) {
            shown.add(title + ": " + message);
        }

        @Override
        public Optional<Path> chooseInput(Component parent) {
            return Optional.of(Path.of("samples/login.txt"));
        }

        @Override
        public Optional<Path> chooseDirectory(Component parent) {
            return Optional.empty();
        }

        @Override
        public Optional<Path> chooseReportFile(Component parent) {
            return Optional.ofNullable(reportFile);
        }
    }

    private final FakeDialogs dialogs = new FakeDialogs();

    private GraphicalInterface window(LlmSetup llm) throws Exception {
        GraphicalInterface[] window = new GraphicalInterface[1];
        SwingUtilities.invokeAndWait(() -> window[0] = new GraphicalInterface(dialogs, llm));
        return window[0];
    }

    private void generate(GraphicalInterface window, String file) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            window.inputField.setText(file);
            window.directoryField.setText(temp.resolve("out").toString());
            window.generateButton.doClick();
        });
        window.finished.get(20, TimeUnit.SECONDS);
    }

    private void onEventThread(Runnable action) throws Exception {
        SwingUtilities.invokeAndWait(action);
    }

    @Test
    void generateShowsTheResultAndExportWritesIt() throws Exception {
        GraphicalInterface window = window(LlmSetup.system());
        onEventThread(() -> window.negative.setSelected(true));
        generate(window, "samples/security.txt");
        assertTrue(window.preview.getText().startsWith("Feature: Account security"));
        assertEquals("2 read - 2 valid - 0 invalid - 0 normalized - 4 scenarios", window.status.getText());
        assertTrue(window.exportButton.isEnabled());
        assertFalse(window.reportButton.isEnabled());
        onEventThread(window.exportButton::doClick);
        assertTrue(Files.exists(temp.resolve("out/account_security.feature")));
        assertTrue(dialogs.shown.get(0).startsWith("Export completed"), dialogs.shown.toString());
        // The same result can be written again in another format.
        onEventThread(() -> {
            window.outputFormat.setSelectedIndex(2);
            window.exportButton.doClick();
        });
        assertTrue(Files.exists(temp.resolve("out/account_security.json")));
    }

    @Test
    void refusingToOverwriteKeepsTheFile() throws Exception {
        Files.createDirectories(temp.resolve("out"));
        Path existing = Files.writeString(temp.resolve("out/user_login.feature"), "mine");
        dialogs.answer = false;
        GraphicalInterface window = window(LlmSetup.system());
        generate(window, "samples/login.txt");
        onEventThread(window.exportButton::doClick);
        assertEquals("mine", Files.readString(existing));
        assertEquals(List.of("File already exists"), dialogs.asked);
        assertTrue(dialogs.shown.get(0).contains("Skipped"));
    }

    @Test
    void invalidRequirementsFillTheReportTabAndCanBeSaved() throws Exception {
        GraphicalInterface window = window(LlmSetup.system());
        generate(window, "samples/payment.txt");
        assertEquals(2, window.errors.getRowCount());
        assertEquals("Error report (2)", window.tabs.getTitleAt(1));
        dialogs.reportFile = temp.resolve("errors.txt");
        onEventThread(window.reportButton::doClick);
        assertTrue(Files.readString(dialogs.reportFile).startsWith("ERROR REPORT"));
    }

    @Test
    void changingAChoiceDiscardsTheResult() throws Exception {
        GraphicalInterface window = window(LlmSetup.system());
        generate(window, "samples/login.txt");
        onEventThread(window.boundary::doClick);
        assertFalse(window.exportButton.isEnabled());
        assertEquals("", window.preview.getText());
    }

    @Test
    void problemsAreShownAsInputErrors() throws Exception {
        GraphicalInterface window = window(LlmSetup.system());
        generate(window, temp.resolve("absent.txt").toString());
        assertTrue(dialogs.shown.get(0).startsWith("INPUT ERROR"), dialogs.shown.toString());
        assertTrue(window.generateButton.isEnabled());
        onEventThread(() -> {
            window.inputField.setText("");
            window.generateButton.doClick();
        });
        assertTrue(dialogs.shown.get(1).contains("Choose a requirements file"));
    }

    @Test
    void normalizationAsksThroughTheWindow() throws Exception {
        Path configuration = Files.writeString(temp.resolve("g.properties"),
                "llm.endpoint=https://llm.example.test/v1\nllm.model=m\n");
        LlmSetup setup = new LlmSetup(configuration, temp.resolve("consent"), name -> "key",
                (settings, key) -> text -> "The system shall log every event.");
        Path input = Files.writeString(temp.resolve("notes.txt"), "keep logs\n");
        GraphicalInterface window = window(setup);
        onEventThread(() -> window.normalize.setSelected(true));
        generate(window, input.toString());
        assertEquals(List.of("LLM Service", "Normalize free-text requirement"), dialogs.asked);
        assertTrue(window.preview.getText().contains("@llm-normalized"), window.preview.getText());
    }

    @Test
    void theFileCannotBeChangedWhileGenerating() throws Exception {
        Path configuration = Files.writeString(temp.resolve("g.properties"),
                "llm.endpoint=https://llm.example.test/v1\nllm.model=m\n");
        CountDownLatch asked = new CountDownLatch(1);
        CountDownLatch answer = new CountDownLatch(1);
        LlmSetup setup = new LlmSetup(configuration, temp.resolve("consent"), name -> "key", (settings, key) -> text -> {
            asked.countDown();
            try {
                answer.await(20, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return "The system shall log every event.";
        });
        Path input = Files.writeString(temp.resolve("notes.txt"), "keep logs\n");
        GraphicalInterface window = window(setup);
        onEventThread(() -> {
            window.normalize.setSelected(true);
            window.inputField.setText(input.toString());
            window.generateButton.doClick();
        });
        assertTrue(asked.await(20, TimeUnit.SECONDS));
        onEventThread(() -> {
            assertFalse(window.browseInput.isEnabled());
            assertFalse(window.browseDirectory.isEnabled());
            assertFalse(window.openItem.isEnabled());
            window.openItem.doClick();
            assertEquals(input.toString(), window.inputField.getText());
            // Even a change made by other means must not leave the old result exportable.
            window.inputField.setText("samples/payment.txt");
        });
        answer.countDown();
        window.finished.get(20, TimeUnit.SECONDS);
        onEventThread(() -> {
            assertFalse(window.exportButton.isEnabled());
            assertEquals("", window.preview.getText());
            assertTrue(window.browseInput.isEnabled());
            assertTrue(window.openItem.isEnabled());
        });
    }

    @Test
    void aBrokenConfigurationFileIsAnInputError() throws Exception {
        Path configuration = Files.writeString(temp.resolve("g.properties"), "llm.model=\\uZZZZ\n");
        GraphicalInterface window = window(new LlmSetup(configuration, temp.resolve("consent"), name -> "key",
                (settings, key) -> text -> text));
        onEventThread(() -> {
            window.normalize.setSelected(true);
            window.inputField.setText("samples/notes.txt");
            window.generateButton.doClick();
        });
        assertTrue(dialogs.shown.get(0).startsWith("INPUT ERROR"), dialogs.shown.toString());
    }

    @Test
    void aMissingConfigurationIsReportedBeforeAnythingRuns() throws Exception {
        LlmSetup setup = new LlmSetup(temp.resolve("none"), temp.resolve("consent"), name -> null,
                (settings, key) -> text -> text);
        GraphicalInterface window = window(setup);
        onEventThread(() -> {
            window.normalize.setSelected(true);
            window.inputField.setText("samples/notes.txt");
            window.generateButton.doClick();
        });
        assertTrue(dialogs.shown.get(0).contains("configuration file"), dialogs.shown.toString());
    }

    @Test
    void openingTheFileChooserFillsTheInputField() throws IOException, Exception {
        GraphicalInterface window = window(LlmSetup.system());
        generate(window, "samples/cart.txt");
        assertTrue(window.preview.getText().contains("Feature:"));
    }
}
