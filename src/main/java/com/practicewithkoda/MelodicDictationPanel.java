package com.practicewithkoda;

import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.TreeMap;
import javax.swing.*;

final class MelodicDictationPanel extends JPanel {
    private static final Color INK = new Color(27, 46, 48);
    private static final Color TEAL = new Color(18, 107, 101);
    private static final Color GRID = new Color(215, 226, 226);
    private static final int BAR = 16;
    private static final int END = BAR * 2;
    private static final int REST = Integer.MIN_VALUE;
    private static final int[] SEMITONES = {0, 2, 4, 5, 7, 9, 11};
    record Note(int pitch, int ticks, boolean tied) {
        Note(int pitch, int ticks) { this(pitch, ticks, false); }
    }

    private final Main.MidiPlayer player;
    private final Runnable complete;
    private final Random random = new Random();
    private final TreeMap<Integer, Note> entry = new TreeMap<>();
    private final java.util.Deque<TreeMap<Integer, Note>> undo = new java.util.ArrayDeque<>();
    private final JLabel status = new JLabel(" ");
    private final Score score = new Score();
    private final JCheckBox rest = new JCheckBox("Rest");
    private final JCheckBox tie = new JCheckBox("Tie from previous");
    private final JComboBox<PartWritingPanel.Key> key = new JComboBox<>(PartWritingPanel.Key.values());
    private final JComboBox<String> difficulty = new JComboBox<>(new String[]{"Easy", "Intermediate", "Advanced"});
    private final JSpinner bpm = new JSpinner(new SpinnerNumberModel(80, 40, 200, 1));
    private final JButton check = Main.accentButton("Check Melody", TEAL);
    private List<Note> target;
    private MelodyLibrary.Excerpt excerpt;
    private int duration = 4;
    private boolean graded;

