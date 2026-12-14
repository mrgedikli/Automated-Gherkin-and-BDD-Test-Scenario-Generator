package edu.gtu.cse443.gherkingen.gui;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.JTextPane;
import javax.swing.UIManager;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

/** The preview, with keywords, tags and placeholders in colour. */
final class GherkinPane extends JTextPane {
    private static final long serialVersionUID = 1L;
    private static final String[] PARTS_NAMES = {"head", "step", "tag", "row", "value"};
    private static final Pattern PARTS = Pattern.compile(
            "(?m)^[ \\t]*(?:(?<head>(?:Feature|Background|Scenario Outline|Scenario|Examples):)"
                    + "|(?<step>(?:Given|When|Then|And)\\b)|(?<tag>@.*$)|(?<row>\\|.*$))|(?<value><[^<>\n]+>)");

    GherkinPane() {
        setEditable(false);
        setFont(Theme.code(14));
        setMargin(new Insets(10, 12, 10, 12));
    }

    void showGherkin(String text) {
        setText("");
        StyledDocument document = getStyledDocument();
        try {
            document.insertString(0, text, null);
        } catch (BadLocationException e) {
            throw new IllegalStateException(e);
        }
        boolean dark = Theme.isDark();
        Matcher match = PARTS.matcher(text);
        while (match.find()) {
            for (String part : PARTS_NAMES) {
                if (match.group(part) == null) continue;
                SimpleAttributeSet style = new SimpleAttributeSet();
                StyleConstants.setForeground(style, colour(part, dark));
                StyleConstants.setBold(style, part.equals("head") || part.equals("step"));
                document.setCharacterAttributes(match.start(part), match.end(part) - match.start(part), style, false);
            }
        }
        setCaretPosition(0);
    }

    private static Color colour(String part, boolean dark) {
        return switch (part) {
            case "head" -> new Color(dark ? 0xF2B134 : 0x9A5B00);
            case "step" -> new Color(dark ? 0x6EA8FE : 0x1F4E9C);
            case "tag" -> new Color(dark ? 0x5FD3A0 : 0x1E7A50);
            case "value" -> new Color(dark ? 0xE59BD0 : 0x8E2C74);
            default -> new Color(dark ? 0xB8C0CC : 0x55606E);
        };
    }

    /** Long lines scroll sideways instead of wrapping. */
    @Override
    public boolean getScrollableTracksViewportWidth() {
        return getParent() == null || getUI().getPreferredSize(this).width <= getParent().getWidth();
    }

    /** An empty preview shows the emblem and what to do next. */
    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (getDocument().getLength() > 0) return;
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int size = 130;
        int top = Math.max(10, getHeight() / 2 - size + 30);
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.35f));
        Graphics2D emblem = (Graphics2D) g.create((getWidth() - size) / 2, top, size, size);
        Emblem.draw(emblem, size);
        emblem.dispose();
        g.setComposite(AlphaComposite.SrcOver);
        g.setFont(UIManager.getFont("Label.font"));
        g.setColor(Color.GRAY);
        String hint = "Choose a requirements file and press Generate.";
        g.drawString(hint, (getWidth() - g.getFontMetrics().stringWidth(hint)) / 2, top + size + 28);
        g.dispose();
    }
}
