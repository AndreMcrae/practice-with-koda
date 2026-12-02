package com.practicewithkoda;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import javax.sound.sampled.Clip;
import javax.swing.*;

final class MetronomePanel extends JPanel {
    private final JSpinner tempo = new JSpinner(new SpinnerNumberModel(80, 30, 300, 1));
    private final JSpinner beats = new JSpinner(new SpinnerNumberModel(4, 1, 12, 1));
    private final ChoiceButton<String> subdivision = new ChoiceButton<>(
            new String[]{"Quarter notes", "Eighth notes", "Triplets", "Sixteenth notes"});
    private final JCheckBox accent = new JCheckBox("Accent downbeat", true);
    private final JButton transport = Main.button("Start");
    private final JLabel beatDisplay = new JLabel("Ready", SwingConstants.CENTER);
    private final JLabel audioStatus = new JLabel(" ", SwingConstants.CENTER);
    private final Dial dial = new Dial();
    private final Timer animation = new Timer(16, e -> dial.repaint());
    private final Deque<Long> tapIntervals = new ArrayDeque<>();
    private long lastTap;
    private final ScheduledThreadPoolExecutor audio = new ScheduledThreadPoolExecutor(1, task -> {
        Thread thread = new Thread(task, "koda-metronome");
        thread.setDaemon(true);
        return thread;
    });
    private ScheduledFuture<?> playback;
    private int generation;
    // Only the audio worker opens, plays, or closes these clips.
    private Clip[] clicks;

    MetronomePanel(Runnable home) {
        this(home, () -> {});
    }

    MetronomePanel(Runnable home, Runnable next) {
        this(home, next, null);
    }

    MetronomePanel(Runnable home, Runnable next, PracticeLog log) {
        super(new BorderLayout(12, 12));
        if (log != null) {
            tempo.setValue(log.setting("metro.tempo", 80, 30, 300));
            beats.setValue(log.setting("metro.beats", 4, 1, 12));
            subdivision.select(log.setting("metro.division", 0, 0, 3));
            accent.setSelected(Boolean.parseBoolean(log.values.getProperty("metro.accent", "true")));
            tempo.addChangeListener(e -> log.remember(this, "metro.tempo", tempo.getValue()));
            beats.addChangeListener(e -> log.remember(this, "metro.beats", beats.getValue()));
            subdivision.addActionListener(e -> log.remember(this, "metro.division", subdivision.getSelectedIndex()));
            accent.addActionListener(e -> log.remember(this, "metro.accent", accent.isSelected()));
        }
        audio.setRemoveOnCancelPolicy(true);
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton back = Main.button("Home");
        back.addActionListener(e -> home.run());
        controls.add(back);
        JLabel tempoLabel = new JLabel("BPM");
        tempoLabel.setLabelFor(tempo);
        controls.add(tempoLabel);
        controls.add(tempo);
        JLabel beatsLabel = new JLabel("Beats per bar");
        beatsLabel.setLabelFor(beats);
        controls.add(beatsLabel);
        controls.add(beats);
        subdivision.getAccessibleContext().setAccessibleName("Subdivision");
        controls.add(accent);
        JButton tap = Main.button("Tap Tempo");
        tap.addActionListener(e -> tapTempo());
        controls.add(tap);
        transport.addActionListener(e -> {
            if (playback == null) start(); else stop();
        });
        JButton nextBlock = Main.accentButton("Next Practice Block", new Color(166, 70, 40));
        nextBlock.addActionListener(e -> {
            if (playback != null) stop();
            next.run();
        });
        JPanel top = new JPanel(new BorderLayout(0, 4));
        top.add(controls, BorderLayout.NORTH);
        JPanel divisions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        divisions.add(subdivision);
        divisions.add(transport);
        divisions.add(nextBlock);
        top.add(divisions, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);
        JPanel instrument = new JPanel(new BorderLayout(0, 12));
        instrument.setBackground(Color.WHITE);
        instrument.setBorder(BorderFactory.createEmptyBorder(8, 14, 10, 14));
        beatDisplay.setFont(beatDisplay.getFont().deriveFont(Font.BOLD, 24f));
        instrument.add(beatDisplay, BorderLayout.NORTH);
        instrument.add(dial, BorderLayout.CENTER);
        instrument.add(KodaPortrait.timer(182), BorderLayout.WEST);
        instrument.add(audioStatus, BorderLayout.SOUTH);
        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        body.add(instrument, BorderLayout.CENTER);
        add(body, BorderLayout.CENTER);
    }

