package edu.gtu.cse443.gherkingen.gui;

import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Graphics;
import javax.swing.JPanel;

/** A panel painted with the navy gradient of the header and the splash screen. */
class BrandPanel extends JPanel {
    private static final long serialVersionUID = 1L;

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setPaint(new GradientPaint(0, 0, Theme.NAVY, getWidth(), getHeight(), Theme.NAVY_LIGHT));
        g.fillRect(0, 0, getWidth(), getHeight());
        g.setColor(Theme.GOLD);
        g.fillRect(0, getHeight() - 3, getWidth(), 3);
        g.dispose();
    }
}
