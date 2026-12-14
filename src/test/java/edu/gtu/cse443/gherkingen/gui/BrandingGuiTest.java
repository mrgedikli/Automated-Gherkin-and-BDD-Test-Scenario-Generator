package edu.gtu.cse443.gherkingen.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.awt.Dimension;
import java.awt.image.BufferedImage;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;

/** The emblem, the splash picture and the preview are painted without a display. */
class BrandingGuiTest {
    @Test
    void theEmblemIsDrawnAtEveryIconSize() {
        for (var icon : Emblem.icons()) {
            BufferedImage image = (BufferedImage) icon;
            assertEquals(0, image.getRGB(0, 0) >>> 24, "the corner is transparent");
            assertNotEquals(0, image.getRGB(image.getWidth() / 2, image.getHeight() / 2) >>> 24);
        }
    }

    @Test
    void theSplashAndTheEmptyPreviewPaint() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JPanel splash = Splash.content(new JProgressBar());
            paint(splash, splash.getPreferredSize());
            GherkinPane preview = new GherkinPane();
            paint(preview, new Dimension(600, 400));
            preview.showGherkin("Feature: A\n  @R @positive\n  Scenario: B <c>\n    Given d\n      | e |\n");
            paint(preview, new Dimension(600, 400));
        });
    }

    private static void paint(javax.swing.JComponent component, Dimension size) {
        component.setSize(size);
        component.doLayout();
        BufferedImage image = new BufferedImage(size.width, size.height, BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics();
        component.paint(graphics);
        graphics.dispose();
    }
}