    private void tapTempo() {
        long now = System.nanoTime();
        long interval = now - lastTap;
        if (lastTap == 0 || interval > TimeUnit.SECONDS.toNanos(2)) {
            tapIntervals.clear();
        } else if (interval >= TimeUnit.MILLISECONDS.toNanos(200)) {
            tapIntervals.addLast(interval);
            if (tapIntervals.size() > 4) tapIntervals.removeFirst();
            double average = tapIntervals.stream().mapToLong(Long::longValue).average().orElseThrow();
            int tappedBpm = (int) Math.round(60_000_000_000.0 / average);
            tempo.setValue(Math.max(30, Math.min(300, tappedBpm)));
        }
        lastTap = now;
    }

    private void start() {
        int bpm;
        int beatsPerBar;
        try {
            tempo.commitEdit();
            beats.commitEdit();
            bpm = (int) tempo.getValue();
            beatsPerBar = (int) beats.getValue();
        } catch (java.text.ParseException ex) {
            audioStatus.setText("Enter 30–300 BPM and 1–12 beats per bar.");
            return;
        }
        int divisions = subdivision.getSelectedIndex() + 1;
        boolean emphasize = accent.isSelected();
        int run = ++generation;
        long period = Math.round(60_000_000_000.0 / bpm / divisions);
        transport.setText("Stop");
        audioStatus.setText(" ");
        dial.bpm = bpm;
        dial.beatAt = 0;
        animation.start();
        playback = audio.scheduleAtFixedRate(new Runnable() {
            private int tick;
            private boolean right;

            @Override public void run() {
                if (clicks == null) {
                    clicks = new Clip[]{PracticeSounds.open(850, 25, .24),
                            PracticeSounds.open(1250, 32, .4), PracticeSounds.open(620, 18, .15)};
                }
                int beat = tick / divisions + 1;
                int part = tick % divisions + 1;
                if (part == 1) right = !right;
                boolean towardsLeft = right;
                long timestamp = System.nanoTime();
                Clip click = clicks[part != 1 ? 2 : beat == 1 && emphasize ? 1 : 0];
                PracticeSounds.play(click);
                if (click == null) SwingUtilities.invokeLater(() -> {
                    if (run == generation) audioStatus.setText("Audio unavailable. Visual beat is active.");
                });
                SwingUtilities.invokeLater(() -> {
                    if (run == generation) {
                        if (part == 1) {
                            dial.beatAt = timestamp;
                            dial.fromRight = towardsLeft;
                        }
                        beatDisplay.setText("Beat " + beat + " / " + beatsPerBar
                                + (divisions > 1 ? "   ·   " + part + " / " + divisions : ""));
                    }
                });
                tick = (tick + 1) % (beatsPerBar * divisions);
            }
        }, 0, period, TimeUnit.NANOSECONDS);
    }

    private void stop() {
        generation++;
        playback.cancel(false);
        playback = null;
        audio.execute(() -> {
            if (clicks != null) for (Clip click : clicks) if (click != null) click.stop();
        });
        transport.setText("Start");
        beatDisplay.setText("Ready");
        animation.stop();
        dial.beatAt = 0;
        dial.repaint();
    }

    private static final class Dial extends JComponent {
        int bpm = 80;
        long beatAt;
        boolean fromRight;

        @Override public Dimension getPreferredSize() { return new Dimension(380, 280); }

        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int radius = Math.min(220, Math.min(getWidth() / 2 - 24, getHeight() - 92));
            if (radius < 20) {
                g.dispose();
                return;
            }
            int x = getWidth() / 2;
            int y = (getHeight() + radius) / 2 - 18;
            g.setStroke(new BasicStroke(3f));
            g.setColor(new Color(211, 226, 222));
            g.drawArc(x - radius, y - radius, radius * 2, radius * 2, 50, 80);
            for (int i = -4; i <= 4; i++) {
                double angle = Math.toRadians(i * 10);
                g.drawLine(x + (int) ((radius - 13) * Math.sin(angle)), y - (int) ((radius - 13) * Math.cos(angle)),
                        x + (int) (radius * Math.sin(angle)), y - (int) (radius * Math.cos(angle)));
            }
            // One swing takes one beat, and each click marks a change of direction.
            double phase = Math.min(1, (System.nanoTime() - beatAt) * bpm / 60_000_000_000.0);
            double angle = beatAt == 0 ? 0 : Math.toRadians(37) * Math.cos(Math.PI * phase) * (fromRight ? 1 : -1);
            int tipX = x + (int) ((radius - 22) * Math.sin(angle));
            int tipY = y - (int) ((radius - 22) * Math.cos(angle));
            g.setColor(DesktopTheme.isDark() ? new Color(104, 216, 198) : new Color(18, 107, 101));
            g.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawLine(x, y, tipX, tipY);
            g.fillOval(x - 8, y - 8, 16, 16);
            g.setFont(getFont().deriveFont(Font.BOLD, 22f));
            String readout = bpm + " BPM";
            g.drawString(readout, x - g.getFontMetrics().stringWidth(readout) / 2, y + 37);
            g.dispose();
        }
    }
}