    MelodicDictationPanel(Main.MidiPlayer player, Runnable complete) {
        super(new BorderLayout());
        this.player = player;
        this.complete = complete;
        setBorder(BorderFactory.createEmptyBorder(0, 4, 3, 4));
        JPanel body = new JPanel(new BorderLayout(0, 3));
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 7, 2));
        command(controls, "Play Cadence", () -> playEvents(EarTrainingSuite.cadence(
                60 + selectedKey().tonic, beatMillis(), selectedKey().minor())));
        command(controls, "Play Melody", () -> play(target));
        command(controls, "Play My Answer", this::playEntry);
        command(controls, "New Melody", this::reset);
        check.addActionListener(e -> grade());
        controls.add(check);
        JPanel settings = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        settings.add(new JLabel("Key"));
        settings.add(key);
        settings.add(new JLabel("Difficulty"));
        settings.add(difficulty);
        settings.add(new JLabel("BPM"));
        settings.add(bpm);
        key.addActionListener(e -> reset());
        difficulty.addActionListener(e -> reset());
        JPanel palette = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        ButtonGroup durations = new ButtonGroup();
        String[] names = {"Whole", "Half", "Quarter", "Eighth", "Sixteenth"};
        int[] ticks = {16, 8, 4, 2, 1};
        for (int i = 0; i < names.length; i++) {
            int value = ticks[i];
            JToggleButton button = new JToggleButton(names[i], value == duration);
            button.setIcon(new NoteIcon(value));
            durations.add(button);
            palette.add(button);
            button.addActionListener(e -> {
                duration = value;
                score.repaint();
            });
        }
        palette.add(rest);
        palette.add(tie);
        rest.addActionListener(e -> score.repaint());
        command(palette, "Undo", this::undoEntry);
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke("control Z"), "undo");
        getActionMap().put("undo", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { undoEntry(); }
        });
        command(palette, "Clear", () -> {
            if (!graded && !entry.isEmpty()) {
                rememberEntry();
                entry.clear();
                update();
            }
        });
        JPanel top = new JPanel(new BorderLayout());
        top.add(controls, BorderLayout.NORTH);
        top.add(settings, BorderLayout.CENTER);
        top.add(palette, BorderLayout.SOUTH);
        body.add(top, BorderLayout.NORTH);
        body.add(score, BorderLayout.CENTER);
        body.add(status, BorderLayout.SOUTH);
        add(body, BorderLayout.CENTER);
        reset();
    }

    private static void command(JPanel panel, String text, Runnable action) {
        JButton button = Main.button(text);
        button.addActionListener(e -> action.run());
        panel.add(button);
    }

    private void reset() {
        player.stop();
        excerpt = MelodyLibrary.choose(selectedKey().minor(), difficulty.getSelectedIndex(), excerpt, random);
        target = excerpt.notes();
        entry.clear();
        undo.clear();
        graded = false;
        update();
    }

    static int midi(int pitch) {
        return 60 + 12 * Math.floorDiv(pitch, 7) + SEMITONES[Math.floorMod(pitch, 7)];
    }

    private PartWritingPanel.Key selectedKey() { return (PartWritingPanel.Key) key.getSelectedItem(); }
    private int beatMillis() {
        try { bpm.commitEdit(); } catch (java.text.ParseException ignored) { }
        return Math.round(60_000f / (int) bpm.getValue());
    }

    private void rememberEntry() { undo.push(new TreeMap<>(entry)); }

    private void undoEntry() {
        if (graded || undo.isEmpty()) return;
        entry.clear();
        entry.putAll(undo.pop());
        update();
    }

    private boolean canTie(int tick, int pitch) {
        var previous = entry.lowerEntry(tick);
        return pitch != REST && previous != null && previous.getValue().pitch() == pitch
                && previous.getKey() + previous.getValue().ticks() == tick;
    }

    private void cleanTies() {
        entry.replaceAll((tick, note) -> note.tied() && !canTie(tick, note.pitch())
                ? new Note(note.pitch(), note.ticks()) : note);
    }

    private void playEntry() {
        if (entry.isEmpty()) return;
        List<Note> notes = new ArrayList<>();
        int time = 0;
        for (var item : entry.entrySet()) {
            if (item.getKey() > time) notes.add(new Note(REST, item.getKey() - time));
            notes.add(item.getValue());
            time = item.getKey() + item.getValue().ticks();
        }
        play(notes);
    }

    private void play(List<Note> notes) {
        List<EarTrainingSuite.Event> events = new ArrayList<>();
        int beat = beatMillis();
        int time = 0;
        for (int i = 0; i < notes.size(); i++) {
            Note note = notes.get(i);
            int start = time * beat / 4;
            time += note.ticks();
            while (i + 1 < notes.size() && notes.get(i + 1).tied() && notes.get(i + 1).pitch() == note.pitch())
                time += notes.get(++i).ticks();
            events.add(new EarTrainingSuite.Event(time * beat / 4 - start,
                    note.pitch() == REST ? new int[0] : new int[]{selectedKey().midi(selectedKey().tonicStep() + note.pitch())}));
        }
        playEvents(events);
    }

    private void playEvents(List<EarTrainingSuite.Event> events) {
        player.stop();
        if (!player.playPhrases(events)) status.setText("MIDI playback is unavailable.");
    }

    private int filled() {
        return entry.values().stream().mapToInt(Note::ticks).sum();
    }

    private void update() {
        check.setEnabled(!graded && filled() == END);
        score.refreshPointer();
        if (!graded) status.setText("Arrows move · Enter places · Delete removes · %.2f / 8 beats".formatted(filled() / 4.0));
        score.repaint();
    }

    private boolean canPlace(int time) {
        if (time < 0 || time >= END || time % BAR + duration > BAR) return false;
        var before = entry.lowerEntry(time);
        var after = entry.higherEntry(time);
        return (before == null || before.getKey() + before.getValue().ticks() <= time)
                && (after == null || time + duration <= after.getKey());
    }

    private void grade() {
        if (graded || filled() != END) return;
        graded = true;
        int time = 0;
        int pitch = 0;
        int rhythm = 0;
        for (Note expected : target) {
            Note actual = entry.get(time);
            if (actual != null && actual.pitch() == expected.pitch()) pitch++;
            if (actual != null && actual.ticks() == expected.ticks() && actual.tied() == expected.tied()) rhythm++;
            time += expected.ticks();
        }
        update();
        status.setText((pitch == target.size() && rhythm == target.size() ? "Correct melody"
                : "Pitch %d/%d · Rhythm %d/%d · Compare with the solution".formatted(
                        pitch, target.size(), rhythm, target.size())) + " · Bach, " + excerpt.source());
        complete.run();
    }

    private final class Score extends StaffNoteEntry {
        private static final int LEFT = 103;
        private static final int TOP = 54;
        private static final int STEP = 6;

        Score() {
            setPreferredSize(new Dimension(810, 300));
        }

        @Override Point keyboardOrigin() { return new Point(x(0), y(TOP, 0)); }
        @Override Point keyboardMove(Point from, int dx, int dy) {
            int tick = rawPosition(from.x);
            // Move by the selected duration when stepping forward from an existing note.
            int step = dx > 0 && entry.containsKey(tick) ? entry.get(tick).ticks() : 1;
            int next = Math.max(0, Math.min(END - 1, tick + dx * step));
            return new Point(x(next), Math.max(TOP - 33, Math.min(TOP + 90, from.y + dy * STEP)));
        }

        @Override void edit(MouseEvent e) {
            int time = position(e.getX());
            if (SwingUtilities.isRightMouseButton(e)) {
                var item = entry.floorEntry(time);
                if (item != null && time < item.getKey() + item.getValue().ticks()) {
                    rememberEntry();
                    entry.remove(item.getKey());
                }
            } else if (SwingUtilities.isLeftMouseButton(e) && canPlace(time)) {
                int pitch = rest.isSelected() ? REST : pitch(e.getY());
                rememberEntry();
                entry.put(time, new Note(pitch, duration, tie.isSelected() && canTie(time, pitch)));
            }
            cleanTies();
            MelodicDictationPanel.this.update();
        }

        private boolean inStaff(Point point) {
            return point != null && point.x >= left() && point.x < getWidth() - 20
                    && point.y >= TOP - 33 && point.y <= TOP + 90;
        }

        @Override Preview previewAt(Point point) {
            if (graded || !inStaff(point)) return null;
            int time = position(point.x);
            boolean isRest = rest.isSelected();
            return new Preview(x(time), isRest ? TOP + 24 : y(TOP, pitch(point.y)),
                    12, duration, isRest, TOP, canPlace(time));
        }

        private int left() { return Math.max(LEFT, 84 + Math.abs(selectedKey().fifths) * 9); }
        private int span() { return Math.max(1, getWidth() - left() - 20); }
        private int rawPosition(int x) { return (int) Math.floor((x - left()) * (double) END / span()); }
        private int position(int x) {
            int tick = rawPosition(x);
            var existing = entry.floorEntry(tick);
            return existing != null && tick < existing.getKey() + existing.getValue().ticks() ? existing.getKey() : tick;
        }
        private int x(int tick) { return left() + (int) ((tick + 0.65) * span() / END); }
        private int pitch(int y) {
            return 30 + Math.round((TOP + 48 - y) / (float) STEP) - selectedKey().tonicStep();
        }
        private int y(int top, int pitch) { return top + 48 - (selectedKey().tonicStep() + pitch - 30) * STEP; }

        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, getWidth(), getHeight());
            staff(g, TOP, "Your melody");
            drawPhrase(g, entry, TOP, INK);
            if (graded) {
                int solutionTop = 193;
                staff(g, solutionTop, "Solution");
                var solution = new java.util.TreeMap<Integer, Note>();
                int time = 0;
                for (Note note : target) {
                    solution.put(time, note);
                    time += note.ticks();
                }
                drawPhrase(g, solution, solutionTop, TEAL);
            } else paintPreview(g);
            g.dispose();
        }

        private void drawPhrase(Graphics2D g, java.util.Map<Integer, Note> notes, int top, Color color) {
            List<MusicGlyphs.BeamNote> group = new ArrayList<>();
            notes.forEach((tick, note) -> group.add(new MusicGlyphs.BeamNote(tick, note.ticks(),
                    x(tick), note.pitch() == REST ? top + 24 : y(top, note.pitch()), note.pitch() == REST)));
            g.setColor(color);
            for (int i = 0; i < group.size(); i++) {
                var n = group.get(i);
                if (MusicGlyphs.beamed(group, i)) ledger(g, n.x(), n.y(), top);
                else draw(g, n.tick(), notes.get(n.tick()), top, color);
            }
            MusicGlyphs.beamGroups(g, group, 12, top + 24);
            for (int i = 1; i < group.size(); i++) {
                var n = group.get(i);
                var previous = group.get(i - 1);
                if (notes.get(n.tick()).tied() && !n.rest())
                    g.draw(new java.awt.geom.QuadCurve2D.Double(previous.x() + 4, n.y() + 7,
                            (previous.x() + n.x()) / 2.0, n.y() + 25, n.x() - 4, n.y() + 7));
            }
        }

        private void ledger(Graphics2D g, int x, int y, int top) {
            for (int ledger = top + 60; ledger <= y; ledger += 12) g.drawLine(x - 9, ledger, x + 9, ledger);
            for (int ledger = top - 12; ledger >= y; ledger -= 12) g.drawLine(x - 9, ledger, x + 9, ledger);
        }

        private void staff(Graphics2D g, int top, String name) {
            g.setColor(INK);
            g.setFont(new Font("Segoe UI", Font.BOLD, 14));
            g.drawString(name, 18, top - 36);
            g.setStroke(new BasicStroke(1.3f));
            for (int i = 0; i < 5; i++) g.drawLine(18, top + i * 12, left() + span(), top + i * 12);
            MusicGlyphs.clef(g, 22, top, 12, true);
            int fifths = selectedKey().fifths;
            int[] offsets = MusicGlyphs.signatureOffsets(fifths);
            for (int i = 0; i < Math.abs(fifths); i++)
                MusicGlyphs.accidental(g, 49 + i * 9, top + offsets[i], 9, Integer.signum(fifths));
            MusicGlyphs.fourFour(g, 61 + Math.abs(fifths) * 9, top, 12);
            for (int tick = 0; tick <= END; tick += 4) {
                int boundary = left() + tick * span() / END;
                g.setColor(tick % BAR == 0 ? INK : GRID);
                g.drawLine(boundary, top, boundary, top + 48);
            }
        }

        private void draw(Graphics2D g, int time, Note note, int top, Color color) {
            int x = x(time);
            int y = note.pitch() == REST ? top + 24 : y(top, note.pitch());
            g.setColor(color);
            if (note.pitch() != REST) ledger(g, x, y, top);
            MusicGlyphs.note(g, x, y, 12, note.ticks(), note.pitch() == REST, note.pitch() == REST || note.pitch() < 6);
        }
    }

    private static void symbol(Graphics2D g, int x, int y, int ticks, boolean rest, boolean up) {
        MusicGlyphs.note(g, x, y, 8, ticks, rest, up);
    }

    record NoteIcon(int ticks) implements Icon {
        @Override public int getIconWidth() { return 22; }
        @Override public int getIconHeight() { return 29; }
        @Override public void paintIcon(Component c, Graphics graphics, int x, int y) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setColor(c.getForeground());
            symbol(g, x + 8, y + 24, ticks, false, true);
            g.dispose();
        }
    }
}
