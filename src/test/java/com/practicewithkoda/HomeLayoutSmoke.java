package com.practicewithkoda;

import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import javax.swing.AbstractButton;
import javax.swing.JList;
import javax.swing.SwingUtilities;

/** Desktop-only layout check. Run with an isolated user.home. */
public final class HomeLayoutSmoke {
    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var frame = new Main.KodaFrame();
            try {
                frame.setVisible(true);
                for (boolean dark : new boolean[]{false, true}) {
                    DesktopTheme.apply(frame.getContentPane(), dark);
                    for (var size : new java.awt.Dimension[]{
                            frame.getMinimumSize(), new java.awt.Dimension(1200, 720)}) {
                        frame.setSize(size);
                        frame.validate();
                        var root = frame.getContentPane();
                        int row = centerY(findButton(root, "Home"), root);
                        for (String text : new String[]{"Home", "Ear Training", "Tuner", "Routine", "Settings",
                                "Memos", "Session History", "Start Practice", "Log Practice", "View History"}) {
                            var control = findButton(root, text);
                            if (control == null) throw new AssertionError("Missing button: " + text);
                            var bounds = control.getVisibleRect();
                            if (!bounds.equals(new Rectangle(0, 0, control.getWidth(), control.getHeight()))
                                    || bounds.width == 0 || bounds.height == 0)
                                throw new AssertionError("Clipped button: " + text + " at " + size + ", dark=" + dark);
                            if (text.equals("Session History") && Math.abs(centerY(control, root) - row) > 2)
                                throw new AssertionError("Session History is not aligned with navigation");
                        }
                        frame.showCard("ear");
                        requireVisible(root, "New Progression");
                        requireVisible(root, "Check Answers");
                        requireVisible(root, "Choose");
                        requireFullyVisibleChoices(root);
                        findButton(root, "Melodic Dictation").doClick(0);
                        frame.validate();
                        requireVisible(root, "Play Melody");
                        requireVisible(root, "Check Melody");
                        findButton(root, "Harmonic Dictation").doClick(0);
                        frame.showCard("memos");
                        frame.validate();
                        requireVisible(root, "Record");
                        requireVisible(root, "Stop & Save");
                        frame.showCard("home");
                    }
                }
                findButton(frame.getContentPane(), "Settings").doClick(0);
                findButton(frame.getContentPane(), "Show demo practice graph and sessions").doClick(0);
                findButton(frame.getContentPane(), "Home").doClick(0);
                var list = findList(frame.getContentPane());
                if (list == null || list.getModel().getSize() != 3) throw new AssertionError("Demo rows missing");
                findButton(frame.getContentPane(), "Settings").doClick(0);
                findButton(frame.getContentPane(), "Show demo practice graph and sessions").doClick(0);
                findButton(frame.getContentPane(), "Home").doClick(0);
                if (findList(frame.getContentPane()) != null) throw new AssertionError("Demo rows remain visible");
                findButton(frame.getContentPane(), "Settings").doClick(0);
                var reminder = findButton(frame.getContentPane(), "Practice Reminder");
                if (reminder == null || reminder.isSelected()) throw new AssertionError("Reminders must start opt-in");
                var time = findReminderTime(frame.getContentPane());
                if (time == null) throw new AssertionError("Reminder time picker is missing");
                time.setValue(java.util.Date.from(java.time.Instant.parse("2000-01-01T00:00:00Z")));
                reminder.doClick(0);
                var dismiss = findButton(frame.getContentPane(), "Dismiss");
                if (dismiss == null) throw new AssertionError("Due reminder did not appear");
                dismiss.doClick(0);
                if (findButton(frame.getContentPane(), "Dismiss") != null) throw new AssertionError("Reminder did not dismiss");
            } finally {
                frame.dispose();
            }
        });
        var history = new PracticeLog(java.nio.file.Path.of(System.getProperty("user.home"),
                ".practice-with-koda", "practice.properties"));
        if (!java.time.LocalDate.now().toString().equals(history.values.getProperty("reminder.lastShown")))
            throw new AssertionError("Showing the reminder did not save its date");
        var reopened = new java.util.concurrent.atomic.AtomicReference<Main.KodaFrame>();
        SwingUtilities.invokeAndWait(() -> {
            var frame = new Main.KodaFrame();
            reopened.set(frame);
            frame.setVisible(true);
        });
        SwingUtilities.invokeAndWait(() -> {
            var frame = reopened.get();
            try {
                if (findButton(frame.getContentPane(), "Dismiss") != null)
                    throw new AssertionError("Today's reminder repeated after restart");
            } finally { frame.dispose(); }
        });
        SwingUtilities.invokeAndWait(HomeLayoutSmoke::checkToolLayouts);
        System.out.println("Home layout and demo toggle smoke checks passed.");
        System.exit(0);
    }

    private static int requireFullyVisibleChoices(Container root) {
        int count = 0;
        for (Component child : root.getComponents()) {
            if (!child.isShowing()) continue;
            if (child instanceof AbstractButton button && button.getText().equals("Choose")) {
                if (button.getHeight() == 0 || !button.getVisibleRect().equals(
                        new Rectangle(0, 0, button.getWidth(), button.getHeight())))
                    throw new AssertionError("Harmonic input row is clipped");
                count++;
            }
            if (child instanceof Container nested) count += requireFullyVisibleChoices(nested);
        }
        return count;
    }

    private static void checkToolLayouts() {
        var frame = new javax.swing.JFrame("Tool layout checks");
        try {
            var tuner = new Main.TunerPanel(() -> {}, new PracticeMicrophone());
            var metronome = new MetronomePanel(() -> {}, () -> {});
            PracticeLog log;
            try {
                log = new PracticeLog(java.nio.file.Path.of(System.getProperty("user.home"),
                        ".practice-with-koda", "practice.properties"));
            } catch (java.io.IOException ex) { throw new AssertionError(ex); }
            var ear = new EarTrainingSuite(log);
            var routine = new RoutinePanel(log, () -> {});
            for (boolean dark : new boolean[]{false, true}) {
                frame.setVisible(true);
                for (var size : new java.awt.Dimension[]{new java.awt.Dimension(1010, 510), new java.awt.Dimension(1160, 590)}) {
                    frame.setSize(size);
                    frame.setContentPane(tuner);
                    DesktopTheme.apply(tuner, dark);
                    frame.validate();
                    requireVisible(tuner, "Play Drone");
                    if (findButton(tuner, "Backing Track") != null)
                        throw new AssertionError("Backing track mode is still visible");
                    frame.setContentPane(metronome);
                    DesktopTheme.apply(metronome, dark);
                    frame.validate();
                    requireVisible(metronome, "Tap Tempo");
                    requireVisible(metronome, "Start");
                    requireVisible(metronome, "Next Practice Block");
                    frame.setContentPane(ear);
                    DesktopTheme.apply(ear, dark);
                    frame.validate();
                    requireVisible(ear, "Harmonic Dictation");
                    requireVisible(ear, "Part Writing");
                    requireVisible(ear, "Show Solution");
                    frame.setContentPane(routine);
                    DesktopTheme.apply(routine, dark);
                    frame.validate();
                    requireVisible(routine, "Start Routine");
                    requireVisible(routine, "Add Ear Training");
                }
            }
        } finally { frame.dispose(); }
    }

    private static void requireVisible(Container parent, String text) {
        var control = findButton(parent, text);
        if (control == null || control.getWidth() == 0 || control.getHeight() == 0
                || !control.getVisibleRect().equals(new Rectangle(0, 0, control.getWidth(), control.getHeight())))
            throw new AssertionError("Tool control missing or clipped: " + text);
    }

    private static javax.swing.JSpinner findReminderTime(Container root) {
        for (Component child : root.getComponents()) {
            if (!child.isShowing()) continue;
            if (child instanceof javax.swing.JSpinner spinner
                    && "Practice reminder time".equals(spinner.getAccessibleContext().getAccessibleName())) return spinner;
            if (child instanceof Container nested) {
                var found = findReminderTime(nested);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static int centerY(Component component, Container root) {
        return SwingUtilities.convertPoint(component, 0, component.getHeight() / 2, root).y;
    }

    private static AbstractButton findButton(Container root, String text) {
        for (Component child : root.getComponents()) {
            if (!child.isShowing()) continue;
            if (child instanceof AbstractButton button && text.equals(button.getText())) return button;
            if (child instanceof Container nested) {
                var found = findButton(nested, text);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static JList<?> findList(Container root) {
        for (Component child : root.getComponents()) {
            if (!child.isShowing()) continue;
            if (child instanceof JList<?> list) return list;
            if (child instanceof Container nested) {
                var found = findList(nested);
                if (found != null) return found;
            }
        }
        return null;
    }
}
