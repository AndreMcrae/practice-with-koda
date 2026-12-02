package com.practicewithkoda;

import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import javax.swing.*;

/** SATB drills with direct staff entry and rule-based grading. */
final class PartWritingPanel extends JPanel {
    record Harmony(String label, int bass, int... tones) {}
    record Exercise(List<Harmony> chords, int[][] example, Key key) {}
    private record Placed(int step, boolean treble) {}
    private record Edit(int column, List<Placed> before, List<Placed> after) {}
    enum Key {
        C("C major", 0, 0), G("G major", 7, 1), D("D major", 2, 2), A("A major", 9, 3),
        F("F major", 5, -1), BB("B-flat major", 10, -2), EB("E-flat major", 3, -3),
        DB("D-flat major", 1, -5), E("E major", 4, 4), FS("F-sharp major", 6, 6),
        AB("A-flat major", 8, -4), B("B major", 11, 5),
        CM("C minor", 0, -3), CSM("C-sharp minor", 1, 4), DM("D minor", 2, -1),
        EBM("E-flat minor", 3, -6), EM("E minor", 4, 1), FM("F minor", 5, -4),
        FSM("F-sharp minor", 6, 3), GM("G minor", 7, -2), GSM("G-sharp minor", 8, 5),
        AM("A minor", 9, 0), BBM("B-flat minor", 10, -5), BM("B minor", 11, 2);
        final String label;
        final int tonic;
        final int fifths;
        Key(String label, int tonic, int fifths) { this.label = label; this.tonic = tonic; this.fifths = fifths; }
        @Override public String toString() { return label; }
        int alteration(int step) {
            int[] order = fifths < 0 ? new int[]{6, 2, 5, 1, 4, 0, 3} : new int[]{3, 0, 4, 1, 5, 2, 6};
            for (int i = 0; i < Math.abs(fifths); i++) if (Math.floorMod(step, 7) == order[i]) return Integer.signum(fifths);
            return 0;
        }
        int midi(int step) { return MelodicDictationPanel.midi(step - 28) + alteration(step); }
        boolean minor() { return label.endsWith("minor"); }
        int tonicStep() { return step(60 + tonic); }
        int pitchFor(int step, Harmony chord) {
            return midi(step) + (minor() && chord.label().startsWith("V")
                    && Math.floorMod(step - tonicStep(), 7) == 6 ? 1 : 0);
        }
        int step(int midi, Harmony chord) {
            for (int step = 10; step <= 47; step++) if (pitchFor(step, chord) == midi) return step;
            throw new IllegalArgumentException("Pitch outside chord spelling: " + midi);
        }
        int step(int midi) {
            for (int step = 10; step <= 47; step++) if (midi(step) == midi) return step;
            throw new IllegalArgumentException("Pitch outside key: " + midi);
        }
    }
    private static final Harmony I = new Harmony("I", 0, 0, 4, 7);
    private static final Harmony I6 = new Harmony("I⁶", 4, 0, 4, 7);
    private static final Harmony IV = new Harmony("IV", 5, 5, 9, 0);
    private static final Harmony II = new Harmony("ii", 2, 2, 5, 9);
    private static final Harmony II6 = new Harmony("ii⁶", 5, 2, 5, 9);
    private static final Harmony V = new Harmony("V", 7, 7, 11, 2);
    private static final Harmony V7 = new Harmony("V⁷", 7, 7, 11, 2, 5);
    private static final Harmony VI = new Harmony("vi", 9, 9, 0, 4);
    private static final String[] VOICES = {"Bass", "Tenor", "Alto", "Soprano"};
    private static final int[] LOW = {36, 48, 55, 60};
    private static final int[] HIGH = {60, 67, 74, 88};
    private static final Color INK = new Color(29, 47, 48);
    private static final Color TEAL = new Color(18, 107, 101);
    private final Main.MidiPlayer player;
    private final Random random = new Random();
    private final Score score = new Score();
    private final JTextArea feedback = new JTextArea(4, 55);
    private final JToggleButton exampleButton = new JToggleButton("Show Example");
    private final JComboBox<Key> keys = new JComboBox<>(Key.values());
    private final ChoiceButton<String> difficulty = new ChoiceButton<>(new String[]{"Easy", "Intermediate", "Advanced"});
    private final JSpinner length = new JSpinner(new SpinnerNumberModel(5, 4, 10, 1));
    private final JButton undoButton = Main.button("Undo");
    private final JButton redoButton = Main.button("Redo");
    private final java.util.Deque<Edit> undo = new java.util.ArrayDeque<>();
    private final java.util.Deque<Edit> redo = new java.util.ArrayDeque<>();
    private Exercise exercise;
    private final List<List<Placed>> entered = new ArrayList<>();

