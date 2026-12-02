package com.practicewithkoda;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.UIManager;
import javax.swing.border.CompoundBorder;
import javax.swing.border.LineBorder;
import javax.swing.border.Border;

final class DesktopTheme {
    private static final Color DARK_SURFACE = new Color(34, 44, 46);
    private static final Color DARK_TEXT = new Color(230, 239, 238);
    private static boolean dark;

    private DesktopTheme() {}

    static boolean installLookAndFeel(boolean enabled) {
        try {
            // The standalone JDK scripts can still run without Maven dependencies.
            String type = enabled ? "FlatDarkLaf" : "FlatLightLaf";
            Class<?> laf = Class.forName("com.formdev.flatlaf." + type);
            UIManager.setLookAndFeel((javax.swing.LookAndFeel) laf.getConstructor().newInstance());
            UIManager.put("Button.arc", 10);
            UIManager.put("Component.arc", 8);
            UIManager.put("Component.focusWidth", 0);
            UIManager.put("defaultFont", new javax.swing.plaf.FontUIResource("Segoe UI", java.awt.Font.PLAIN, 14));
            return true;
        } catch (ReflectiveOperationException | javax.swing.UnsupportedLookAndFeelException ex) {
            return false;
        }
    }

    static boolean isDark() { return dark; }
    static Color surface(Color light) { return dark ? DARK_SURFACE : light; }
    static Color ink(Color light) { return dark ? DARK_TEXT : light; }

    static void apply(Container root, boolean enabled) {
        boolean refresh = dark != enabled && installLookAndFeel(enabled);
        dark = enabled;
        UIManager.put("control", enabled ? DARK_SURFACE : new Color(244, 247, 246));
        UIManager.put("nimbusLightBackground", enabled ? new Color(41, 53, 55) : Color.WHITE);
        UIManager.put("text", enabled ? DARK_TEXT : new Color(32, 37, 35));
        if (refresh) javax.swing.SwingUtilities.updateComponentTreeUI(root);
        recolor(root);
        root.repaint();
    }

    static void recolor(Component component) {
        if (component instanceof JComponent jc) {
            if (jc.getClientProperty("koda.originalForeground") == null)
                jc.putClientProperty("koda.originalForeground", component.getForeground());
            if (jc.getClientProperty("koda.originalBackground") == null)
                jc.putClientProperty("koda.originalBackground", component.getBackground());
            Color fore = (Color) jc.getClientProperty("koda.originalForeground");
            Color back = (Color) jc.getClientProperty("koda.originalBackground");
            boolean paper = Boolean.TRUE.equals(jc.getClientProperty("koda.musicPaper"));
            if (fore != null) component.setForeground(dark && !paper ? DARK_TEXT : fore);
            // Command fills and selected navigation buttons have their own colors.
            if (!(jc instanceof AbstractButton) && back != null)
                component.setBackground(dark && !paper ? DARK_SURFACE : back);
            if (jc.getClientProperty("koda.originalBorder") == null && jc.getBorder() != null)
                jc.putClientProperty("koda.originalBorder", jc.getBorder());
            if (jc.getClientProperty("koda.originalBorder") instanceof Border border)
                jc.setBorder(dark ? darkBorder(border) : border);
        }
        if (component instanceof Container container) for (Component child : container.getComponents()) recolor(child);
    }

    private static Border darkBorder(Border border) {
        if (border instanceof LineBorder line)
            return new LineBorder(new Color(66, 86, 88), line.getThickness(), line.getRoundedCorners());
        if (border instanceof CompoundBorder compound)
            return new CompoundBorder(darkBorder(compound.getOutsideBorder()), darkBorder(compound.getInsideBorder()));
        return border;
    }
}
