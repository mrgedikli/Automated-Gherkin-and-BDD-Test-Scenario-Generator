package edu.gtu.cse443.gherkingen.gui;

import java.awt.Color;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

/** One count of the summary: a large figure on a rounded card with a bright edge on top. */
final class StatCard extends JPanel {
    private static final long serialVersionUID = 1L;
    private final Color colour;
    private final JLabel figure = new JLabel("-", SwingConstants.CENTER);

    StatCard(String name, Color colour) {
        super(new GridLayout(2, 1));
        this.colour = colour;
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(12, 8, 10, 8));
        figure.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 30));
        figure.setForeground(Color.WHITE);
        JLabel label = new JLabel(name.toUpperCase(), SwingConstants.CENTER);
        label.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
        label.setForeground(new Color(255, 255, 255, 215));
        add(figure);
        add(label);
    }

    void show(String text) {
        figure.setText(text);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(colour);
        g.fillRoundRect(0, 0, getWidth(), getHeight(), 16, 16);
        g.setColor(new Color(255, 255, 255, 60));
        g.fillRoundRect(0, 0, getWidth(), getHeight() / 2, 16, 16);
        g.setColor(colour);
        g.fillRect(0, getHeight() / 4, getWidth(), getHeight() / 4);
        g.setColor(Theme.GOLD);
        g.fillRoundRect(14, 0, getWidth() - 28, 3, 3, 3);
        g.dispose();
        super.paintComponent(graphics);
    }
}
