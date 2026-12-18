package edu.gtu.cse443.gherkingen.gui;

import edu.gtu.cse443.gherkingen.control.ExportControl;
import edu.gtu.cse443.gherkingen.control.FileProblems;
import edu.gtu.cse443.gherkingen.control.GenerationControl;
import edu.gtu.cse443.gherkingen.control.GenerationResult;
import edu.gtu.cse443.gherkingen.control.JiraControl;
import edu.gtu.cse443.gherkingen.control.JiraSetup;
import edu.gtu.cse443.gherkingen.control.LlmConfigurationWriter;
import edu.gtu.cse443.gherkingen.control.LlmSetup;
import edu.gtu.cse443.gherkingen.jira.IssueConverter;
import edu.gtu.cse443.gherkingen.jira.JiraUnavailableException;
import edu.gtu.cse443.gherkingen.control.UserInteraction;
import edu.gtu.cse443.gherkingen.llm.LlmSettings;
import edu.gtu.cse443.gherkingen.llm.NormalizationControl;
import edu.gtu.cse443.gherkingen.model.GenerationSession;
import edu.gtu.cse443.gherkingen.model.InputFormat;
import edu.gtu.cse443.gherkingen.model.OutputFormat;
import edu.gtu.cse443.gherkingen.model.SessionState;
import edu.gtu.cse443.gherkingen.output.ErrorReportFormatter;
import edu.gtu.cse443.gherkingen.output.GherkinFormatter;
import edu.gtu.cse443.gherkingen.control.Summary;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridLayout;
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
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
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
    private final JiraSetup jira;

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
    final JMenuItem jiraItem = item("Import from Jira...", this::importFromJira);
    final JMenuItem attachItem = item("Attach to Jira issue...", this::attachToJira);
    final JMenuItem llmItem = item("LLM settings...", this::editLlmSettings);
    /** The files of the last export; empty until something has been written. */
    private List<Path> exportedFiles = List.of();
    /** Where an import is saved; the next run reads it. Tests change it. */
    Path jiraFile = Path.of(System.getProperty("user.home"), ".gherkingen", "jira", "jira-requirements.txt");
    /** Completes when the running Jira import has been shown. */
    CompletableFuture<Void> jiraFinished = CompletableFuture.completedFuture(null);
    final GherkinPane preview = new GherkinPane();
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
    private final StatCard[] counts = new StatCard[5];
    private final JLabel llmBadge = new JLabel();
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
        this(dialogs, llm, JiraSetup.system());
    }

    GraphicalInterface(Dialogs dialogs, LlmSetup llm, JiraSetup jira) {
        this.dialogs = dialogs;
        this.llm = llm;
        this.jira = jira;
        attachItem.setEnabled(false);
        build();
    }

    /** Opens the window and returns a latch that is released when it is closed. */
    public static CountDownLatch open() {
        CountDownLatch closed = new CountDownLatch(1);
        SwingUtilities.invokeLater(() -> {
            Theme.apply(false);
            Splash.show(() -> new GraphicalInterface(new SwingDialogs(), LlmSetup.system(), JiraSetup.system()).start(closed));
        });
        return closed;
    }

    JFrame start(CountDownLatch closed) {
        JFrame frame = new JFrame("gherkingen - CURATORES");
        frame.setIconImages(Emblem.icons());
        frame.getRootPane().setDefaultButton(generateButton);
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
        frame.setMinimumSize(new Dimension(760, 560));
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        return frame;
    }

    private void build() {
        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(6, 14, 0, 14));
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
        JPanel top = new JPanel(new BorderLayout(0, 6));
        top.add(header(), BorderLayout.NORTH);
        top.add(form, BorderLayout.CENTER);
        content.add(top, BorderLayout.NORTH);

        summary.setEditable(false);
        summary.setFont(Theme.code(13));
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
        table.setRowHeight(26);
        table.setShowHorizontalLines(true);
        table.setDefaultRenderer(Object.class, new ReportRenderer());
        table.getColumnModel().getColumn(0).setMaxWidth(60);
        table.getColumnModel().getColumn(1).setMaxWidth(100);
        table.getColumnModel().getColumn(2).setPreferredWidth(260);
        table.getColumnModel().getColumn(3).setPreferredWidth(460);
        JScrollPane previewPane = new JScrollPane(preview);
        previewPane.setPreferredSize(new Dimension(820, 380));
        tabs.addTab("Preview", previewPane);
        tabs.addTab("Error report (0)", new JScrollPane(table));
        tabs.addTab("Summary", summaryTab());
        tabs.setBorder(BorderFactory.createEmptyBorder(0, 14, 0, 14));
        content.add(tabs, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBorder(BorderFactory.createEmptyBorder(0, 14, 8, 9));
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

    private JPanel header() {
        JPanel header = new BrandPanel();
        header.setLayout(new BorderLayout(14, 0));
        header.setBorder(BorderFactory.createEmptyBorder(10, 14, 13, 14));
        header.add(new JLabel(new Emblem(58)), BorderLayout.WEST);
        JPanel names = new JPanel(new GridLayout(2, 1));
        names.setOpaque(false);
        JLabel title = new JLabel("gherkingen");
        title.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 24));
        title.setForeground(Color.WHITE);
        JLabel team = new JLabel("by CURATORES  \u00b7  requirements into Gherkin scenarios");
        team.setForeground(Theme.GOLD);
        names.add(title);
        names.add(team);
        header.add(names, BorderLayout.CENTER);
        llmBadge.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
        llmBadge.setOpaque(false);
        header.add(llmBadge, BorderLayout.EAST);
        refreshLlmBadge();
        return header;
    }

    /** The counts of FR-43 in large figures, with the report below. */
    private JPanel summaryTab() {
        String[] names = {"read", "valid", "invalid", "normalized", "scenarios"};
        Color[] colours = {Theme.NAVY_LIGHT, Theme.GREEN, Theme.RED, new Color(0x7A5CC7), new Color(0xB57800)};
        JPanel cards = new JPanel(new GridLayout(1, names.length, 10, 0));
        for (int i = 0; i < names.length; i++) {
            counts[i] = new StatCard(names[i], colours[i]);
            cards.add(counts[i]);
        }
        JPanel tab = new JPanel(new BorderLayout(0, 10));
        tab.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));
        tab.add(cards, BorderLayout.NORTH);
        tab.add(new JScrollPane(summary), BorderLayout.CENTER);
        return tab;
    }

    private void showCounts(Summary counted) {
        int[] values = counted == null ? null : new int[] {counted.read(), counted.valid(), counted.invalid(),
                counted.normalized(), counted.scenarios()};
        for (int i = 0; i < counts.length; i++) {
            counts[i].show(values == null ? "-" : String.valueOf(values[i]));
        }
    }

    /** Errors are marked red and warnings amber. */
    private static final class ReportRenderer extends DefaultTableCellRenderer {
        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focus, int row, int column) {
            // Requirement text is never treated as HTML.
            putClientProperty("html.disable", Boolean.TRUE);
            super.getTableCellRendererComponent(table, value, selected, focus, row, column);
            boolean warning = String.valueOf(table.getValueAt(row, 2)).startsWith("warning: ");
            if (!selected) {
                Color reason = warning ? new Color(0xB57800) : Theme.RED;
                setForeground(column == 2 ? reason : table.getForeground());
            }
            return this;
        }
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
        file.add(jiraItem);
        file.add(attachItem);
        file.add(llmItem);
        file.add(item("Save report...", reportButton::doClick));
        file.add(item("Exit", frame::dispose));
        JMenu generate = new JMenu("Generate");
        generate.add(item("Generate", generateButton::doClick));
        generate.add(item("Export", exportButton::doClick));
        JMenu view = new JMenu("View");
        JCheckBoxMenuItem dark = new JCheckBoxMenuItem("Dark theme");
        dark.addActionListener(e -> theme(frame, dark.isSelected()));
        view.add(dark);
        JMenu help = new JMenu("Help");
        help.add(item("About CURATORES", () -> dialogs.show(content, "About CURATORES",
                "Curatores is Latin for \"those who take care\": in Rome, the officials who looked after "
                        + "public works.\nThe three columns are the three of us, the green mark a passed test.\n\n"
                        + "Emre Kaan \u015eahin, Halit Batuhan Aslan, \u00d6mer Faruk Gedikli\n"
                        + "CSE 443, Gebze Technical University")));
        help.add(item("How to use", () -> dialogs.show(content, "How to use", HelpText.HOW_TO_USE)));
        bar.add(file);
        bar.add(generate);
        bar.add(view);
        bar.add(help);
        return bar;
    }

    private void theme(JFrame frame, boolean dark) {
        Theme.apply(dark);
        SwingUtilities.updateComponentTreeUI(frame);
        if (result != null) preview.showGherkin(preview.getText().replace("\r\n", "\n"));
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

    /** Reads issues from Jira in the background and makes the file that results the input of the next run. */
    private void importFromJira() {
        if (!jiraItem.isEnabled()) return;
        String text = dialogs.askJiraSelection(content).map(String::strip).orElse("");
        if (text.isEmpty()) return;
        List<String> parts = List.of(text.split("[\\s,]+"));
        boolean keys = parts.stream().allMatch(part -> part.matches("[A-Za-z][A-Za-z0-9_]*-\\d+"));
        jiraItem.setEnabled(false);
        status.setText("Reading from Jira...");
        jiraFinished = new CompletableFuture<>();
        CompletableFuture.supplyAsync(() -> {
            try {
                JiraControl control = new JiraControl(jira.gateway(), message -> {});
                var draft = control.importIssues(keys ? parts : null, keys ? null : text);
                // The program's own folder (~/.gherkingen/jira), not a file of the user: replaced on every import.
                Path file = jiraFile;
                control.save(draft, file);
                return new Imported(file, draft);
            } catch (IOException | JiraUnavailableException | IllegalArgumentException e) {
                throw new CompletionException(e);
            }
        }).whenComplete((imported, failure) -> SwingUtilities.invokeLater(() -> jiraImported(imported, failure)));
    }

    /** The header says whether free text can be normalized: settings read and key present. */
    private void refreshLlmBadge() {
        var settings = llm.currentSettings();
        boolean ready = settings.isPresent() && llm.keyIsSet(settings.get().apiKeyVariable());
        llmBadge.setText(ready ? "\u25cf  LLM ready \u00b7 " + settings.get().model() : "\u25cb  LLM not set up");
        llmBadge.setForeground(ready ? new Color(0x5FD3A0) : new Color(255, 255, 255, 160));
        llmBadge.setToolTipText(ready ? "Free text can be normalized (File > LLM settings...)"
                : "File > LLM settings... and the key variable are needed to normalize free text");
    }

    /** Shows the LLM settings of gherkingen.properties and saves a change; the key stays in the environment. */
    void editLlmSettings() {
        var current = llm.currentSettings();
        String variable = current.map(s -> s.apiKeyVariable()).orElse(LlmSettings.DEFAULT_KEY_VARIABLE);
        String note = "The key is read from the environment variable " + variable + ": "
                + (llm.keyIsSet(variable) ? "it is set." : "it is NOT set.");
        String endpoint = current.map(s -> s.endpoint().toString())
                .orElse("https://api.openai.com/v1/chat/completions");
        String model = current.map(s -> s.model()).orElse("");
        dialogs.askLlmSettings(content, endpoint, model, note).ifPresent(choice -> {
            try {
                new LlmConfigurationWriter().save(llm.configurationFile(), choice.endpoint(), choice.model());
                status.setText("LLM settings saved to " + llm.configurationFile() + ".");
                refreshLlmBadge();
            } catch (IOException e) {
                dialogs.show(content, "INPUT ERROR", FileProblems.explain(e));
            }
        });
    }

    /** Attaches the files of the last export to a Jira issue, after a question, in the background. */
    private void attachToJira() {
        if (!attachItem.isEnabled() || exportedFiles.isEmpty()) return;
        String key = dialogs.askJiraIssue(content).map(String::strip).orElse("");
        if (key.isEmpty()) return;
        if (!key.matches("[A-Za-z][A-Za-z0-9_]*-\\d+")) {
            dialogs.show(content, "INPUT ERROR", "\"" + key + "\" is not an issue key such as SHOP-12.");
            return;
        }
        String issue = key.toUpperCase(java.util.Locale.ROOT);
        List<Path> files = exportedFiles;
        String address;
        try {
            address = jira.address();
        } catch (IOException e) {
            dialogs.show(content, "INPUT ERROR", FileProblems.explain(e));
            return;
        }
        // Files leave the computer here: nothing is sent without a yes (NFR-33).
        if (!confirmJiraUpload(address, issue, files)) return;
        attachItem.setEnabled(false);
        status.setText("Attaching to " + issue + "...");
        jiraFinished = new CompletableFuture<>();
        CompletableFuture.supplyAsync(() -> {
            try {
                return new JiraControl(jira.gateway(), message -> {}).publish(issue, files, true);
            } catch (IOException | JiraUnavailableException e) {
                throw new CompletionException(e);
            }
        }).whenComplete((count, failure) -> SwingUtilities.invokeLater(() -> {
            attachItem.setEnabled(!exportedFiles.isEmpty());
            if (failure != null) {
                Throwable cause = failure.getCause() != null ? failure.getCause() : failure;
                status.setText("Attaching failed.");
                dialogs.show(content, "Attach to Jira issue", "INPUT ERROR: "
                        + (cause instanceof IOException io ? FileProblems.explain(io) : cause.getMessage()));
            } else {
                status.setText("Attached " + count + " files to " + issue + ".");
            }
            jiraFinished.complete(null);
        }));
    }

    @Override
    public boolean confirmJiraUpload(String address, String key, List<Path> files) {
        return ask("Attach to Jira", files.size() + " file(s) will be attached to " + key + " at " + address
                + ", with a comment that lists them.\nContinue?", "Attach", "Cancel");
    }

    private record Imported(Path file, IssueConverter.Draft draft) {}

    private void jiraImported(Imported imported, Throwable failure) {
        jiraItem.setEnabled(generateButton.isEnabled());
        if (failure != null) {
            Throwable cause = failure instanceof CompletionException && failure.getCause() != null
                    ? failure.getCause() : failure;
            String reason = cause instanceof IOException io ? FileProblems.explain(io) : cause.getMessage();
            status.setText("Jira import failed.");
            dialogs.show(content, "Import from Jira", "INPUT ERROR: " + reason);
        } else {
            inputField.setText(imported.file().toString());
            var draft = imported.draft();
            status.setText("Imported " + draft.issues() + " issues from Jira. Press Generate.");
            if (draft.freeText() > 0) {
                dialogs.show(content, "Import from Jira", draft.freeText() + " of " + draft.issues()
                        + " issues hold neither a user story nor a \"shall\" sentence. They are free text: "
                        + "rewrite them, or turn on the LLM normalization.");
            }
        }
        jiraFinished.complete(null);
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
        showCounts(null);
        errors.setRowCount(0);
        exportedFiles = List.of();
        attachItem.setEnabled(false);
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
                negative, boundary, normalize, browseInput, browseDirectory, openItem, jiraItem}) {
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
        preview.showGherkin(text.toString());
        errors.setRowCount(0);
        for (var entry : generated.report().entries()) {
            errors.addRow(new Object[] {entry.lineNumber(), entry.requirementId(),
                    (entry.isError() ? "" : "warning: ") + entry.reason(),
                    entry.expectedPattern() + " - " + entry.hint()});
        }
        tabs.setTitleAt(1, "Error report (" + errors.getRowCount() + ")");
        showCounts(generated.summary());
        summary.setText(generated.report().isEmpty() ? "No errors or warnings."
                : new ErrorReportFormatter().render(generated.report()));
        summary.setCaretPosition(0);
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
        exportedFiles = outcome.written().stream().map(file -> file.path()).toList();
        attachItem.setEnabled(!exportedFiles.isEmpty());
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
