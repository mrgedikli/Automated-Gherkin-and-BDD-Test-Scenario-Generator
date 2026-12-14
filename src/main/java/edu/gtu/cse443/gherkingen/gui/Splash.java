package edu.gtu.cse443.gherkingen.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.SwingConstants;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JWindow;
import javax.swing.Timer;

/** The welcome picture shown while the window opens; a click skips it. */
final class Splash {
    private static final int STEPS = 50;

    private Splash() {}

    static JPanel content(JProgressBar progress) {
        JPanel panel = new BrandPanel();
        panel.setLayout(new BorderLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(26, 48, 18, 48));
        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new GridBagLayout());
        center(text, new JLabel(new Emblem(150), SwingConstants.CENTER));
        center(text, (JComponent) Box.createVerticalStrut(14));
        center(text, label("C U R A T O R E S", Font.BOLD, 30, Theme.GOLD));
        center(text, label("those who take care", Font.ITALIC, 14, new Color(0xC9D3E6)));
        center(text, (JComponent) Box.createVerticalStrut(16));
        center(text, label("Welcome to gherkingen", Font.BOLD, 18, Color.WHITE));
        center(text, label("Requirements in, Gherkin scenarios out", Font.PLAIN, 14, Color.WHITE));
        center(text, (JComponent) Box.createVerticalStrut(16));
        center(text, label("Emre Kaan \u015eahin \u00b7 Halit Batuhan Aslan \u00b7 \u00d6mer Faruk Gedikli",
                Font.PLAIN, 12, new Color(0xC9D3E6)));
        center(text, label("CSE 443 \u00b7 Gebze Technical University", Font.PLAIN, 12, new Color(0xC9D3E6)));
        center(text, (JComponent) Box.createVerticalStrut(16));
        panel.add(text, BorderLayout.CENTER);
        progress.setBorderPainted(false);
        progress.setForeground(Theme.GOLD);
        progress.setBackground(Theme.NAVY_LIGHT);
        panel.add(progress, BorderLayout.SOUTH);
        // A fixed width leaves room for text that a scaled display draws wider than it was measured.
        panel.setPreferredSize(new Dimension(540, panel.getPreferredSize().height));
        return panel;
    }

    /** Shows the splash screen and then runs the action, once. */
    static void show(Runnable then) {
        JWindow window = new JWindow();
        JProgressBar progress = new JProgressBar(0, STEPS);
        window.setContentPane(content(progress));
        window.pack();
        window.setLocationRelativeTo(null);
        window.setIconImages(Emblem.icons());
        Timer timer = new Timer(40, null);
        Runnable close = () -> {
            if (!timer.isRunning()) return;
            timer.stop();
            window.dispose();
            then.run();
        };
        timer.addActionListener(e -> {
            progress.setValue(progress.getValue() + 1);
            if (progress.getValue() >= STEPS) close.run();
        });
        window.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                close.run();
            }
        });
        window.setVisible(true);
        timer.start();
    }

    private static JLabel label(String text, int style, int size, Color color) {
        JLabel label = new JLabel(text, SwingConstants.CENTER);
        label.setFont(new Font(Font.SANS_SERIF, style, size));
        label.setForeground(color);
        return label;
    }

    /** One row each, as wide as the panel. */
    private static void center(JPanel panel, JComponent component) {
        GridBagConstraints at = new GridBagConstraints();
        at.gridx = 0;
        at.weightx = 1;
        at.fill = GridBagConstraints.HORIZONTAL;
        panel.add(component, at);
    }
}
