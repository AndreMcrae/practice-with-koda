package com.practicewithkoda;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import javax.sound.sampled.Clip;
import javax.swing.*;

final class PomodoroPanel extends JPanel {
    private enum Phase { READY, FOCUS, BREAK }

    private final JSpinner focus = new JSpinner(new SpinnerNumberModel(25, 1, 120, 1));
    private final JSpinner rest = new JSpinner(new SpinnerNumberModel(5, 1, 120, 1));
    private final JLabel display = new JLabel("", SwingConstants.CENTER);
    private final JLabel status = new JLabel("", SwingConstants.CENTER);
    private final JButton start = new JButton("Start");
    private final JButton pause = new JButton("Pause");
    private final JButton skip = new JButton("Skip");
    private final JButton reset = new JButton("Reset");
    private final Timer refresh = new Timer(100, e -> update());
    private final LongSupplier clock;
    private final Runnable chime;
    private Phase phase = Phase.READY;
    private boolean paused;
    private int breakMinutes;
    private long deadline;
    private long pausedRemaining;

    PomodoroPanel(Runnable home) {
        this(home, System::nanoTime, PomodoroPanel::playChime);
    }

    PomodoroPanel(Runnable home, LongSupplier clock, Runnable chime) {
        super(new BorderLayout(12, 12));
        this.clock = clock;
        this.chime = chime;
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton back = new JButton("Home");
        back.addActionListener(e -> home.run());
        controls.add(back);
        JLabel focusLabel = new JLabel("Focus (min)");
        focusLabel.setLabelFor(focus);
        controls.add(focusLabel);
        controls.add(focus);
        JLabel breakLabel = new JLabel("Break (min)");
        breakLabel.setLabelFor(rest);
        controls.add(breakLabel);
        controls.add(rest);
        controls.add(start);
        controls.add(pause);
        controls.add(skip);
        controls.add(reset);
        add(controls, BorderLayout.NORTH);
        display.setFont(display.getFont().deriveFont(Font.BOLD, 64f));
        add(display, BorderLayout.CENTER);
        add(status, BorderLayout.SOUTH);
        start.addActionListener(e -> startCycle());
        pause.addActionListener(e -> togglePause());
        skip.addActionListener(e -> advance(clock.getAsLong()));
        reset.addActionListener(e -> ready());
        focus.addChangeListener(e -> update());
        update();
    }

    private void startCycle() {
        try {
            focus.commitEdit();
            rest.commitEdit();
        } catch (java.text.ParseException ex) {
            status.setText("Enter durations from 1 to 120 minutes.");
            return;
        }
        breakMinutes = (int) rest.getValue();
        phase = Phase.FOCUS;
        deadline = clock.getAsLong() + TimeUnit.MINUTES.toNanos((int) focus.getValue());
        refresh.start();
        update();
    }

    private void togglePause() {
        update();
        if (phase == Phase.READY) return;
        long now = clock.getAsLong();
        if (paused) {
            deadline = now + pausedRemaining;
            paused = false;
        } else {
            pausedRemaining = Math.max(0, deadline - now);
            paused = true;
        }
        update();
    }

    private void advance(long transitionTime) {
        if (phase == Phase.FOCUS) {
            phase = Phase.BREAK;
            paused = false;
            deadline = transitionTime + TimeUnit.MINUTES.toNanos(breakMinutes);
            update();
        } else {
            ready();
        }
    }

    private void ready() {
        phase = Phase.READY;
        paused = false;
        refresh.stop();
        update();
    }

    private void update() {
        long now = clock.getAsLong();
        if (phase != Phase.READY && !paused && now - deadline >= 0) {
            chime.run();
            // Anchor the break to the focus deadline, even if Swing refreshes late.
            advance(deadline);
            return;
        }
        boolean idle = phase == Phase.READY;
        long remaining = idle ? TimeUnit.MINUTES.toNanos((int) focus.getValue())
                : paused ? pausedRemaining : deadline - now;
        long seconds = (remaining + 999_999_999L) / 1_000_000_000L;
        display.setText(String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60));
        status.setText(idle ? "Ready for focus" : (phase == Phase.FOCUS ? "Focus" : "Break")
                + (paused ? " paused" : ""));
        focus.setEnabled(idle);
        rest.setEnabled(idle);
        start.setEnabled(idle);
        pause.setEnabled(!idle);
        pause.setText(paused ? "Resume" : "Pause");
        skip.setEnabled(!idle);
        reset.setEnabled(!idle);
    }

    static void playChime() {
        Thread worker = new Thread(() -> {
            Clip clip = PracticeSounds.open(880, 300, .35);
            if (clip == null) return;
            try {
                PracticeSounds.play(clip);
                Thread.sleep(350);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            } finally {
                clip.close();
            }
        }, "koda-pomodoro-chime");
        worker.setDaemon(true);
        worker.start();
    }
}
