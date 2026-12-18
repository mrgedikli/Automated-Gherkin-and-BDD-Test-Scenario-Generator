package edu.gtu.cse443.gherkingen.gui;

import java.awt.Component;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import javax.swing.BorderFactory;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.UIManager;
import javax.swing.filechooser.FileNameExtensionFilter;

final class SwingDialogs implements Dialogs {
    @Override
    public boolean confirm(Component parent, String title, String message, String yes, String no) {
        Object[] choices = {yes, no};
        // The safe answer is preselected.
        return JOptionPane.showOptionDialog(parent, text(message), title, JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE, null, choices, no) == 0;
    }

    @Override
    public void show(Component parent, String title, String message) {
        JOptionPane.showMessageDialog(parent, text(message), title, JOptionPane.INFORMATION_MESSAGE);
    }

    /** Plain text: a requirement that starts with "<html>" must not be rendered. */
    private JScrollPane text(String message) {
        // Long paths wrap, so the height counts the wrapped lines.
        boolean long_ = message.length() > 1500;
        int columns = long_ ? 90 : 55;
        int rows = message.lines().mapToInt(line -> 1 + line.length() / columns).sum();
        JTextArea area = new JTextArea(message, Math.min(long_ ? 26 : 14, rows + 1), columns);
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setOpaque(false);
        area.setFont(UIManager.getFont("Label.font"));
        JScrollPane pane = new JScrollPane(area);
        pane.setBorder(BorderFactory.createEmptyBorder());
        pane.setOpaque(false);
        pane.getViewport().setOpaque(false);
        return pane;
    }

    @Override
    public Optional<Path> chooseInput(Component parent) {
        JFileChooser chooser = new JFileChooser(".");
        chooser.setFileFilter(new FileNameExtensionFilter("Requirements (*.txt, *.md)", "txt", "md"));
        return chooser.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION
                ? Optional.of(chooser.getSelectedFile().toPath()) : Optional.empty();
    }

    @Override
    public Optional<LlmChoice> askLlmSettings(Component parent, String endpoint, String model, String keyNote) {
        javax.swing.JTextField address = new javax.swing.JTextField(endpoint, 38);
        javax.swing.JTextField name = new javax.swing.JTextField(model, 38);
        javax.swing.JLabel note = new javax.swing.JLabel(keyNote);
        javax.swing.JPanel panel = new javax.swing.JPanel(new java.awt.GridLayout(0, 1, 0, 4));
        panel.add(new javax.swing.JLabel("Address of the service (https):"));
        panel.add(address);
        panel.add(new javax.swing.JLabel("Model name:"));
        panel.add(name);
        panel.add(note);
        int answer = JOptionPane.showConfirmDialog(parent, panel, "LLM settings", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE);
        return answer == JOptionPane.OK_OPTION ? Optional.of(new LlmChoice(address.getText(), name.getText()))
                : Optional.empty();
    }

    @Override
    public Optional<String> askJiraIssue(Component parent) {
        Object answer = JOptionPane.showInputDialog(parent, "Issue that receives the files (for example SHOP-12):",
                "Attach to Jira issue", JOptionPane.QUESTION_MESSAGE, null, null, "");
        return answer == null ? Optional.empty() : Optional.of(answer.toString());
    }

    @Override
    public Optional<String> askJiraSelection(Component parent) {
        Object answer = JOptionPane.showInputDialog(parent,
                "Issue keys (for example SHOP-1 SHOP-2) or a JQL query (for example project = SHOP):",
                "Import from Jira", JOptionPane.QUESTION_MESSAGE, null, null, "");
        return answer == null ? Optional.empty() : Optional.of(answer.toString());
    }

    @Override
    public Optional<Path> chooseDirectory(Component parent) {
        JFileChooser chooser = new JFileChooser(".");
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        return chooser.showDialog(parent, "Select folder") == JFileChooser.APPROVE_OPTION
                ? Optional.of(chooser.getSelectedFile().toPath()) : Optional.empty();
    }

    @Override
    public Optional<Path> chooseReportFile(Component parent) {
        JFileChooser chooser = new JFileChooser(".");
        chooser.setSelectedFile(new java.io.File("errors.txt"));
        if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) return Optional.empty();
        Path path = chooser.getSelectedFile().toPath();
        boolean replace = !Files.exists(path) || confirm(parent, "File already exists",
                path + " already exists. Do you want to overwrite it?", "Yes, overwrite", "No");
        return replace ? Optional.of(path) : Optional.empty();
    }
}
