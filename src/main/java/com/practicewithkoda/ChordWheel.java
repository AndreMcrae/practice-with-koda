package com.practicewithkoda;

import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.*;

final class ChordWheel {
    private static final String[] DEGREES = {"I", "II", "III", "IV", "V", "VI", "VII", "*"};
    private static final String[] FIGURES = {"", "6", "6/4", "7", "6/5", "4/3", "4/2"};
    private ChordWheel() {}

    static List<String> variants(int group) {
        if (group == 7) return List.of("V/V", "V/V  6", "V/V  7", "V/V  6/5", "N", "N  6", "Ger+6", "Fr+6", "It+6");
        String degree = DEGREES[group];
        List<String> choices = new ArrayList<>();
        for (String figure : FIGURES) choices.add(format(degree, figure));
        return choices;
    }

    private static String format(String name, String figure) {
        return figure.isEmpty() ? name : name + "  " + figure;
    }

    static void show(JButton anchor, Consumer<String> selected) {
        JPopupMenu popup = new JPopupMenu();
        JPanel wheel = new JPanel(null) {
            @Override protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(new Color(238, 245, 243));
                g.fillOval(11, 54, 162, 162);
                g.setColor(new Color(198, 219, 212));
                g.drawOval(11, 54, 162, 162);
                g.setColor(new Color(18, 107, 101));
                g.setFont(new Font("Segoe UI", Font.BOLD, 12));
                g.drawString("Degree", 70, 139);
                g.dispose();
            }
        };
        wheel.setBackground(Color.WHITE);
        wheel.setPreferredSize(new Dimension(390, 290));
        popup.add(wheel);
        JPanel variants = new JPanel(null);
        variants.setOpaque(false);
        variants.setBounds(157, 0, 233, 290);
        wheel.add(variants);
        JCheckBox minor = new JCheckBox("Minor");
        minor.setBounds(16, 236, 76, 24);
        JCheckBox diminished = new JCheckBox("Dim.");
        diminished.setBounds(90, 236, 76, 24);
        wheel.add(minor);
        wheel.add(diminished);
        int[] group = {0};
        Runnable expand = () -> {
            variants.removeAll();
            List<String> values = variants(group[0]);
            for (int i = 0; i < values.size(); i++) {
                String value = values.get(i);
                if (group[0] < 7 && (minor.isSelected() || diminished.isSelected())) {
                    String degree = DEGREES[group[0]];
                    value = degree.toLowerCase(java.util.Locale.ROOT) + (diminished.isSelected() ? "o" : "")
                            + value.substring(degree.length());
                }
                String choice = value;
                JButton option = Main.button(choice);
                double offset = (i - (values.size() - 1) / 2.0) / ((values.size() - 1) / 2.0);
                option.setBounds(10 + (int) (86 * Math.sqrt(1 - offset * offset)),
                        132 + (int) (120 * offset), 115, 26);
                option.addActionListener(e -> {
                    popup.setVisible(false);
                    selected.accept(choice);
                });
                variants.add(option);
            }
            variants.revalidate();
            variants.repaint();
        };
        minor.addActionListener(e -> { if (minor.isSelected()) diminished.setSelected(false); expand.run(); });
        diminished.addActionListener(e -> { if (diminished.isSelected()) minor.setSelected(false); expand.run(); });
        for (int i = 0; i < DEGREES.length; i++) {
            int index = i;
            double angle = i * Math.PI / 4 - Math.PI / 2;
            JButton sector = Main.button(DEGREES[i]);
            sector.setBorder(BorderFactory.createEmptyBorder());
            sector.setBounds(92 + (int) (62 * Math.cos(angle)) - 22,
                    135 + (int) (62 * Math.sin(angle)) - 18, 44, 36);
            Runnable select = () -> { group[0] = index; expand.run(); };
            sector.addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent event) {
                    if (group[0] != index) select.run();
                }
            });
            sector.addActionListener(e -> select.run());
            wheel.add(sector);
        }
        expand.run();
        popup.show(anchor, 0, anchor.getHeight());
    }
}
