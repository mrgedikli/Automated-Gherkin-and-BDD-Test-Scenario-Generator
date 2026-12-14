package edu.gtu.cse443.gherkingen.gui;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.util.Arrays;
import java.util.Map;
import javax.swing.UIManager;

/** The colours and the look of the window: the navy and gold of the CURATORES emblem. */
final class Theme {
    static final Color NAVY = new Color(0x14213D);
    static final Color NAVY_LIGHT = new Color(0x27477A);
    static final Color GOLD = new Color(0xF2B134);
    static final Color GREEN = new Color(0x2E9E6B);
    static final Color RED = new Color(0xD1495B);

    private Theme() {}

    static void apply(boolean dark) {
        // The native window decorations are not needed and newer Java versions warn about them.
        System.setProperty("flatlaf.useNativeLibrary", "false");
        FlatLaf.setGlobalExtraDefaults(Map.of(
                "@accentColor", dark ? "#4C86D9" : "#27477A",
                "Button.arc", "10", "Component.arc", "10", "TextComponent.arc", "10",
                "Component.focusWidth", "1", "TabbedPane.showTabSeparators", "true"));
        if (dark) {
            FlatDarkLaf.setup();
        } else {
            FlatLightLaf.setup();
        }
    }

    static boolean isDark() {
        Color background = UIManager.getColor("Panel.background");
        return background != null && background.getRed() < 128;
    }

    static Font code(int size) {
        boolean consolas = !GraphicsEnvironment.isHeadless() && Arrays.asList(GraphicsEnvironment
                .getLocalGraphicsEnvironment().getAvailableFontFamilyNames()).contains("Consolas");
        return new Font(consolas ? "Consolas" : Font.MONOSPACED, Font.PLAIN, size);
    }
}
