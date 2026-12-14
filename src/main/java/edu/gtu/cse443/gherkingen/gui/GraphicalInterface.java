package edu.gtu.cse443.gherkingen.gui;

import edu.gtu.cse443.gherkingen.control.ExportControl;
import edu.gtu.cse443.gherkingen.control.FileProblems;
import edu.gtu.cse443.gherkingen.control.GenerationControl;
import edu.gtu.cse443.gherkingen.control.GenerationResult;
import edu.gtu.cse443.gherkingen.control.LlmSetup;
import edu.gtu.cse443.gherkingen.control.UserInteraction;
import edu.gtu.cse443.gherkingen.llm.NormalizationControl;
import edu.gtu.cse443.gherkingen.model.GenerationSession;
import edu.gtu.cse443.gherkingen.model.InputFormat;
import edu.gtu.cse443.gherkingen.model.OutputFormat;
import edu.gtu.cse443.gherkingen.model.SessionState;
import edu.gtu.cse443.gherkingen.output.ErrorReportFormatter;
import edu.gtu.cse443.gherkingen.output.GherkinFormatter;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;

/**
 * One window for loading, generating, reviewing and exporting (NFR-28). It calls the same control
 * objects as the command line. All methods run on the event thread, apart from the questions that the
 * worker asks during normalization.
 */
public final class GraphicalInterface implements UserInteraction {
    private static final String[] INPUT_NAMES = {"Auto-detect", "EARS", "User story", "Free text"};
    private static final InputFormat[] INPUTS = {null, InputFormat.EARS, InputFormat.USER_STORY, InputFormat.FREE_TEXT};
    private static final String[] OUTPUT_NAMES = {"Gherkin (.feature)", "Markdown (.md)", "JSON (.json)"};

    private final Dialogs dialogs;
    private final LlmSetup llm;

