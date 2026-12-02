package com.practicewithkoda;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.JComponent;
import javax.swing.AbstractAction;
import javax.swing.KeyStroke;

/** Shared Part Writing pointer: the snapped ghost replaces the mouse only over a valid staff target. */
abstract class StaffNoteEntry extends JComponent {
    record Preview(int x, int y, int space, int ticks, boolean rest, int staffTop, boolean available, boolean stemUp) {
        Preview(int x, int y, int space, int ticks, boolean rest, int staffTop, boolean available) {
            this(x, y, space, ticks, rest, staffTop, available, true);
        }
    }

    private final Cursor noteCursor = MusicGlyphs.previewCursor();
    private Point pointer;
    private boolean keyboard;

    StaffNoteEntry() {
        setFocusable(true);
        bind("LEFT", () -> navigate(-1, 0));
        bind("RIGHT", () -> navigate(1, 0));
        bind("UP", () -> navigate(0, -1));
        bind("DOWN", () -> navigate(0, 1));
        bind("ENTER", () -> keyboardEdit(MouseEvent.BUTTON1));
        bind("DELETE", () -> keyboardEdit(MouseEvent.BUTTON3));
        addFocusListener(new java.awt.event.FocusAdapter() {
            @Override public void focusLost(java.awt.event.FocusEvent e) {
                if (keyboard) move(null);
            }
        });
        MouseAdapter mouse = new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { move(e.getPoint()); }
            @Override public void mouseMoved(MouseEvent e) { move(e.getPoint()); }
            @Override public void mouseExited(MouseEvent e) { move(null); }
            @Override public void mousePressed(MouseEvent e) {
                if (previewAt(e.getPoint()) != null) requestFocusInWindow();
                move(e.getPoint());
                if (pointer != null && previewAt(pointer) != null) edit(e);
                refreshPointer();
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    private void move(Point point) {
        keyboard = false;
        pointer = point;
        refreshPointer();
    }

    abstract Preview previewAt(Point point);
    abstract void edit(MouseEvent event);

    Point keyboardOrigin() { return null; }
    Point keyboardMove(Point from, int dx, int dy) { return from; }

    private void bind(String key, Runnable action) {
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(key), key);
        getActionMap().put(key, new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { action.run(); }
        });
    }

    private void navigate(int dx, int dy) {
        Point from = pointer != null && previewAt(pointer) != null ? pointer : keyboardOrigin();
        if (from == null) return;
        Point next = keyboardMove(from, dx, dy);
        if (next == null || previewAt(next) == null) next = from;
        if (previewAt(next) == null) return;
        keyboard = true;
        pointer = next;
        var note = previewAt(pointer);
        scrollRectToVisible(new java.awt.Rectangle(note.x() - 24, note.y() - 40, 48, 80));
        refreshPointer();
    }

    private void keyboardEdit(int button) {
        if (pointer == null || previewAt(pointer) == null) navigate(0, 0);
        if (pointer == null || previewAt(pointer) == null) return;
        keyboard = true;
        Point position = pointer;
        edit(new MouseEvent(this, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0,
                position.x, position.y, 1, false, button));
        refreshPointer();
    }

    final void refreshPointer() {
        setCursor(!keyboard && pointer != null && previewAt(pointer) != null ? noteCursor : Cursor.getDefaultCursor());
        repaint();
    }

    final void paintPreview(Graphics2D g) {
        Preview ghost = pointer == null ? null : previewAt(pointer);
        if (ghost == null) return;
        g.setColor(ghost.available() ? new Color(18, 107, 101, 145) : new Color(184, 63, 49, 145));
        if (!ghost.rest() && ghost.staffTop() >= 0)
            Main.StaffPanel.ledger(g, ghost.x(), ghost.y(), ghost.staffTop());
        MusicGlyphs.note(g, ghost.x(), ghost.y(), ghost.space(), ghost.ticks(), ghost.rest(), ghost.stemUp());
    }
}
