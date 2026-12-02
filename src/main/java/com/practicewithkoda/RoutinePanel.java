package com.practicewithkoda;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

final class RoutinePanel extends JPanel {
    private record Block(String name, int minutes, int rest, EarTrainingSuite.Mode exercise) {}

    private final PracticeLog log;
    private final DefaultTableModel rows = new DefaultTableModel(new String[]{"Activity", "Minutes", "Break after (min)", "Exercise"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return column != 3; }
    };
    private final Consumer<EarTrainingSuite.Mode> openExercise;
    private final JTable table = new JTable(rows);
    private final JLabel timer = new JLabel("Ready", SwingConstants.CENTER);
    private final JLabel status = new JLabel(" ", SwingConstants.CENTER);
    private final JButton start = Main.button("Start Routine");
    private final JButton pause = Main.button("Pause");
    private final JButton skip = Main.button("Skip");
    private final JButton reset = Main.button("Reset");
    private final JButton save = Main.button("Save Routine");
    private final List<JButton> editButtons = new ArrayList<>();
    private final Timer refresh = new Timer(100, e -> tick());
    private List<Block> active = List.of();
    private int index;
    private boolean resting;
    private boolean paused;
    private long deadline;
    private long remaining;

    RoutinePanel(PracticeLog log, Runnable home) {
        this(log, home, mode -> {});
    }

