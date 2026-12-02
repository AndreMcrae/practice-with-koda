package com.practicewithkoda;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import javax.swing.*;

final class EarTrainingSuite extends JPanel {
    enum Mode {
        DICTATION("Harmonic Dictation"), INTERVAL("Intervals"),
        DEGREE("Scale Degrees"), RHYTHM("Rhythm"), MELODY("Melodic Dictation"), PART_WRITING("Part Writing");

        final String label;
        Mode(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    record Event(int millis, int gateMillis, int[] notes, boolean percussion) {
        Event(int millis, int... notes) { this(millis, millis * 4 / 5, notes, false); }
        Event(int millis, int gateMillis, int[] notes) { this(millis, gateMillis, notes, false); }
    }
    record Question(List<Event> audio, List<String> options, int correct) {}

    private static final List<String> INTERVALS = List.of("Minor second", "Major second", "Minor third",
            "Major third", "Perfect fourth", "Tritone", "Perfect fifth", "Minor sixth",
            "Major sixth", "Minor seventh", "Major seventh", "Octave");
    private static final List<String> DEGREES = List.of("1 · Tonic", "2 · Supertonic", "3 · Mediant",
            "4 · Subdominant", "5 · Dominant", "6 · Submediant", "7 · Leading tone");
    private static final int[] SCALE = {0, 2, 4, 5, 7, 9, 11};
    private static final int[] MINOR_SCALE = {0, 2, 3, 5, 7, 8, 10};
    private static final String[] CHROMATIC = {"1", "b2", "2", "b3", "3", "4", "#4", "5", "b6", "6", "b7", "7"};

    private final PracticeLog log;
    private final JLabel goal = new JLabel();
    private final Main.EarTrainingPanel dictation;
    private final Main.MidiPlayer player = new Main.MidiPlayer();
    private final Random random = new Random();
    private final CardLayout cards = new CardLayout();
    private final JPanel exercises = new JPanel(cards);
    private final ChoiceButton<Mode> modes = new ChoiceButton<>(Mode.values(), Mode.values().length, true);
    private final JPanel recognition = new JPanel(new BorderLayout(8, 12));
    private final JLayeredPane answer = new JLayeredPane() {
        @Override public void doLayout() {
            int whiteCount = modes.getSelectedItem() == Mode.DEGREE ? 7 : 8;
            for (var component : getComponents()) {
                if (!(component instanceof JButton key)) continue;
                int semitone = (int) key.getClientProperty("semitone");
                int white = 0;
                for (int i = 0; i < semitone; i++) if (!blackKey(i)) white++;
                int x = white * getWidth() / whiteCount;
                int width = (white + 1) * getWidth() / whiteCount - x;
                if (blackKey(semitone)) {
                    int narrow = width * 3 / 5;
                    key.setBounds(x - narrow / 2, 0, narrow, getHeight() * 3 / 5);
                } else key.setBounds(x, 0, width, getHeight());
            }
        }
    };
    private final List<JButton> answerButtons = new ArrayList<>();
    private final RhythmDictationPanel rhythm;
    private final JLabel feedback = new JLabel(" ");
    private final JLabel heading = new JLabel();
    private final JButton next = Main.button("Next");
    private final JButton playCadence = Main.button("Play Cadence");
    private final JComboBox<String> degreeKey = new JComboBox<>(
            java.util.Arrays.copyOfRange(Main.ProgressionGenerator.KEYS, 1, Main.ProgressionGenerator.KEYS.length));
    private final JButton degreeSettings = Main.button("Degrees...");
    private final java.util.SortedSet<Integer> degreePool = new java.util.TreeSet<>();
    private final JToggleButton autoNext = new JToggleButton("Auto Advance");
    private Question question;
    private final Timer advance = new Timer(1250, e -> {
        newQuestion();
        playPrompt();
    });
    private boolean checked;
    private boolean unsaved;
    private final Timer goalRefresh = new Timer(5_000, e -> refreshGoal());

    EarTrainingSuite(PracticeLog log) {
        super(new BorderLayout(0, 4));
        this.log = log;
        advance.setRepeats(false);
        dictation = new Main.EarTrainingPanel(this::completeExercise, log);
        rhythm = new RhythmDictationPanel(player, this::completeExercise);
        JPanel navigation = new JPanel(new BorderLayout());
        navigation.setBorder(BorderFactory.createEmptyBorder(2, 4, 3, 4));
        navigation.add(modes, BorderLayout.CENTER);
        goal.setHorizontalAlignment(SwingConstants.RIGHT);
        var goalRow = new JPanel(new BorderLayout(6, 0));
        goalRow.setOpaque(false);
        goalRow.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 4));
        goalRow.add(goal, BorderLayout.EAST);
        goalRow.add(KodaPortrait.listening(42), BorderLayout.WEST);
        add(goalRow, BorderLayout.SOUTH);
        add(navigation, BorderLayout.NORTH);
        exercises.add(dictation, "dictation");
        exercises.add(recognition, "recognition");
        exercises.add(rhythm, "rhythm");
        exercises.add(new MelodicDictationPanel(player, this::completeExercise), "melody");
        exercises.add(new PartWritingPanel(player), "partWriting");
        add(exercises, BorderLayout.CENTER);
        buildRecognition();
        modes.addActionListener(e -> switchMode());
        refreshGoal();
    }

