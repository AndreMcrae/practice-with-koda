package com.practicewithkoda;

import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.QuadCurve2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import javax.swing.*;

final class RhythmDictationPanel extends JPanel {
    private static final int BAR = 16;
    record Note(int ticks, boolean rest, boolean tiedFromPrevious) {}
    private final Main.MidiPlayer player;
    private final Runnable complete;
    private final Random random = new Random();
    private final List<Note> entry = new ArrayList<>();
    private List<Note> target;
    private final ChoiceButton<String> level = new ChoiceButton<>(new String[]{"Easy", "Medium", "Hard"});
    private final JSpinner measures = new JSpinner(new SpinnerNumberModel(1, 1, 8, 1));
    private final JLabel feedback = new JLabel(" ");
    private final Score score = new Score();
    private final JCheckBox rest = new JCheckBox("Rest");
    private final JCheckBox tie = new JCheckBox("Tie from previous");
    private final JButton check = Main.button("Check Rhythm");
    private final List<JToggleButton> values = new ArrayList<>();
    private final java.util.Deque<List<Note>> undo = new java.util.ArrayDeque<>();
    private int duration = 4;
    private int cursor;
    private boolean graded;

    RhythmDictationPanel(Main.MidiPlayer player, Runnable complete) {
        super(new BorderLayout(0, 12));
        this.player = player;
        this.complete = complete;
        setBorder(BorderFactory.createEmptyBorder(6, 10, 8, 10));
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 3));
        top.add(new JLabel("Difficulty"));
        top.add(level);
        JLabel measureLabel = new JLabel("Measures");
        measureLabel.setLabelFor(measures);
        top.add(measureLabel);
        top.add(measures);
        command(top, "Play Rhythm", () -> play(target, true));
        command(top, "Play My Answer", () -> play(entry, true));
        command(top, "New Rhythm", this::reset);
        check.addActionListener(e -> grade());
        top.add(check);
        add(top, BorderLayout.NORTH);
        JPanel editor = new JPanel(new BorderLayout(0, 10));
        JPanel palette = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        int[] ticks = {8, 4, 2, 1};
        String[] names = {"Half", "Quarter", "Eighth", "Sixteenth"};
        ButtonGroup group = new ButtonGroup();
        for (int i = 0; i < ticks.length; i++) {
            int value = ticks[i];
            JToggleButton button = new JToggleButton(names[i], value == duration);
            button.setIcon(new MelodicDictationPanel.NoteIcon(value));
            button.addActionListener(e -> { duration = value; update(); });
            group.add(button);
            palette.add(button);
            values.add(button);
        }
        palette.add(rest);
        palette.add(tie);
        rest.addActionListener(e -> score.repaint());
        command(palette, "Undo", () -> {
            if (graded || undo.isEmpty()) return;
            entry.clear();
            entry.addAll(undo.pop());
            cursor = Math.min(cursor, entry.size());
            update();
        });
        command(palette, "Delete Note", () -> removeNote(Math.min(cursor, entry.size() - 1)));
        command(palette, "Clear", () -> {
            if (graded) return;
            undo.push(List.copyOf(entry));
            entry.clear();
            cursor = 0;
            update();
        });
        editor.add(palette, BorderLayout.NORTH);
        JScrollPane sheet = new JScrollPane(score, ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        sheet.setBorder(BorderFactory.createEmptyBorder());
        sheet.setPreferredSize(new Dimension(760, 250));
        editor.add(sheet, BorderLayout.CENTER);
        editor.add(feedback, BorderLayout.SOUTH);
        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        body.add(editor, BorderLayout.NORTH);
        add(body, BorderLayout.CENTER);
        level.addActionListener(e -> reset());
        measures.addChangeListener(e -> reset());
        reset();
    }

    private JButton command(JPanel panel, String text, Runnable action) {
        JButton button = Main.button(text);
        button.addActionListener(e -> action.run());
        panel.add(button);
        return button;
    }

    private void reset() {
        player.stop();
        int count = (int) measures.getValue();
        target = generate(level.getSelectedIndex(), count, random);
        score.setPreferredSize(new Dimension(Math.max(760, 120 + count * 175), 230));
        score.revalidate();
        entry.clear();
        undo.clear();
        duration = 4;
        values.get(1).setSelected(true);
        cursor = 0;
        graded = false;
        tie.setSelected(false);
        rest.setSelected(false);
        update();
    }

    static List<Note> generate(int difficulty, Random random) {
        if (difficulty == 2) {
            // Every hard bar includes sixteenths and a syncopated tie across a beat.
            List<Note> notes = new ArrayList<>();
            notes.add(new Note(1, false, false));
            notes.add(new Note(1, random.nextBoolean(), false));
            notes.add(new Note(2, false, false));
            notes.add(new Note(2, false, true));
            fill(notes, 10, new int[]{1, 2, 4, 8}, true, random);
            return List.copyOf(notes);
        }
        List<Note> notes = new ArrayList<>();
        fill(notes, 16, difficulty == 0 ? new int[]{4, 8} : new int[]{2, 4, 8}, difficulty != 0, random);
        if (notes.stream().filter(n -> !n.rest()).count() < 2) {
            return List.of(new Note(4, false, false), new Note(4, false, false), new Note(8, false, false));
        }
        return List.copyOf(notes);
    }

    static List<Note> generate(int difficulty, int measures, Random random) {
        List<Note> phrase = new ArrayList<>();
        for (int bar = 0; bar < measures; bar++) phrase.addAll(generate(difficulty, random));
        return List.copyOf(phrase);
    }

    private static void fill(List<Note> notes, int remaining, int[] allowed, boolean rests, Random random) {
        while (remaining > 0) {
            int ticks = allowed[random.nextInt(allowed.length)];
            if (ticks > remaining) continue;
            notes.add(new Note(ticks, rests && random.nextInt(5) == 0, false));
            remaining -= ticks;
        }
    }

    static List<Note> audible(List<Note> notes) {
        List<Note> events = new ArrayList<>();
        for (Note note : notes) {
            if (!events.isEmpty() && (note.tiedFromPrevious()
                    || note.rest() && events.get(events.size() - 1).rest())) {
                Note previous = events.remove(events.size() - 1);
                events.add(new Note(previous.ticks() + note.ticks(), previous.rest(), false));
            } else events.add(note);
        }
        return events;
    }

    static List<Note> acrossBarlines(List<Note> notes) {
        List<Note> written = new ArrayList<>();
        int offset = 0;
        for (Note note : notes) {
            int remaining = note.ticks();
            boolean tied = note.tiedFromPrevious();
            while (remaining > 0) {
                int ticks = Integer.highestOneBit(Math.min(remaining, BAR - offset % BAR));
                written.add(new Note(ticks, note.rest(), !note.rest() && tied));
                offset += ticks;
                remaining -= ticks;
                tied = true;
            }
        }
        return written;
    }

    private void play(List<Note> notes, boolean countIn) {
        if (notes.isEmpty()) return;
        player.stop();
        if (!player.playPhrases(playbackEvents(notes, countIn))) feedback.setText("MIDI playback unavailable");
    }

    static List<EarTrainingSuite.Event> playbackEvents(List<Note> notes, boolean countIn) {
        List<EarTrainingSuite.Event> events = new ArrayList<>();
        if (countIn) for (int i = 0; i < 4; i++)
            events.add(new EarTrainingSuite.Event(750, 85, new int[]{i == 0 ? 76 : 77}, true));
        // Distribute fractional milliseconds so the whole phrase stays exactly on tempo.
        int ticks = 0;
        for (Note note : audible(notes)) {
            int start = ticks * 750 / 4;
            ticks += note.ticks();
            events.add(new EarTrainingSuite.Event(ticks * 750 / 4 - start,
                    note.rest() ? new int[0] : new int[]{64}));
        }
        return events;
    }

    private void insert(int ticks) {
        if (graded || filled() + ticks > totalTicks()) return;
        undo.push(List.copyOf(entry));
        boolean tied = tie.isSelected() && !rest.isSelected() && cursor > 0 && !entry.get(cursor - 1).rest();
        if (cursor < entry.size()) {
            Note next = entry.get(cursor);
            entry.set(cursor, new Note(next.ticks(), next.rest(), false));
        }
        entry.add(cursor++, new Note(ticks, rest.isSelected(), tied));
        tie.setSelected(false);
        update();
    }

    private void removeNote(int index) {
        if (graded || index < 0 || index >= entry.size()) return;
        undo.push(List.copyOf(entry));
        entry.remove(index);
        if (index < entry.size()) {
            Note next = entry.get(index);
            entry.set(index, new Note(next.ticks(), next.rest(), false));
        }
        cursor = index;
        update();
    }

    private int filled() { return entry.stream().mapToInt(Note::ticks).sum(); }
    private int totalTicks() { return (int) measures.getValue() * BAR; }

    private void update() {
        for (int i = 0; i < values.size(); i++) {
            values.get(i).setEnabled(!graded && i <= level.getSelectedIndex() + 1);
        }
        rest.setEnabled(!graded && level.getSelectedIndex() > 0);
        tie.setEnabled(!graded && level.getSelectedIndex() == 2 && cursor > 0 && !entry.get(cursor - 1).rest());
        if (!tie.isEnabled()) tie.setSelected(false);
        check.setEnabled(!graded && filled() == totalTicks());
        feedback.setText(String.format(java.util.Locale.ROOT,
                "Left/Right moves · Enter places · Delete removes · %.2f / %d beats", filled() / 4.0, totalTicks() / 4));
        score.refreshPointer();
    }

    private void grade() {
        if (graded || filled() != totalTicks()) return;
        graded = true;
        update();
        feedback.setText(audible(entry).equals(audible(target)) ? "Correct" : "Compare your answer with the solution");
        complete.run();
    }

    private final class Score extends StaffNoteEntry implements Scrollable {
        private static final int LEFT = 65;
        Score() {
            setPreferredSize(new Dimension(760, 230));
        }

        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) { return 24; }
        @Override public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
            return Math.max(24, visible.width - 24);
        }
        @Override public boolean getScrollableTracksViewportWidth() {
            return getParent() != null && getParent().getWidth() >= getPreferredSize().width;
        }
        @Override public boolean getScrollableTracksViewportHeight() { return true; }

        @Override Point keyboardOrigin() { return new Point(x(0), 75); }

        @Override Point keyboardMove(Point from, int dx, int dy) {
            int slot = Math.max(0, Math.min(entry.size(), location(from.x) + dx));
            int tick = entry.subList(0, slot).stream().mapToInt(Note::ticks).sum();
            return new Point(x(tick), 75);
        }

        @Override void edit(MouseEvent event) {
                    if (SwingUtilities.isRightMouseButton(event)) {
                        int tick = 0;
                        for (int i = 0; i < entry.size(); i++) {
                            if (Math.abs(event.getX() - x(tick)) <= 10) {
                                removeNote(i);
                                return;
                            }
                            tick += entry.get(i).ticks();
                        }
                        return;
                    }
                    if (!SwingUtilities.isLeftMouseButton(event)) return;
                    if (filled() + duration > totalTicks()) return;
                    cursor = location(event.getX());
                    insert(duration);
        }

        private int location(int position) {
            int ticks = 0;
            for (int i = 0; i < entry.size(); i++) {
                if (position <= x(ticks) + 4) return i;
                ticks += entry.get(i).ticks();
            }
            return entry.size();
        }

        private boolean inside(Point pointer) {
            return pointer != null && pointer.x >= LEFT && pointer.x <= x(totalTicks()) + 12
                    && pointer.y >= 36 && pointer.y <= 108;
        }

        @Override Preview previewAt(Point point) {
            if (graded || !inside(point)) return null;
            int slot = location(point.x);
            int tick = entry.subList(0, slot).stream().mapToInt(Note::ticks).sum();
            return new Preview(x(Math.min(tick, totalTicks() - 1)), 75, 9, duration, rest.isSelected(), -1,
                    filled() + duration <= totalTicks());
        }

        private int x(int ticks) { return LEFT + 22 + ticks * (getWidth() - LEFT - 55) / totalTicks(); }

        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, getWidth(), getHeight());
            staff(g, 75, "Your answer", acrossBarlines(entry));
            if (graded) staff(g, 170, "Solution", target);
            else paintPreview(g);
            g.dispose();
        }

        private void staff(Graphics2D g, int y, String title, List<Note> notes) {
            g.setColor(new Color(24, 41, 43));
            g.setFont(new Font("Segoe UI", Font.BOLD, 14));
            g.drawString(title, 20, y - 42);
            MusicGlyphs.glyph(g, '\uE069', "||", 22, y, 12);
            MusicGlyphs.fourFour(g, 44, y - 24, 12);
            int end = x(totalTicks()) + 10;
            for (int line = -2; line <= 2; line++) g.drawLine(20, y + line * 12, end, y + line * 12);
            g.drawLine(20, y - 24, 20, y + 24);
            g.drawLine(end, y - 24, end, y + 24);
            g.drawLine(end - 4, y - 24, end - 4, y + 24);
            for (int beat = 0; beat < totalTicks() / 4; beat++) {
                if (beat > 0 && beat % 4 == 0) {
                    g.setColor(new Color(24, 41, 43));
                    int barline = x(beat * 4) - 10;
                    g.drawLine(barline, y - 24, barline, y + 24);
                }
                g.setColor(new Color(123, 140, 140));
                g.drawString(Integer.toString(beat % 4 + 1), x(beat * 4), y + 40);
            }
            int ticks = 0;
            int previousX = 0;
            List<MusicGlyphs.BeamNote> beamNotes = new ArrayList<>();
            for (Note note : notes) {
                beamNotes.add(new MusicGlyphs.BeamNote(ticks, note.ticks(), x(ticks), y, note.rest()));
                ticks += note.ticks();
            }
            g.setColor(new Color(24, 41, 43));
            MusicGlyphs.beamGroups(g, beamNotes, 9);
            for (int i = 0; i < notes.size(); i++) {
                Note note = notes.get(i);
                int head = beamNotes.get(i).x();
                g.setColor(new Color(24, 41, 43));
                if (!MusicGlyphs.beamed(beamNotes, i)) MusicGlyphs.note(g, head, y, 9, note.ticks(), note.rest(), true);
                if (note.tiedFromPrevious()) g.draw(new QuadCurve2D.Double(previousX, y + 6,
                        (previousX + head) / 2.0, y + 20, head, y + 6));
                previousX = head;
            }
        }
    }
}