    RoutinePanel(PracticeLog log, Runnable home, Consumer<EarTrainingSuite.Mode> openExercise) {
        super(new BorderLayout(12, 12));
        this.log = log;
        this.openExercise = openExercise;
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton back = Main.button("Home");
        back.addActionListener(e -> home.run());
        for (JButton button : new JButton[]{back, start, pause, skip, reset}) top.add(button);
        start.addActionListener(e -> startRoutine());
        pause.addActionListener(e -> togglePause());
        skip.addActionListener(e -> skipCurrent());
        reset.addActionListener(e -> stop("Routine reset"));
        timer.setFont(timer.getFont().deriveFont(Font.BOLD, 34f));
        JPanel readout = new JPanel(new BorderLayout());
        readout.add(top, BorderLayout.NORTH);
        readout.add(timer, BorderLayout.CENTER);
        readout.add(KodaPortrait.timer(112), BorderLayout.WEST);
        readout.add(status, BorderLayout.SOUTH);
        add(readout, BorderLayout.NORTH);

        table.setRowHeight(30);
        table.putClientProperty("terminateEditOnFocusLost", true);
        add(new JScrollPane(table), BorderLayout.CENTER);
        JPanel editor = new JPanel(new FlowLayout(FlowLayout.LEFT));
        addEditButton(editor, "Add Block", () -> {
            rows.addRow(new Object[]{"New activity", 5, 0});
            table.setRowSelectionInterval(rows.getRowCount() - 1, rows.getRowCount() - 1);
        });
        addEditButton(editor, "Add Ear Training", () -> {
            ChoiceButton<EarTrainingSuite.Mode> choices = new ChoiceButton<>(EarTrainingSuite.Mode.values());
            DesktopTheme.recolor(choices);
            if (JOptionPane.showConfirmDialog(this, choices, "Choose an exercise",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
            EarTrainingSuite.Mode mode = choices.getSelectedItem();
            rows.addRow(new Object[]{mode.label, 5, 0, mode});
            table.setRowSelectionInterval(rows.getRowCount() - 1, rows.getRowCount() - 1);
        });
        addEditButton(editor, "Remove", () -> {
            int row = table.getSelectedRow();
            if (row >= 0) rows.removeRow(row);
        });
        addEditButton(editor, "Move Up", () -> move(-1));
        addEditButton(editor, "Move Down", () -> move(1));
        save.addActionListener(e -> saveRoutine());
        editor.add(save);
        add(editor, BorderLayout.SOUTH);
        for (int i = 0; log.values.containsKey("routine." + i + ".name"); i++) {
            String key = "routine." + i + ".";
            rows.addRow(new Object[]{log.values.getProperty(key + "name"),
                    log.values.getProperty(key + "minutes"), log.values.getProperty(key + "rest"), readExercise(key)});
        }
        if (rows.getRowCount() == 0) rows.addRow(new Object[]{"Focus", 25, 5});
        rows.addTableModelListener(e -> {
            if (!isRunning() && rows.getRowCount() != 0) saveRoutine(false);
        });
        controls();
    }

    private EarTrainingSuite.Mode readExercise(String key) {
        try { return EarTrainingSuite.Mode.valueOf(log.values.getProperty(key + "exercise", "")); }
        catch (IllegalArgumentException ex) { return null; }
    }

    private void addEditButton(JPanel panel, String label, Runnable action) {
        JButton button = Main.button(label);
        button.addActionListener(e -> action.run());
        panel.add(button);
        editButtons.add(button);
    }

    private void move(int direction) {
        int row = table.getSelectedRow();
        int target = row + direction;
        if (row < 0 || target < 0 || target >= rows.getRowCount()) return;
        rows.moveRow(row, row, target);
        table.setRowSelectionInterval(target, target);
    }

    private List<Block> saveRoutine() {
        return saveRoutine(true);
    }

    private List<Block> saveRoutine(boolean commitEditor) {
        if (commitEditor && table.isEditing() && !table.getCellEditor().stopCellEditing()) return List.of();
        List<Block> blocks = new ArrayList<>();
        try {
            for (int i = 0; i < rows.getRowCount(); i++) {
                String name = String.valueOf(rows.getValueAt(i, 0)).trim();
                int minutes = Integer.parseInt(rows.getValueAt(i, 1).toString().trim());
                int rest = Integer.parseInt(rows.getValueAt(i, 2).toString().trim());
                if (name.isEmpty() || minutes < 1 || minutes > 120 || rest < 0 || rest > 120) {
                    throw new IllegalArgumentException();
                }
                blocks.add(new Block(name, minutes, rest, (EarTrainingSuite.Mode) rows.getValueAt(i, 3)));
            }
        } catch (IllegalArgumentException ex) {
            status.setText("Use an activity name, 1–120 minutes, and a 0–120 minute break.");
            return List.of();
        }
        if (blocks.isEmpty()) {
            status.setText("Add at least one practice block.");
            return blocks;
        }
        log.values.keySet().removeIf(key -> key.toString().startsWith("routine."));
        for (int i = 0; i < blocks.size(); i++) {
            Block block = blocks.get(i);
            String key = "routine." + i + ".";
            log.values.setProperty(key + "name", block.name());
            log.values.setProperty(key + "minutes", Integer.toString(block.minutes()));
            log.values.setProperty(key + "rest", Integer.toString(block.rest()));
            if (block.exercise() != null) log.values.setProperty(key + "exercise", block.exercise().name());
        }
        if (log.save(this, commitEditor)) status.setText("Routine saved");
        else status.setText("Routine could not be saved.");
        return blocks;
    }

    void startRoutine() {
        if (!active.isEmpty()) return;
        active = saveRoutine();
        if (active.isEmpty()) return;
        index = 0;
        paused = false;
        resting = false;
        deadline = System.nanoTime() + TimeUnit.MINUTES.toNanos(active.get(0).minutes());
        controls();
        tick();
        refresh.start();
        openCurrentExercise();
    }

    void stop(String message) {
        if (active.isEmpty()) return;
        active = List.of();
        refresh.stop();
        timer.setText("Ready");
        status.setText(message);
        controls();
    }

    private void advance(long from) {
        Block block = active.get(index);
        paused = false;
        if (!resting && block.rest() > 0) {
            resting = true;
            deadline = from + TimeUnit.MINUTES.toNanos(block.rest());
        } else if (++index == active.size()) {
            stop("Routine complete");
        } else {
            resting = false;
            deadline = from + TimeUnit.MINUTES.toNanos(active.get(index).minutes());
        }
        controls();
    }

    boolean isRunning() {
        return !active.isEmpty();
    }

    void bindHeader(JButton badge) {
        Runnable render = () -> {
            badge.setVisible(isRunning());
            if (!isRunning()) return;
            String phase = paused ? "Paused" : resting ? "Break" : "Routine";
            badge.setText(phase + "  " + timer.getText());
            badge.setToolTipText(status.getText());
        };
        timer.addPropertyChangeListener("text", e -> render.run());
        status.addPropertyChangeListener("text", e -> render.run());
        render.run();
    }

    void skipCurrent() {
        if (!isRunning()) return;
        advance(System.nanoTime());
        tick();
        openCurrentExercise();
    }

    private void openCurrentExercise() {
        if (isRunning() && !resting) {
            EarTrainingSuite.Mode mode = active.get(index).exercise();
            if (mode != null) openExercise.accept(mode);
        }
    }

    private void togglePause() {
        tick();
        if (active.isEmpty()) return;
        long now = System.nanoTime();
        if (paused) deadline = now + remaining;
        else remaining = Math.max(0, deadline - now);
        paused = !paused;
        controls();
        tick();
    }

    private void tick() {
        long now = System.nanoTime();
        boolean transitioned = false;
        // Use the old deadline as the next block's start to avoid accumulating drift.
        while (!active.isEmpty() && !paused && now - deadline >= 0) {
            advance(deadline);
            transitioned = true;
        }
        if (transitioned) {
            PomodoroPanel.playChime();
            openCurrentExercise();
        }
        if (active.isEmpty()) return;
        long seconds = ((paused ? remaining : deadline - now) + 999_999_999L) / 1_000_000_000L;
        timer.setText("%02d:%02d".formatted(seconds / 60, seconds % 60));
        status.setText((resting ? "Break after " : "") + active.get(index).name()
                + "  ·  " + (index + 1) + "/" + active.size() + (paused ? "  ·  Paused" : ""));
    }

    private void controls() {
        boolean idle = active.isEmpty();
        start.setEnabled(idle);
        table.setEnabled(idle);
        save.setEnabled(idle);
        editButtons.forEach(button -> button.setEnabled(idle));
        pause.setEnabled(!idle);
        pause.setText(!idle && paused ? "Resume" : "Pause");
        skip.setEnabled(!idle);
        reset.setEnabled(!idle);
    }
}
