package com.practicewithkoda;

import java.awt.*;
import java.time.ZoneId;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.List;
import javax.swing.*;

final class SessionReview {
    private static final Color[] COLORS = {
        new Color(18, 107, 101), new Color(51, 92, 157), new Color(185, 82, 58),
        new Color(123, 88, 153), new Color(139, 111, 36), new Color(64, 126, 71)
    };
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM)
            .withZone(ZoneId.systemDefault());

    private SessionReview() {}

    record Entry(PracticeLog.Session session, boolean demo) {
        @Override public String toString() {
            return DATE.format(session.endedAt()) + "  |  " + duration(session.activeMillis())
                    + session.pieces().keySet().stream().findFirst().map(piece -> "  |  " + piece).orElse("")
                    + (session.recording() == null ? "" : "  |  Recording");
        }
    }

    static List<Entry> entries(PracticeLog log, boolean demo, LocalDate today) {
        var entries = new java.util.ArrayList<Entry>();
        log.sessions().forEach(session -> entries.add(new Entry(session, false)));
        if (demo) DemoSessions.list(today).forEach(session -> entries.add(new Entry(session, true)));
        return entries.stream().sorted(java.util.Comparator.comparing((Entry row) -> row.session().endedAt()).reversed()).toList();
    }

    static void showHistory(Component parent, PracticeLog log, boolean demo) {
        List<Entry> sessions = entries(log, demo, LocalDate.now());
        if (sessions.isEmpty()) {
            JOptionPane.showMessageDialog(parent, "No completed sessions yet.", "Session History",
                    JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JList<Entry> list = new JList<>(sessions.toArray(Entry[]::new));
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setSelectedIndex(0);
        JScrollPane scroll = new JScrollPane(list);
        scroll.setPreferredSize(new Dimension(620, 280));
        if (JOptionPane.showOptionDialog(parent, scroll, "Session History", JOptionPane.DEFAULT_OPTION,
                JOptionPane.PLAIN_MESSAGE, null, new String[]{"Open Session", "Close"}, "Open Session") == 0
                && list.getSelectedIndex() >= 0) {
            show(parent, log, list.getSelectedValue());
        }
    }

    static void show(Component parent, PracticeLog log, PracticeLog.Session session) {
        show(parent, log, new Entry(session, false));
    }

    static void show(Component parent, PracticeLog log, Entry entry) {
        var session = entry.session();
        JPanel panel = new JPanel(new BorderLayout(12, 12));
        JPanel summary = new JPanel(new BorderLayout(10, 0));
        summary.add(KodaPortrait.listening(72), BorderLayout.WEST);
        summary.add(new JLabel(DATE.format(session.endedAt()) + "  |  Active time " + duration(session.activeMillis())),
                BorderLayout.CENTER);
        panel.add(summary, BorderLayout.NORTH);
        JPanel breakdown = new JPanel(new BorderLayout(12, 0));
        if (session.pieces().isEmpty()) {
            breakdown.add(new JLabel("No practice time recorded."));
        } else {
            breakdown.add(pie(session), BorderLayout.WEST);
            JPanel legend = new JPanel(new GridLayout(0, 1, 0, 4));
            int index = 0;
            for (var piece : session.pieces().entrySet()) {
                JLabel item = new JLabel("  " + piece.getKey() + "  |  " + duration(piece.getValue())
                        + "  |  %.1f%%".formatted(100.0 * piece.getValue() / session.activeMillis()));
                item.putClientProperty("html.disable", true);
                item.setBorder(BorderFactory.createMatteBorder(0, 6, 0, 0, COLORS[index++ % COLORS.length]));
                legend.add(item);
            }
            JScrollPane scroll = new JScrollPane(legend);
            scroll.setPreferredSize(new Dimension(335, 180));
            breakdown.add(scroll, BorderLayout.CENTER);
        }
        panel.add(breakdown, BorderLayout.CENTER);
        JTextArea reflection = new JTextArea(session.reflection(), 5, 40);
        reflection.setLineWrap(true);
        reflection.setWrapStyleWord(true);
        reflection.setEditable(!entry.demo());
        JPanel notes = new JPanel(new BorderLayout(0, 4));
        JLabel label = new JLabel("Reflection");
        label.setLabelFor(reflection);
        JPanel reflectionHeader = new JPanel(new BorderLayout());
        reflectionHeader.add(label, BorderLayout.WEST);
        notes.add(reflectionHeader, BorderLayout.NORTH);
        notes.add(new JScrollPane(reflection), BorderLayout.CENTER);
        RecordingPlayback playback = null;
        IntonationReview intonation = null;
        if (session.recording() != null) {
            JPanel audio = new JPanel(new BorderLayout(0, 4));
            var recording = entry.demo() ? DemoSessions.violinRecording() : recordingUrl(log, session);
            if (recording != null) {
                playback = new RecordingPlayback(recording);
                intonation = new IntonationReview(recording, playback);
                audio.add(playback, BorderLayout.NORTH);
                audio.add(intonation, BorderLayout.CENTER);
                if (entry.demo()) audio.add(new JLabel("Excerpt: Pierre Vigué, violin open strings (CC BY 2.5)"), BorderLayout.SOUTH);
            } else audio.add(new JLabel("Recording unavailable"), BorderLayout.CENTER);
            notes.add(audio, BorderLayout.SOUTH);
        }
        long linked = entry.demo() ? 0 : log.memos().stream().filter(memo -> session.id().equals(memo.sessionId())).count();
        if (linked > 0) {
            RecordingPlayback current = playback;
            JButton memos = Main.button("Voice Memos (" + linked + ")");
            memos.addActionListener(e -> {
                if (current != null) current.stop();
                VoiceMemosPanel.showLinked(parent, log, session.id());
            });
            reflectionHeader.add(memos, BorderLayout.EAST);
        }
        panel.add(notes, BorderLayout.SOUTH);
        try {
            if (entry.demo()) {
                JOptionPane.showMessageDialog(parent, panel, "Session Review", JOptionPane.PLAIN_MESSAGE);
                return;
            }
            while (JOptionPane.showOptionDialog(parent, panel, "Session Review", JOptionPane.DEFAULT_OPTION,
                    JOptionPane.PLAIN_MESSAGE, null, new String[]{"Save Reflection", "Close"}, "Save Reflection") == 0) {
                if (playback != null) playback.stop();
                var updated = new PracticeLog.Session(session.id(), session.endedAt(), session.activeMillis(),
                        session.pieces(), reflection.getText(), session.recording());
                if (log.saveSession(parent, updated)) return;
            }
        } finally {
            if (playback != null) playback.stop();
            if (intonation != null) intonation.close();
        }
    }

    private static java.net.URL recordingUrl(PracticeLog log, PracticeLog.Session session) {
        try { return log.recordingPath(session.id()).toUri().toURL(); }
        catch (java.net.MalformedURLException ex) { return null; }
    }

    private static JComponent pie(PracticeLog.Session session) {
        return new JComponent() {
            @Override public Dimension getPreferredSize() { return new Dimension(180, 180); }

            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int size = Math.min(getWidth(), getHeight()) - 12;
                long cumulative = 0;
                int angle = 0;
                int index = 0;
                // Round the cumulative angle so adjacent slices share an edge.
                for (long millis : session.pieces().values()) {
                    cumulative += millis;
                    int end = (int) Math.round(360.0 * cumulative / session.activeMillis());
                    g.setColor(COLORS[index++ % COLORS.length]);
                    g.fillArc((getWidth() - size) / 2, (getHeight() - size) / 2, size, size, 90 - angle, angle - end);
                    angle = end;
                }
                g.dispose();
            }
        };
    }

    private static String duration(long millis) {
        long seconds = millis / 1000;
        return "%d min %02d sec".formatted(seconds / 60, seconds % 60);
    }
}
