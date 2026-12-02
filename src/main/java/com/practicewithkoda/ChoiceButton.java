package com.practicewithkoda;

import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import javax.swing.*;

/** Mutually exclusive choices that stay visible without opening a menu. */
final class ChoiceButton<T> extends JPanel {
    private final T[] items;
    private final JToggleButton[] buttons;
    private int selected;

    ChoiceButton(T[] items) {
        this(items, Math.min(items.length, 4), false);
    }

    ChoiceButton(T[] items, int columns, boolean primary) {
        super(new GridLayout(0, columns, primary ? 8 : 4, 4));
        this.items = items.clone();
        setOpaque(false);
        buttons = new JToggleButton[items.length];
        ButtonGroup group = new ButtonGroup();
        for (int i = 0; i < items.length; i++) {
            int index = i;
            JToggleButton button = new JToggleButton(items[i].toString()) {
                @Override protected void paintComponent(java.awt.Graphics graphics) {
                    java.awt.Color fill = isSelected() ? new java.awt.Color(18, 107, 101)
                            : primary ? (DesktopTheme.isDark() ? new java.awt.Color(48, 65, 84) : new java.awt.Color(224, 234, 246))
                            : DesktopTheme.surface(new java.awt.Color(232, 239, 237));
                    graphics.setColor(fill);
                    graphics.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
                    super.paintComponent(graphics);
                }
                @Override public java.awt.Color getForeground() {
                    return isSelected() ? java.awt.Color.WHITE
                            : DesktopTheme.ink(new java.awt.Color(32, 37, 35));
                }
            };
            button.setUI(new javax.swing.plaf.basic.BasicToggleButtonUI());
            if (primary) button.setFont(new java.awt.Font("Segoe UI", java.awt.Font.BOLD, 14));
            button.setContentAreaFilled(false);
            button.setOpaque(false);
            button.setBorder(new javax.swing.border.EmptyBorder(primary ? 12 : 7, 8, primary ? 12 : 7, 8));
            buttons[i] = button;
            button.addActionListener(e -> select(index));
            group.add(button);
            add(button);
        }
        buttons[0].setSelected(true);
    }

    void select(int index) {
        buttons[index].setSelected(true);
        if (index == selected) return;
        selected = index;
        for (ActionListener listener : listenerList.getListeners(ActionListener.class))
            listener.actionPerformed(new ActionEvent(this, ActionEvent.ACTION_PERFORMED, "selection"));
    }

    int getSelectedIndex() { return selected; }
    T getSelectedItem() { return items[selected]; }
    void addActionListener(ActionListener listener) { listenerList.add(ActionListener.class, listener); }
}
