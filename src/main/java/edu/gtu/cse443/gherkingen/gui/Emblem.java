package edu.gtu.cse443.gherkingen.gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;
import javax.swing.Icon;

/**
 * The CURATORES emblem. "Curatores" is Latin for those who take care; in Rome they were the officials who
 * looked after public works. The three columns stand for the three team members, the green mark for a
 * passed test. It is drawn in code, so it stays sharp at every size.
 */
final class Emblem implements Icon {
    private final int size;

    Emblem(int size) {
        this.size = size;
    }

    /** The window and task bar icons. */
    static List<Image> icons() {
        return List.of(image(16), image(32), image(48), image(64), image(128), image(256));
    }

    static BufferedImage image(int size) {
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        draw(graphics, size);
        graphics.dispose();
        return image;
    }

    /** Draws on a square of the given size; the design is laid out on a 100 by 100 grid. */
    static void draw(Graphics2D target, int size) {
        Graphics2D g = (Graphics2D) target.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.scale(size / 100.0, size / 100.0);
        g.setColor(Theme.NAVY);
        g.fill(new Ellipse2D.Double(1, 1, 98, 98));
        g.setColor(Theme.GOLD);
        g.setStroke(new BasicStroke(3.5f));
        g.draw(new Ellipse2D.Double(5, 5, 90, 90));

        Path2D pediment = new Path2D.Double();
        pediment.moveTo(20, 36);
        pediment.lineTo(50, 17);
        pediment.lineTo(80, 36);
        pediment.closePath();
        g.fill(pediment);
        g.setColor(Color.WHITE);
        g.fill(new Rectangle2D.Double(23, 39, 54, 5));
        for (int x : new int[] {28, 45, 62}) {
            g.fill(new RoundRectangle2D.Double(x, 46, 10, 27, 3, 3));
        }
        g.fill(new Rectangle2D.Double(23, 75, 54, 5));
        g.setColor(Theme.GOLD);
        g.fill(new Rectangle2D.Double(19, 81, 62, 4));

        g.setColor(Theme.NAVY);
        g.fill(new Ellipse2D.Double(60, 60, 34, 34));
        g.setColor(Theme.GREEN);
        g.fill(new Ellipse2D.Double(63, 63, 28, 28));
        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke(4.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D check = new Path2D.Double();
        check.moveTo(70, 77);
        check.lineTo(75, 82);
        check.lineTo(84, 72);
        g.draw(check);
        g.dispose();
    }

    @Override
    public void paintIcon(Component component, Graphics graphics, int x, int y) {
        Graphics2D g = (Graphics2D) graphics.create(x, y, size, size);
        draw(g, size);
        g.dispose();
    }

    @Override
    public int getIconWidth() {
        return size;
    }

    @Override
    public int getIconHeight() {
        return size;
    }
}