    final JTextField inputField = new JTextField(40);
    final JTextField directoryField = new JTextField("features", 40);
    final JComboBox<String> inputFormat = new JComboBox<>(INPUT_NAMES);
    final JComboBox<String> outputFormat = new JComboBox<>(OUTPUT_NAMES);
    final JCheckBox negative = new JCheckBox("Negative scenarios");
    final JCheckBox boundary = new JCheckBox("Boundary scenarios");
    final JCheckBox normalize = new JCheckBox("LLM normalization of free text");
    final JButton generateButton = new JButton("Generate");
    final JButton exportButton = new JButton("Export");
    final JButton reportButton = new JButton("Save report...");
    final JButton browseInput = new JButton("Browse...");
    final JButton browseDirectory = new JButton("Browse...");
    final JMenuItem openItem = item("Open...", this::chooseInput);
    final JTextArea preview = new JTextArea(20, 80);
    final DefaultTableModel errors = new DefaultTableModel(
            new String[] {"Line", "ID", "Reason", "Expected pattern / hint"}, 0) {
        private static final long serialVersionUID = 1L;

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    final JTextArea summary = new JTextArea();
    final JLabel status = new JLabel("Choose a requirements file and press Generate.");
    final JTabbedPane tabs = new JTabbedPane();
    private final JPanel content = new JPanel(new BorderLayout(0, 8));

    /** The last run; null when there is none or the choices have changed since. */
    private GenerationSession session;
    private GenerationResult result;
    private GenerationWorker worker;
    /** Counts the changes of the choices, so that a result of older choices is never shown. */
    private int choices;
    private int running;
    /** Completes when the running generation has been shown. */
    CompletableFuture<Void> finished = CompletableFuture.completedFuture(null);

    GraphicalInterface(Dialogs dialogs, LlmSetup llm) {
        this.dialogs = dialogs;
        this.llm = llm;
        build();
    }

    /** Opens the window and returns a latch that is released when it is closed. */
    public static CountDownLatch open() {
        CountDownLatch closed = new CountDownLatch(1);
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (ReflectiveOperationException | javax.swing.UnsupportedLookAndFeelException e) {
                // The default look and feel works as well.
            }
            new GraphicalInterface(new SwingDialogs(), LlmSetup.system()).start(closed);
        });
        return closed;
    }

    JFrame start(CountDownLatch closed) {
        JFrame frame = new JFrame("gherkingen");
        frame.setJMenuBar(menu(frame));
        frame.setContentPane(content);
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent event) {
                if (worker != null) worker.cancel(true);
                closed.countDown();
            }
        });
        frame.pack();
        frame.setLocationByPlatform(true);
        frame.setVisible(true);
        return frame;
    }

    private void build() {
        content.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        JPanel form = new JPanel(new GridBagLayout());
        browseInput.addActionListener(e -> chooseInput());
        browseDirectory.addActionListener(e -> dialogs.chooseDirectory(content)
                .ifPresent(path -> directoryField.setText(path.toString())));
        row(form, 0, "Requirements file:", inputField, browseInput);
        // Room to spare, so that no choice is cut off on scaled displays.
        inputFormat.setPrototypeDisplayValue("Gherkin (.feature) ----");
        outputFormat.setPrototypeDisplayValue("Gherkin (.feature) ----");
        row(form, 1, "Input format:", left(inputFormat), null);
        row(form, 2, "Output format:", left(outputFormat), null);
        row(form, 3, "Output folder:", directoryField, browseDirectory);
        row(form, 4, "", left(negative, boundary, normalize), null);
        content.add(form, BorderLayout.NORTH);

        preview.setEditable(false);
        preview.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        summary.setEditable(false);
        summary.setFont(preview.getFont());
        JTable table = new JTable(errors) {
            private static final long serialVersionUID = 1L;

            /** Long reasons and hints are shown in full when the mouse rests on them. */
            @Override
            public String getToolTipText(MouseEvent event) {
                int row = rowAtPoint(event.getPoint());
                int column = columnAtPoint(event.getPoint());
                if (row < 0 || column < 0) return null;
                String text = String.valueOf(getValueAt(row, column));
                // A leading space keeps Swing from reading requirement text as HTML.
                return text.regionMatches(true, 0, "<html>", 0, 6) ? " " + text : text;
            }
        };
        ToolTipManager.sharedInstance().registerComponent(table);
        table.getColumnModel().getColumn(0).setMaxWidth(60);
        table.getColumnModel().getColumn(1).setMaxWidth(100);
        table.getColumnModel().getColumn(2).setPreferredWidth(260);
        table.getColumnModel().getColumn(3).setPreferredWidth(460);
        tabs.addTab("Preview", new JScrollPane(preview));
        tabs.addTab("Error report (0)", new JScrollPane(table));
        tabs.addTab("Summary", new JScrollPane(summary));
        content.add(tabs, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(status, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(reportButton);
        buttons.add(generateButton);
        buttons.add(exportButton);
        bottom.add(buttons, BorderLayout.EAST);
        content.add(bottom, BorderLayout.SOUTH);

        generateButton.addActionListener(e -> generate());
        exportButton.addActionListener(e -> export());
        reportButton.addActionListener(e -> saveReport());
        exportButton.setEnabled(false);
        reportButton.setEnabled(false);
        // A result belongs to the choices it was generated from.
        inputField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                discard();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                discard();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                discard();
            }
        });
        inputFormat.addActionListener(e -> discard());
        negative.addActionListener(e -> discard());
        boundary.addActionListener(e -> discard());
        normalize.addActionListener(e -> discard());
    }

    private void row(JPanel form, int row, String label, JComponent field, JComponent button) {
        GridBagConstraints at = new GridBagConstraints();
        at.gridy = row;
        at.gridx = 0;
        at.anchor = GridBagConstraints.WEST;
        at.insets = new Insets(2, 0, 2, 8);
        form.add(new JLabel(label), at);
        at.gridx = 1;
        at.weightx = 1;
        at.fill = GridBagConstraints.HORIZONTAL;
        form.add(field, at);
        if (button != null) {
            at.gridx = 2;
            at.weightx = 0;
            at.insets = new Insets(2, 0, 2, 0);
            form.add(button, at);
        }
    }

    private JPanel left(JComponent... components) {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        for (JComponent component : components) panel.add(component);
        return panel;
    }

    private JMenuBar menu(JFrame frame) {
        JMenuBar bar = new JMenuBar();
        JMenu file = new JMenu("File");
        file.add(openItem);
        file.add(item("Save report...", reportButton::doClick));
        file.add(item("Exit", frame::dispose));
        JMenu generate = new JMenu("Generate");
        generate.add(item("Generate", generateButton::doClick));
        generate.add(item("Export", exportButton::doClick));
        JMenu help = new JMenu("Help");
        help.add(item("How to use", () -> dialogs.show(content, "How to use",
                "1. Choose a .txt or .md requirements file.\n2. Press Generate and review the preview.\n"
                        + "3. Press Export.\nLLM normalization needs gherkingen.properties and the API key "
                        + "in an environment variable; see the README.")));
        bar.add(file);
        bar.add(generate);
        bar.add(help);
        return bar;
    }

    private JMenuItem item(String name, Runnable action) {
        JMenuItem item = new JMenuItem(name);
        item.addActionListener(e -> action.run());
        return item;
    }

    private void chooseInput() {
        // The file cannot change under a running generation.
        if (!openItem.isEnabled()) return;
        dialogs.chooseInput(content).ifPresent(path -> inputField.setText(path.toString()));
    }

    private void discard() {
        choices++;
        if (session == null && result == null) return;
        session = null;
        result = null;
        exportButton.setEnabled(false);
        reportButton.setEnabled(false);
        preview.setText("");
        summary.setText("");
        errors.setRowCount(0);
        tabs.setTitleAt(1, "Error report (0)");
        status.setText("The choices have changed; press Generate again.");
    }

    void generate() {
        discard();
        if (inputField.getText().isBlank()) {
            dialogs.show(content, "INPUT ERROR", "Choose a requirements file first.");
            return;
        }
        GenerationSession next;
        try {
            next = new GenerationSession(Path.of(inputField.getText().strip()));
        } catch (InvalidPathException e) {
            dialogs.show(content, "INPUT ERROR", "This is not a file name: " + inputField.getText());
            return;
        }
        next.setInputFormat(INPUTS[inputFormat.getSelectedIndex()]);
        next.setNegativeScenariosEnabled(negative.isSelected());
        next.setBoundaryScenariosEnabled(boundary.isSelected());
        next.setLlmNormalizationEnabled(normalize.isSelected());
        NormalizationControl normalization = null;
        if (normalize.isSelected()) {
            try {
                normalization = llm.normalization(this, message -> {});
            } catch (IOException e) {
                dialogs.show(content, "INPUT ERROR", FileProblems.explain(e));
                return;
            }
        }
        busy(true);
        running = choices;
        finished = new CompletableFuture<>();
        status.setText("Generating...");
        worker = new GenerationWorker(this, new GenerationControl(normalization, message -> {}), next);
        worker.execute();
    }

    private void busy(boolean running) {
        for (Component component : new Component[] {generateButton, inputField, directoryField, inputFormat,
                negative, boundary, normalize, browseInput, browseDirectory, openItem}) {
            component.setEnabled(!running);
        }
    }

    void showResult(GenerationSession done, GenerationResult generated) {
        busy(false);
        if (running != choices) {
            status.setText("The choices have changed; press Generate again.");
            finished.complete(null);
            return;
        }
        session = done;
        result = generated;
        var gherkin = new GherkinFormatter();
        StringBuilder text = new StringBuilder();
        generated.features().forEach(feature -> text.append(gherkin.render(feature)).append('\n'));
        preview.setText(text.toString());
        preview.setCaretPosition(0);
        errors.setRowCount(0);
        for (var entry : generated.report().entries()) {
            errors.addRow(new Object[] {entry.lineNumber(), entry.requirementId(),
                    (entry.isError() ? "" : "warning: ") + entry.reason(),
                    entry.expectedPattern() + " - " + entry.hint()});
        }
        tabs.setTitleAt(1, "Error report (" + errors.getRowCount() + ")");
        summary.setText(generated.summary().toString().replace(" | ", "\n")
                + (generated.report().isEmpty() ? ""
                        : "\n\n" + new ErrorReportFormatter().render(generated.report())));
        status.setText(generated.summary().toString().replace(" | ", " - "));
        exportButton.setEnabled(!generated.features().isEmpty());
        reportButton.setEnabled(!generated.report().isEmpty());
        tabs.setSelectedIndex(generated.features().isEmpty() ? 1 : 0);
        finished.complete(null);
    }

    void showFailure(GenerationSession failed, Throwable cause) {
        busy(false);
        String message = cause instanceof IOException io
                ? "cannot read " + failed.inputFile() + ": " + FileProblems.explain(io) : cause.toString();
        status.setText("Generation failed.");
        dialogs.show(content, cause instanceof IOException ? "INPUT ERROR" : "INTERNAL ERROR", message);
        finished.complete(null);
    }

    void export() {
        if (result == null) return;
        Path directory;
        try {
            directory = Path.of(directoryField.getText().strip().isEmpty() ? "features" : directoryField.getText().strip());
        } catch (InvalidPathException e) {
            dialogs.show(content, "INPUT ERROR", "This is not a folder name: " + directoryField.getText());
            return;
        }
        ExportControl export = new ExportControl(this);
        session.setOutputFormat(OutputFormat.values()[outputFormat.getSelectedIndex()]);
        // The first export belongs to the session; later ones only write again, e.g. in another format.
        var outcome = session.state() == SessionState.PREVIEWING
                ? export.export(session, result.features(), directory)
                : export.export(result.features(), session.outputFormat(), directory);
        StringBuilder message = new StringBuilder("Written files:\n");
        outcome.written().forEach(file -> message.append("  ").append(file.path()).append('\n'));
        outcome.skipped().forEach(path -> message.append("Skipped: ").append(path).append('\n'));
        if (outcome.failure() != null) message.append("INPUT ERROR: ").append(outcome.failure()).append('\n');
        dialogs.show(content, outcome.failure() == null ? "Export completed" : "Export failed", message.toString());
    }

    void saveReport() {
        if (result == null) return;
        dialogs.chooseReportFile(content).ifPresent(path -> {
            try {
                if (java.nio.file.Files.exists(path)
                        && java.nio.file.Files.isSameFile(path, session.inputFile())) {
                    dialogs.show(content, "INPUT ERROR", "The report would overwrite the requirements file.");
                    return;
                }
                new ExportControl(this).saveReport(result.report(), path);
                status.setText("Report saved to " + path);
            } catch (IOException e) {
                dialogs.show(content, "INPUT ERROR", "cannot write " + path + ": " + FileProblems.explain(e));
            }
        });
    }

    @Override
    public boolean confirmOverwrite(Path path) {
        return ask("File already exists", path + " already exists.\nDo you want to overwrite it?",
                "Yes, overwrite", "No, skip");
    }

    @Override
    public boolean confirmThirdPartyUse() {
        return ask("LLM Service",
                "Free-text requirements will be sent to the configured LLM Service.\nContinue?", "Continue", "Cancel");
    }

    @Override
    public boolean acceptNormalization(String original, String normalized) {
        return ask("Normalize free-text requirement", "Original text:\n" + original
                + "\n\nNormalized by the LLM Service (valid EARS):\n" + normalized
                + "\n\nScenarios of an accepted requirement are tagged @llm-normalized.", "Accept", "Reject");
    }

    /** The worker waits here while the dialog is shown on the event thread. */
    private boolean ask(String title, String message, String yes, String no) {
        if (SwingUtilities.isEventDispatchThread()) return dialogs.confirm(content, title, message, yes, no);
        AtomicBoolean answer = new AtomicBoolean();
        try {
            SwingUtilities.invokeAndWait(() -> answer.set(dialogs.confirm(content, title, message, yes, no)));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (InvocationTargetException e) {
            throw new IllegalStateException("the question could not be shown", e.getCause());
        }
        return answer.get();
    }
}