    @Override public void addNotify() {
        super.addNotify();
        goalRefresh.start();
    }

    @Override public void removeNotify() {
        goalRefresh.stop();
        stopAudio();
        super.removeNotify();
    }

    private void buildRecognition() {
        recognition.setBorder(BorderFactory.createEmptyBorder(8, 12, 10, 12));
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, 22f));
        JButton play = Main.accentButton("Play", new java.awt.Color(18, 107, 101));
        play.addActionListener(e -> playPrompt());
        playCadence.addActionListener(e -> playAudio(question.audio().subList(0, 4)));
        loadDegreeSettings();
        degreeKey.addActionListener(e -> {
            if (degreeKey.getClientProperty("custom") == null) useDiatonicDegrees();
            saveDegreeSettings();
            newQuestion();
        });
        degreeSettings.addActionListener(e -> chooseDegrees());
        next.addActionListener(e -> newQuestion());
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        autoNext.setSelected(Boolean.parseBoolean(log.values.getProperty("ear.autoAdvance", "false")));
        autoNext.addActionListener(e -> {
            log.values.setProperty("ear.autoAdvance", Boolean.toString(autoNext.isSelected()));
            log.save(this);
            if (autoNext.isSelected() && checked) advance.restart();
            else advance.stop();
        });
        for (var control : new JComponent[]{degreeKey, degreeSettings, playCadence, play, next, autoNext}) controls.add(control);
        JPanel form = new JPanel(new BorderLayout(0, 12));
        form.add(heading, BorderLayout.NORTH);
        JPanel body = new JPanel(new BorderLayout(0, 14));
        body.add(controls, BorderLayout.NORTH);
        answer.setPreferredSize(new java.awt.Dimension(675, 180));
        body.add(answer, BorderLayout.CENTER);
        form.add(body, BorderLayout.CENTER);
        form.add(feedback, BorderLayout.SOUTH);
        recognition.add(form, BorderLayout.NORTH);
    }

    void stopAudio() {
        advance.stop();
        dictation.stopAudio();
        player.stop();
    }

    void openMode(Mode mode) {
        if (modes.getSelectedItem() == mode) switchMode();
        else modes.select(mode.ordinal());
    }

    private void switchMode() {
        stopAudio();
        refreshGoal();
        if (modes.getSelectedItem() == Mode.DICTATION) cards.show(exercises, "dictation");
        else if (modes.getSelectedItem() == Mode.RHYTHM) cards.show(exercises, "rhythm");
        else if (modes.getSelectedItem() == Mode.MELODY) cards.show(exercises, "melody");
        else if (modes.getSelectedItem() == Mode.PART_WRITING) cards.show(exercises, "partWriting");
        else {
            newQuestion();
            cards.show(exercises, "recognition");
        }
    }

    private void newQuestion() {
        advance.stop();
        player.stop();
        Mode mode = modes.getSelectedItem();
        question = mode == Mode.DEGREE ? degreeQuestion(60 + Main.ProgressionGenerator.tonic(degreeKey()),
                isMinorDegree(), List.copyOf(degreePool), random) : generate(mode, random);
        playCadence.setVisible(mode == Mode.DEGREE);
        degreeKey.setVisible(mode == Mode.DEGREE);
        degreeSettings.setVisible(mode == Mode.DEGREE);
        heading.setText(mode.label);
        checked = false;
        answer.removeAll();
        answerButtons.clear();
        if (mode == Mode.INTERVAL) {
            JButton root = pianoKey("Root", 0);
            root.setEnabled(false);
            answer.add(root, Integer.valueOf(0));
        } else {
            for (int pitch = 0; pitch < 12; pitch++) {
                if (degreePool.contains(pitch)) continue;
                JButton accidental = pianoKey("", pitch);
                accidental.setEnabled(false);
                accidental.setFocusable(false);
                answer.add(accidental, Integer.valueOf(blackKey(pitch) ? 1 : 0));
            }
        }
        for (int i = 0; i < question.options().size(); i++) {
            int choice = i;
            int pitch = mode == Mode.INTERVAL ? i + 1 : List.copyOf(degreePool).get(i);
            String[] intervals = {"m2", "M2", "m3", "M3", "P4", "TT", "P5", "m6", "M6", "m7", "M7", "P8"};
            JButton button = pianoKey(mode == Mode.INTERVAL ? intervals[i] : CHROMATIC[pitch], pitch);
            button.setToolTipText(question.options().get(i));
            button.getAccessibleContext().setAccessibleName(question.options().get(i));
            button.addActionListener(e -> grade(choice));
            answerButtons.add(button);
            answer.add(button, Integer.valueOf(blackKey(pitch) ? 1 : 0));
        }
        answer.revalidate();
        answer.repaint();
        feedback.setText(" ");
    }

    private String degreeKey() { return String.valueOf(degreeKey.getSelectedItem()); }
    private boolean isMinorDegree() { return degreeKey().endsWith("minor"); }

    private void useDiatonicDegrees() {
        degreePool.clear();
        for (int pitch : isMinorDegree() ? MINOR_SCALE : SCALE) degreePool.add(pitch);
    }

    private void loadDegreeSettings() {
        degreeKey.setSelectedItem(log.values.getProperty("ear.degreeKey", "C major"));
        useDiatonicDegrees();
        String saved = log.values.getProperty("ear.degreePool", "");
        var valid = new java.util.TreeSet<Integer>();
        for (String token : saved.split(",")) {
            try {
                int value = Integer.parseInt(token);
                if (value >= 0 && value < 12) valid.add(value);
            } catch (NumberFormatException ignored) { }
        }
        if (!valid.isEmpty()) {
            degreePool.clear();
            degreePool.addAll(valid);
            degreeKey.putClientProperty("custom", true);
        }
    }

    private void saveDegreeSettings() {
        log.values.setProperty("ear.degreeKey", degreeKey());
        log.values.setProperty("ear.degreePool", degreeKey.getClientProperty("custom") == null ? ""
                : degreePool.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(",")));
        log.save(this);
    }

    private void chooseDegrees() {
        var panel = new JPanel(new BorderLayout(0, 10));
        var pitches = new JPanel(new GridLayout(2, 6, 8, 4));
        JCheckBox[] boxes = new JCheckBox[12];
        for (int i = 0; i < boxes.length; i++) {
            boxes[i] = new JCheckBox(CHROMATIC[i], degreePool.contains(i));
            pitches.add(boxes[i]);
        }
        var presets = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton diatonic = Main.button("Diatonic");
        JButton all = Main.button("All 12 pitches");
        diatonic.addActionListener(e -> {
            for (var box : boxes) box.setSelected(false);
            for (int pitch : isMinorDegree() ? MINOR_SCALE : SCALE) boxes[pitch].setSelected(true);
        });
        all.addActionListener(e -> { for (var box : boxes) box.setSelected(true); });
        presets.add(diatonic);
        presets.add(all);
        panel.add(pitches);
        panel.add(presets, BorderLayout.SOUTH);
        DesktopTheme.recolor(panel);
        if (JOptionPane.showConfirmDialog(this, panel, "Scale degrees", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        if (java.util.Arrays.stream(boxes).noneMatch(JCheckBox::isSelected)) {
            feedback.setText("Select at least one scale degree.");
            return;
        }
        degreePool.clear();
        for (int i = 0; i < boxes.length; i++) if (boxes[i].isSelected()) degreePool.add(i);
        var diatonicPool = java.util.Arrays.stream(isMinorDegree() ? MINOR_SCALE : SCALE).boxed().toList();
        degreeKey.putClientProperty("custom", List.copyOf(degreePool).equals(diatonicPool) ? null : true);
        saveDegreeSettings();
        newQuestion();
    }

    private void playPrompt() {
        if (modes.getSelectedItem() == Mode.DEGREE)
            playAudio(question.audio().subList(5, 6));
        else playAudio(question.audio());
    }

    private void playAudio(List<Event> audio) {
        player.stop();
        if (!player.playPhrases(audio)) feedback.setText("MIDI playback is unavailable.");
    }

    private static boolean blackKey(int semitone) {
        return switch (semitone) { case 1, 3, 6, 8, 10 -> true; default -> false; };
    }

    private static JButton pianoKey(String text, int semitone) {
        boolean darkKey = blackKey(semitone);
        JButton key = new JButton(text) {
            @Override protected void paintComponent(java.awt.Graphics g) {
                boolean correct = Boolean.TRUE.equals(getClientProperty("correct"));
                g.setColor(correct ? new java.awt.Color(127, 212, 178)
                        : getModel().isRollover() && isEnabled() ? new java.awt.Color(169, 206, 230)
                        : darkKey ? new java.awt.Color(31, 39, 47) : new java.awt.Color(250, 251, 253));
                g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
                g.setColor(new java.awt.Color(79, 95, 106));
                g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
                g.setFont(getFont());
                g.setColor(darkKey && !correct && !(getModel().isRollover() && isEnabled())
                        ? java.awt.Color.WHITE : new java.awt.Color(31, 39, 47));
                g.drawString(getText(), (getWidth() - g.getFontMetrics().stringWidth(getText())) / 2, getHeight() - 16);
            }
        };
        key.putClientProperty("semitone", semitone);
        key.setBorderPainted(false);
        key.setRolloverEnabled(true);
        return key;
    }

    private void grade(int selected) {
        if (checked) return;
        checked = true;
        answerButtons.forEach(button -> button.setEnabled(false));
        JButton correct = answerButtons.get(question.correct());
        correct.putClientProperty("correct", true);
        correct.repaint();
        feedback.setText((selected == question.correct() ? "Correct. " : "Answer: ")
                + question.options().get(question.correct()));
        completeExercise();
        if (autoNext.isSelected()) advance.restart();
    }

    private static String goalKey() { return "ear.goal." + LocalDate.now(); }

    private int count(String key) {
        try {
            return Math.max(0, Integer.parseInt(log.values.getProperty(key, "0")));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    void refreshGoal() {
        goal.setText("Daily goal: " + count(goalKey()) + " / 10"
                + (unsaved ? " · Unsaved" : ""));
    }

    private void completeExercise() {
        String key = goalKey();
        log.values.setProperty(key, Integer.toString(count(key) + 1));
        unsaved = !log.save(this, false);
        refreshGoal();
    }

    static Question generate(Mode mode, Random random) {
        return switch (mode) {
            case INTERVAL -> {
                int correct = random.nextInt(12);
                int start = 52 + random.nextInt(17);
                yield new Question(List.of(new Event(600, start), new Event(800, start + correct + 1)),
                        INTERVALS, correct);
            }
            case DEGREE -> {
                int tonic = 55 + random.nextInt(12);
                int correct = random.nextInt(7);
                List<Event> audio = new ArrayList<>(cadence(tonic, 550));
                audio.add(new Event(250));
                audio.add(new Event(850, tonic + SCALE[correct]));
                yield new Question(audio, DEGREES, correct);
            }
            case DICTATION, RHYTHM, MELODY, PART_WRITING -> throw new IllegalArgumentException("This mode uses a staff editor");
        };
    }

    static List<Event> cadence(int tonic, int beatMillis) {
        return cadence(tonic, beatMillis, false);
    }

    static Question degreeQuestion(int tonic, boolean minor, List<Integer> pitches, Random random) {
        int correct = random.nextInt(pitches.size());
        List<Event> audio = new ArrayList<>(cadence(tonic, 550, minor));
        audio.add(new Event(250));
        audio.add(new Event(850, tonic + pitches.get(correct)));
        return new Question(List.copyOf(audio), pitches.stream().map(pitch -> CHROMATIC[pitch]).toList(), correct);
    }

    static List<Event> cadence(int tonic, int beatMillis, boolean minor) {
        return List.of(new Event(beatMillis, tonic, tonic + (minor ? 3 : 4), tonic + 7),
                new Event(beatMillis, tonic - 7, tonic + 5, tonic + (minor ? 8 : 9)),
                new Event(beatMillis, tonic - 5, tonic + 2, tonic + 11),
                new Event(beatMillis, tonic, tonic + (minor ? 3 : 4), tonic + 7));
    }
}