    PartWritingPanel(Main.MidiPlayer player) {
        super(new BorderLayout());
        this.player = player;
        setBorder(BorderFactory.createEmptyBorder(8, 12, 10, 12));
        JPanel work = new JPanel(new BorderLayout(0, 8));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        command(actions, "New Progression", this::reset);
        command(actions, "Play My Voicing", this::play);
        JButton check = Main.accentButton("Check Voice Leading", TEAL);
        check.addActionListener(e -> check());
        actions.add(check);
        exampleButton.addActionListener(e -> {
            exampleButton.setText(exampleButton.isSelected() ? "Edit My Voicing" : "Show Example");
            score.refreshPointer();
        });
        actions.add(exampleButton);
        JPanel options = new JPanel(new BorderLayout(14, 0));
        options.setBorder(BorderFactory.createEmptyBorder(4, 8, 5, 8));
        options.add(optionGroup("Key signature", keys), BorderLayout.CENTER);
        options.add(optionGroup("Difficulty", difficulty), BorderLayout.EAST);
        options.add(optionGroup("Chords", length), BorderLayout.WEST);
        actions.add(undoButton);
        actions.add(redoButton);
        keys.addActionListener(e -> reset());
        difficulty.addActionListener(e -> reset());
        length.addChangeListener(e -> reset());
        undoButton.addActionListener(e -> history(undo, redo, false));
        redoButton.addActionListener(e -> history(redo, undo, true));
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke("control Z"), "undo");
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke("control Y"), "redo");
        getActionMap().put("undo", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { history(undo, redo, false); }
        });
        getActionMap().put("redo", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { history(redo, undo, true); }
        });
        JPanel tools = new JPanel(new BorderLayout(0, 8));
        tools.add(actions, BorderLayout.NORTH);
        tools.add(options, BorderLayout.SOUTH);
        work.add(tools, BorderLayout.NORTH);
        work.add(score, BorderLayout.CENTER);
        feedback.setEditable(false);
        feedback.setLineWrap(true);
        feedback.setWrapStyleWord(true);
        work.add(new JScrollPane(feedback), BorderLayout.SOUTH);
        add(work, BorderLayout.NORTH);
        reset();
    }

    private static JPanel optionGroup(String title, JComponent choices) {
        JPanel group = new JPanel(new BorderLayout(0, 5));
        JLabel label = new JLabel(title);
        label.setFont(label.getFont().deriveFont(Font.BOLD));
        group.add(label, BorderLayout.NORTH);
        group.add(choices, BorderLayout.CENTER);
        return group;
    }

    private static void command(JPanel panel, String text, Runnable run) {
        JButton button = Main.button(text);
        button.addActionListener(e -> run.run());
        panel.add(button);
    }

    private void reset() {
        player.stop();
        Exercise previous = exercise;
        for (int attempt = 0; attempt < 6; attempt++) {
            exercise = generate(random, (Key) keys.getSelectedItem(), difficulty.getSelectedIndex(), (int) length.getValue());
            if (previous == null || !labels(previous).equals(labels(exercise))) break;
        }
        entered.clear();
        for (int i = 0; i < exercise.chords().size(); i++) entered.add(List.of());
        undo.clear();
        redo.clear();
        exampleButton.setSelected(false);
        exampleButton.setText("Show Example");
        feedback.setText("Arrows move the note · Enter places it · Delete removes it");
        refreshNotes();
    }

    private static List<String> labels(Exercise exercise) {
        return exercise.chords().stream().map(Harmony::label).toList();
    }

    private void refreshNotes() {
        undoButton.setEnabled(!undo.isEmpty());
        redoButton.setEnabled(!redo.isEmpty());
        score.repaint();
    }

    private void history(java.util.Deque<Edit> from, java.util.Deque<Edit> to, boolean forward) {
        if (from.isEmpty() || exampleButton.isSelected()) return;
        Edit edit = from.pop();
        entered.set(edit.column(), forward ? edit.after() : edit.before());
        to.push(edit);
        feedback.setText("");
        refreshNotes();
    }

    private int[] voicing(int column) {
        return entered.get(column).stream()
                .sorted(java.util.Comparator.comparing(Placed::treble).thenComparingInt(Placed::step))
                .mapToInt(note -> exercise.key().pitchFor(note.step(), exercise.chords().get(column))).toArray();
    }

    private void play() {
        int[][] pitches = exampleButton.isSelected() ? exercise.example()
                : java.util.stream.IntStream.range(0, entered.size()).mapToObj(this::voicing).toArray(int[][]::new);
        List<EarTrainingSuite.Event> events = new ArrayList<>();
        for (int[] chord : pitches) events.add(new EarTrainingSuite.Event(900, Arrays.stream(chord).filter(n -> n != 0).toArray()));
        if (!player.playPhrases(events)) feedback.setText("MIDI playback is unavailable.");
    }

    private void check() {
        List<String> errors = new ArrayList<>();
        for (int i = 0; i < entered.size(); i++) {
            int[] current = voicing(i);
            if (!complete(current)) {
                errors.add("Chord " + (i + 1) + " needs all four voices.");
                continue;
            }
            for (String error : vertical(exercise.chords().get(i), current))
                errors.add("Chord " + (i + 1) + " · " + error);
            if (i > 0 && complete(voicing(i - 1))) {
                for (String error : transition(exercise.chords().get(i - 1), exercise.chords().get(i), voicing(i - 1), current))
                    errors.add("Chords " + i + "–" + (i + 1) + " · " + error);
            }
        }
        feedback.setText(errors.isEmpty() ? "All chord and voice-leading checks passed." : String.join("\n", errors));
        feedback.setCaretPosition(0);
    }

    private static boolean complete(int[] pitches) {
        return pitches.length == 4 && Arrays.stream(pitches).allMatch(n -> n != 0);
    }

    static List<String> vertical(Harmony harmony, int[] notes) {
        List<String> errors = new ArrayList<>();
        int[] counts = new int[12];
        for (int voice = 0; voice < 4; voice++) {
            int midi = notes[voice];
            counts[Math.floorMod(midi, 12)]++;
            if (midi < LOW[voice] || midi > HIGH[voice]) errors.add(VOICES[voice] + " is outside its range.");
        }
        if (notes[0] % 12 != harmony.bass()) errors.add("Bass does not match the inversion.");
        for (int tone : harmony.tones()) if (counts[tone] == 0) {
            errors.add("Include all chord tones.");
            break;
        }
        for (int pc = 0; pc < 12; pc++) {
            final int pitchClass = pc;
            if (counts[pc] > 0 && Arrays.stream(harmony.tones()).noneMatch(t -> t == pitchClass)) {
                errors.add("A note is outside the named chord.");
                break;
            }
        }
        for (int i = 1; i < 4; i++) if (notes[i] < notes[i - 1]) {
            errors.add("Avoid voice crossing.");
            break;
        }
        if (notes[3] - notes[2] > 12 || notes[2] - notes[1] > 12)
            errors.add("Keep neighboring upper voices within an octave.");
        if (harmony.label().startsWith("V") && !harmony.label().equals("vi")
                && counts[(harmony.bass() + 4) % 12] > 1) errors.add("Do not double the leading tone.");
        return errors;
    }

    static List<String> transition(Harmony previous, Harmony next, int[] a, int[] b) {
        List<String> errors = new ArrayList<>();
        boolean overlap = false;
        boolean leaps = false;
        for (int i = 0; i < 4; i++) {
            if (Math.abs(b[i] - a[i]) > (i == 0 ? 12 : 7)) leaps = true;
            if (i > 0 && (b[i] < a[i - 1] || b[i - 1] > a[i])) overlap = true;
            if ((previous.label().equals("V") || previous.label().equals("V⁷"))
                    && List.of("I", "I⁶", "i", "i⁶").contains(next.label())) {
                if (a[i] % 12 == (previous.bass() + 4) % 12 && b[i] != a[i] + 1)
                    errors.add(VOICES[i] + " leading tone should rise to tonic.");
                if (previous.tones().length == 4 && a[i] % 12 == (previous.bass() + 10) % 12
                        && b[i] != a[i] - (next.label().startsWith("i") ? 2 : 1))
                    errors.add(VOICES[i] + " chordal seventh should resolve down by step.");
            }
            for (int j = i + 1; j < 4; j++) {
                int before = Math.floorMod(a[j] - a[i], 12);
                int after = Math.floorMod(b[j] - b[i], 12);
                if ((before == 0 || before == 7) && before == after
                        && sameDirection(b[i] - a[i], b[j] - a[j]))
                    errors.add("Parallel " + (before == 0 ? "octaves/unisons" : "fifths") + " in " + VOICES[i] + " and " + VOICES[j] + ".");
            }
        }
        int outer = Math.floorMod(b[3] - b[0], 12);
        if ((outer == 0 || outer == 7) && Math.abs(b[3] - a[3]) > 2
                && sameDirection(b[3] - a[3], b[0] - a[0]))
            errors.add("Avoid a leaping soprano into a direct outer perfect interval.");
        if (overlap) errors.add("Avoid voice overlap between chords.");
        if (leaps) errors.add("Reduce the large melodic leap.");
        return errors;
    }

    private static boolean sameDirection(int a, int b) {
        return a != 0 && Integer.signum(a) == Integer.signum(b);
    }

    static Exercise generate(Random random) {
        return generate(random, Key.C, random.nextInt(3));
    }

    static Exercise generate(Random random, Key key, int difficulty) {
        return generate(random, key, difficulty, 5);
    }

    static Exercise generate(Random random, Key key, int difficulty, int count) {
        for (int attempt = 0; attempt < 32; attempt++) {
            List<Harmony> template = new ArrayList<>();
            template.add(I);
            Harmony predominant = random.nextBoolean() ? IV : difficulty == 0 ? II : II6;
            List<Harmony> middle = switch (difficulty) {
                case 0 -> List.of(I, IV, VI);
                case 1 -> List.of(I, I6, IV, II6, VI);
                default -> List.of(I6, IV, II6, VI);
            };
            while (template.size() < count - 3) {
                Harmony next = attempt >= 24 ? I : middle.get(random.nextInt(middle.size()));
                template.add(next);
            }
            template.add(attempt >= 24 ? IV : predominant);
            template.add(difficulty == 2 ? V7 : V);
            template.add(I);
            if (key.minor()) template.replaceAll(PartWritingPanel::minorHarmony);
            List<Harmony> phrase = template.stream().map(chord -> new Harmony(chord.label(),
                    (chord.bass() + key.tonic) % 12,
                    Arrays.stream(chord.tones()).map(pc -> (pc + key.tonic) % 12).toArray())).toList();
            List<List<int[]>> possibilities = new ArrayList<>();
            for (Harmony chord : phrase) {
                List<int[]> choices = new ArrayList<>();
                enumerate(chord, new int[4], 0, choices);
                Collections.shuffle(choices, random);
                possibilities.add(choices);
            }
            int[][] notes = new int[phrase.size()][];
            var deadEnds = new ArrayList<java.util.Set<int[]>>();
            for (int i = 0; i < phrase.size(); i++) deadEnds.add(new java.util.HashSet<>());
            if (solve(phrase, possibilities, notes, 0, deadEnds)) return new Exercise(phrase, notes, key);
        }
        throw new IllegalStateException("No SATB voicing for this difficulty and key");
    }

    private static Harmony minorHarmony(Harmony chord) {
        if (chord == I) return new Harmony("i", 0, 0, 3, 7);
        if (chord == I6) return new Harmony("i⁶", 3, 0, 3, 7);
        if (chord == IV) return new Harmony("iv", 5, 5, 8, 0);
        if (chord == II) return new Harmony("VI", 8, 8, 0, 3);
        if (chord == II6) return new Harmony("ii°⁶", 5, 2, 5, 8);
        if (chord == VI) return new Harmony("VI", 8, 8, 0, 3);
        return chord;
    }

    private static void enumerate(Harmony chord, int[] notes, int voice, List<int[]> choices) {
        if (voice == 4) {
            if (vertical(chord, notes).isEmpty()) choices.add(notes.clone());
            return;
        }
        for (int midi = LOW[voice]; midi <= HIGH[voice]; midi++) {
            final int pc = midi % 12;
            if ((voice == 0 && pc != chord.bass()) || (voice > 0 && midi < notes[voice - 1])
                    || Arrays.stream(chord.tones()).noneMatch(t -> t == pc)) continue;
            notes[voice] = midi;
            enumerate(chord, notes, voice + 1, choices);
        }
    }

    private static boolean solve(List<Harmony> phrase, List<List<int[]>> choices, int[][] notes, int i,
                                 List<java.util.Set<int[]>> deadEnds) {
        if (i == notes.length) return true;
        if (i > 0 && deadEnds.get(i).contains(notes[i - 1])) return false;
        for (int[] chord : choices.get(i)) {
            if (i > 0 && !transition(phrase.get(i - 1), phrase.get(i), notes[i - 1], chord).isEmpty()) continue;
            notes[i] = chord;
            if (solve(phrase, choices, notes, i + 1, deadEnds)) return true;
        }
        if (i > 0) deadEnds.get(i).add(notes[i - 1]);
        return false;
    }

    private final class Score extends StaffNoteEntry {
        private static final int TREBLE = 65;
        private static final int BASS = 175;
        private static final int LEFT = 144;

        Score() {
            setPreferredSize(new Dimension(820, 303));
        }

        @Override Point keyboardOrigin() { return entered.isEmpty() ? null : new Point(center(0), BASS + 24); }

        @Override Point keyboardMove(Point from, int dx, int dy) {
            int slot = Math.max(0, Math.min(entered.size() - 1, column(from.x) + dx));
            int y = from.y + dy * 6;
            if (dy < 0 && from.y >= BASS - 22 && y < BASS - 22) y = TREBLE + 54;
            else if (dy > 0 && from.y <= TREBLE + 54 && y > TREBLE + 54) y = BASS - 18;
            return new Point(center(slot), Math.max(TREBLE - 39, Math.min(BASS + 75, y)));
        }

        @Override void edit(MouseEvent event) {
                    int column = column(event.getX());
                    Placed note = placedAt(event.getY());
                    List<Placed> previous = entered.get(column);
                    List<Placed> next = new ArrayList<>(previous);
                    if (SwingUtilities.isRightMouseButton(event)) {
                        if (!next.remove(note)) return;
                    } else if (SwingUtilities.isLeftMouseButton(event)) {
                        if (next.size() >= 4 || !event.isShiftDown() && next.contains(note)) return;
                        next.add(note);
                    } else return;
                    var saved = List.copyOf(next);
                    entered.set(column, saved);
                    undo.push(new Edit(column, previous, saved));
                    redo.clear();
                    feedback.setText("");
                    refreshNotes();
        }

        private int span() { return Math.max(1, getWidth() - LEFT - 28); }
        private int column(int x) { return (x - LEFT) * entered.size() / span(); }
        private int center(int column) { return LEFT + (2 * column + 1) * span() / (2 * entered.size()); }
        private Placed placedAt(int y) {
            boolean treble = y < BASS - 22;
            int top = treble ? TREBLE : BASS;
            return new Placed((treble ? 30 : 18) + Math.round((top + 48 - y) / 6f), treble);
        }
        private boolean valid(Point point) {
            return point != null && point.x >= LEFT && point.x < LEFT + span()
                    && point.y >= TREBLE - 39 && point.y <= BASS + 75;
        }

        @Override Preview previewAt(Point point) {
            if (exampleButton.isSelected() || !valid(point)) return null;
            int column = column(point.x);
            Placed note = placedAt(point.y);
            int top = note.treble() ? TREBLE : BASS;
            return new Preview(center(column), noteY(note), 12, 8, false, top, entered.get(column).size() < 4);
        }

        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, getWidth(), getHeight());
            g.setColor(INK);
            for (int top : new int[]{TREBLE, BASS}) {
                for (int i = 0; i < 5; i++) g.drawLine(20, top + i * 12, LEFT + span(), top + i * 12);
                MusicGlyphs.clef(g, 30, top, 12, top == TREBLE);
                int fifths = exercise.key().fifths;
                int[] offsets = MusicGlyphs.signatureOffsets(fifths);
                for (int i = 0; i < Math.abs(fifths); i++)
                    MusicGlyphs.accidental(g, 61 + i * 10, top + offsets[i] + (top == BASS ? 12 : 0), 10, Integer.signum(fifths));
            }
            g.drawLine(20, TREBLE, 20, BASS + 48);
            g.drawLine(LEFT + span(), TREBLE, LEFT + span(), BASS + 48);
            g.setFont(new Font("Segoe UI", Font.BOLD, 17));
            for (int i = 0; i < entered.size(); i++) {
                int x = center(i);
                String label = exercise.chords().get(i).label();
                g.setColor(INK);
                g.drawString(label, x - g.getFontMetrics().stringWidth(label) / 2, 282);
                List<Placed> notes = entered.get(i);
                if (exampleButton.isSelected()) {
                    notes = new ArrayList<>();
                    for (int v = 0; v < 4; v++) notes.add(new Placed(
                            exercise.key().step(exercise.example()[i][v], exercise.chords().get(i)), v >= 2));
                }
                for (boolean treble : new boolean[]{false, true}) {
                    var staff = notes.stream().filter(note -> note.treble() == treble)
                            .sorted(java.util.Comparator.comparingInt(Placed::step)).toList();
                    int previousStep = -99;
                    boolean shifted = false;
                    for (int v = 0; v < staff.size(); v++) {
                        Placed note = staff.get(v);
                        shifted = note.step() - previousStep <= 1 && !shifted;
                        draw(g, x + (shifted ? 15 : 0), note, v > 0 || staff.size() == 1,
                                exampleButton.isSelected() ? TEAL : INK);
                        if (exercise.key().pitchFor(note.step(), exercise.chords().get(i)) != exercise.key().midi(note.step()))
                            MusicGlyphs.accidental(g, x - 21, noteY(note), 12, exercise.key().alteration(note.step()) + 1);
                        previousStep = note.step();
                    }
                }
            }
            paintPreview(g);
            g.dispose();
        }

        private int noteY(Placed note) {
            int top = note.treble() ? TREBLE : BASS;
            int bottom = note.treble() ? 30 : 18;
            return top + 48 - (note.step() - bottom) * 6;
        }

        private void draw(Graphics2D g, int x, Placed note, boolean stemUp, Color color) {
            int top = note.treble() ? TREBLE : BASS;
            int y = noteY(note);
            g.setColor(color);
            Main.StaffPanel.ledger(g, x, y, top);
            MusicGlyphs.note(g, x, y, 12, 8, false, stemUp);
        }
    }
}
