package com.practicewithkoda;

// -------------------------------------------------------------------------
// MIDI IMPORTS
// javax.sound.midi is part of the JDK. It sends note numbers to the computer's
// built-in software synthesizer; it does not record microphone audio.
// -------------------------------------------------------------------------
import javax.sound.midi.MidiChannel;   // One channel that receives note on/off messages.
import javax.sound.midi.MidiSystem;    // Factory used to obtain the system synthesizer.
import javax.sound.midi.Synthesizer;   // The object that turns MIDI messages into sound.

// -------------------------------------------------------------------------
// MICROPHONE/AUDIO IMPORTS
// javax.sound.sampled handles raw recorded sound. The tuner reads microphone
// samples through these classes before doing its own pitch calculations.
// -------------------------------------------------------------------------
import javax.sound.sampled.AudioFormat;              // Describes sample rate, bit depth, and channels.
import javax.sound.sampled.AudioSystem;              // Finds microphones and other audio devices.
import javax.sound.sampled.DataLine;                 // Shared information about streaming audio lines.
import javax.sound.sampled.LineUnavailableException; // Thrown when the microphone cannot be opened.

// -------------------------------------------------------------------------
// SWING IMPORTS
// Swing is the JDK's desktop UI toolkit. Components beginning with J are
// visible controls or containers. SwingUtilities/UIManager support the toolkit.
// -------------------------------------------------------------------------
import javax.swing.Box;                    // Creates fixed or flexible spacing between controls.
import javax.swing.BoxLayout;              // Places components in a horizontal or vertical line.
import javax.swing.JButton;                // Clickable button.
import javax.swing.JCheckBox;              // On/off option.
import javax.swing.JComponent;              // Base class for custom-painted Swing controls.
import javax.swing.JFrame;                  // Top-level desktop window.
import javax.swing.JLabel;                  // Displays text.
import javax.swing.JOptionPane;             // Ready-made dialog boxes.
import javax.swing.JPanel;                  // General-purpose container for other controls.
import javax.swing.JScrollPane;             // Adds scrollbars around a large component.
import javax.swing.JSpinner;                // Numeric stepper input.
import javax.swing.JTextField;               // One-line text input.
import javax.swing.ScrollPaneConstants;     // Constants controlling which scrollbars appear.
import javax.swing.SpinnerNumberModel;      // Defines spinner minimum, maximum, and step.
import javax.swing.SwingConstants;          // Alignment constants such as CENTER.
import javax.swing.SwingUtilities;          // Utilities for Swing's UI thread.
import javax.swing.UIManager;               // Application-wide Swing appearance settings.
import javax.swing.WindowConstants;         // Standard window close behaviors.

// Borders are separate Swing objects that decorate component edges/padding.
import javax.swing.border.CompoundBorder; // Combines an outer and inner border.
import javax.swing.border.EmptyBorder;    // Invisible padding around a component.
import javax.swing.border.LineBorder;     // Visible one-color outline.

// -------------------------------------------------------------------------
// AWT IMPORTS
// AWT supplies Swing's lower-level colors, fonts, geometry, drawing tools, and
// layout managers. Swing components are built on top of AWT.
// -------------------------------------------------------------------------
import java.awt.BasicStroke;    // Controls line width and end-cap shape while drawing.
import java.awt.BorderLayout;   // Arranges NORTH, SOUTH, EAST, WEST, and CENTER regions.
import java.awt.CardLayout;     // Keeps several pages in one container and shows one at a time.
import java.awt.Color;          // RGB colors.
import java.awt.Component;      // Base type for visible AWT/Swing objects.
import java.awt.Dimension;      // Width/height pair.
import java.awt.FlowLayout;     // Places components left-to-right and wraps them.
import java.awt.Font;           // Font family, weight, and size.
import java.awt.Graphics;       // Basic drawing context passed into paintComponent.
import java.awt.Graphics2D;     // More capable drawing context with antialiasing/transforms.
import java.awt.GridLayout;     // Equal-sized rows and columns.
import java.awt.LayoutManager;  // Common interface implemented by all layout managers.
import java.awt.RenderingHints;// Quality settings such as antialiasing.

// Geometry helpers used to rotate and draw music noteheads.

// -------------------------------------------------------------------------
// JAVA COLLECTION/UTILITY IMPORTS
// These classes store groups of chords/settings and provide small utilities.
// -------------------------------------------------------------------------
import java.util.ArrayList; // Resizable ordered list.
import java.util.Arrays;    // Array helpers; used here to sort MIDI notes.
import java.util.List;
import java.util.Locale;    // Language-neutral uppercase conversion.
import java.util.Map;       // Key/value lookup table for key names and tonic pitches.
import java.util.Random;    // Base random-number interface used by the generator.
import java.util.concurrent.ThreadLocalRandom;

/**
 * Practice with Koda desktop application.
 *
 * <p>This project uses Swing, Java's built-in desktop UI toolkit. The whole
 * prototype currently lives in this file so it is easy to open and run while
 * the project is young. Each nested class owns one part of the application:</p>
 *
 * <ul>
 *   <li>{@link KodaFrame}: the window and navigation</li>
 *   <li>{@link HomePanel}: the home/dashboard screen</li>
 *   <li>{@link PracticeTimer}: practice-session timing</li>
 *   <li>{@link EarTrainingPanel}: harmonic dictation controls</li>
 *   <li>{@link ProgressionGenerator}: music-theory generation</li>
 *   <li>{@link StaffPanel}: drawing notation</li>
 *   <li>{@link MidiPlayer}: playing generated chords</li>
 *   <li>{@link TunerPanel}: tuner screen and controls</li>
 *   <li>{@link PitchDetector}: microphone pitch analysis</li>
 *   <li>{@link TunerGauge}: drawing the tuner needle</li>
 * </ul>
 */
public final class Main {
    // ---------------------------------------------------------------------
    // SHARED DESIGN COLORS
    // Change these values to restyle the whole application.
    // ---------------------------------------------------------------------
    private static final Color BG = new Color(244, 247, 246);
    private static final Color SURFACE = Color.WHITE;
    private static final Color INK = new Color(32, 37, 35);
    private static final Color MUTED = new Color(102, 112, 107);
    private static final Color LINE = new Color(215, 224, 220);
    private static final Color TEAL = new Color(18, 107, 101);
    private static final Color CORAL = new Color(214, 95, 63);
    private static final Color BLUE = new Color(51, 92, 157);

    public static void main(String[] args) {
        // Swing UI creation must happen on Swing's Event Dispatch Thread (EDT).
        // invokeLater schedules this code on that thread.
        SwingUtilities.invokeLater(() -> {
            try {
                if (!DesktopTheme.installLookAndFeel(false))
                    UIManager.setLookAndFeel("javax.swing.plaf.nimbus.NimbusLookAndFeel");
            } catch (ReflectiveOperationException | javax.swing.UnsupportedLookAndFeelException ignored) {
                // Use the installed look and feel if Nimbus is unavailable.
            }
            UIManager.put("defaultFont", new Font("Segoe UI", Font.PLAIN, 14));
            UIManager.put("control", BG);
            UIManager.put("nimbusFocus", TEAL);
            UIManager.put("nimbusSelectionBackground", TEAL);
            UIManager.put("text", INK);
            new KodaFrame().setVisible(true);
        });
    }

    // =====================================================================
    // APPLICATION WINDOW AND PAGE NAVIGATION
    // =====================================================================

    /** The top-level window containing the Home, Ear Training, and Tuner pages. */
    static final class KodaFrame extends JFrame {
        // Swing components implement Serializable. This ID would identify the
        // class version if Java ever saved the whole window to disk. We do not
        // currently serialize UI objects, but declaring it removes warnings.
        private static final long serialVersionUID = 1L;

        // CardLayout behaves like a stack of pages: only one card is visible.
        private final CardLayout cards = new CardLayout();
        // This panel physically holds every page managed by CardLayout.
        private final JPanel content = new JPanel(cards);
        // Keeping buttons as fields lets showCard() change their selected colors.
        private final JButton homeButton = navButton("Home");
        private final JButton earButton = navButton("Ear Training");
        private final JButton tunerButton = navButton("Tuner");
        private final JButton settingsButton = navButton("Settings");
        private final JButton memoButton = navButton("Memos");
        // A JLabel is enough for the status pill because users do not click it.
        private final JLabel statusPill = new JLabel("Koda ready");
        // One timer instance is shared by the header and home page.
        private final PracticeTimer practiceTimer = new PracticeTimer();
        private final PracticeLog log;
        private final RoutinePanel routine;
        private final TunerPanel tuner;
        private final JComponent history;
        private final HomePanel home;
        private final VoiceMemosPanel memos;
        private String visiblePage = "home";
        private final JPanel reminderBanner = new JPanel(new BorderLayout(8, 0));
        private final javax.swing.Timer progressClock = new javax.swing.Timer(15_000, e -> updateProgressClock());
        private java.time.LocalDate progressDate;
        private java.time.LocalDate lastReminder;
        private boolean reminderEnabled;
        private java.time.LocalTime reminderTime;
        private boolean demoChart;
        private boolean dailyChart;
        private boolean darkMode;
        private final EarTrainingSuite earTraining;
        private final PracticeMicrophone microphone = new PracticeMicrophone();
        private boolean finishing;
        private boolean closeAfterSave;
        private boolean recordingRequested;
        private boolean recordingActive;
        private PracticeLog.Session pendingSession;

        KodaFrame() {
            super("Practice with Koda");
            var icon = KodaPortrait.image(64);
            if (icon != null) setIconImage(icon);
            try {
                log = new PracticeLog(java.nio.file.Path.of(System.getProperty("user.home"),
                        ".practice-with-koda", "practice.properties"));
            } catch (java.io.IOException | IllegalArgumentException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Could not load practice data", JOptionPane.ERROR_MESSAGE);
                throw new IllegalStateException("Could not load practice data", ex);
            }
            tuner = new TunerPanel(this::openRoutine, microphone);
            memos = new VoiceMemosPanel(log, microphone,
                    () -> practiceTimer.running ? practiceTimer.sessionId : null);
            memos.addPropertyChangeListener("memoBusy", e -> updateMemoButton());
            demoChart = Boolean.parseBoolean(log.values.getProperty("ui.demoChart", "false"));
            darkMode = Boolean.parseBoolean(log.values.getProperty("ui.darkMode", "false"));
            dailyChart = Boolean.parseBoolean(log.values.getProperty("ui.dailyChart", "true"));
            history = log.chart(() -> demoChart, () -> dailyChart);
            reminderEnabled = Boolean.parseBoolean(log.values.getProperty("reminder.enabled", "false"));
            int reminderMinutes = log.setting("reminder.minutes", 18 * 60, 0, 1439);
            reminderTime = java.time.LocalTime.of(reminderMinutes / 60, reminderMinutes % 60);
            try { lastReminder = java.time.LocalDate.parse(log.values.getProperty("reminder.lastShown", "")); }
            catch (java.time.format.DateTimeParseException ignored) { }
            earTraining = new EarTrainingSuite(log);
            routine = new RoutinePanel(log, () -> showCard("home"), mode -> {
                showCard("ear");
                earTraining.openMode(mode);
            });
            setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
            addWindowListener(new java.awt.event.WindowAdapter() {
                @Override public void windowOpened(java.awt.event.WindowEvent event) {
                    updateProgressClock();
                    progressClock.start();
                }
                @Override public void windowClosed(java.awt.event.WindowEvent event) { progressClock.stop(); }
                @Override public void windowClosing(java.awt.event.WindowEvent event) {
                    memos.finishForExit(() -> {
                        if (!practiceTimer.running) System.exit(0);
                        closeAfterSave = true;
                        endPractice();
                    });
                }
            });
            setMinimumSize(new Dimension(1050, 640)); // Prevent unusably small layouts.
            setSize(1200, 720);                       // Initial window size.
            setLocationRelativeTo(null);              // Center the window on the monitor.
            getContentPane().setBackground(BG);
            setLayout(new BorderLayout());

            // BorderLayout.NORTH is the header. CENTER receives all remaining room.
            add(buildHeader(), BorderLayout.NORTH);
            content.setBackground(BG);
            content.setBorder(new EmptyBorder(0, 18, 18, 18));

            // The strings are CardLayout IDs. showCard() uses the same IDs later.
            home = new HomePanel(this, practiceTimer);
            content.add(home, "home");
            content.add(earTraining, "ear");
            content.add(tuner, "tuner");
            content.add(new MetronomePanel(() -> showCard("home"), () -> {
                showCard("pomodoro");
                if (routine.isRunning()) routine.skipCurrent();
                else if (practiceTimer.running) routine.startRoutine();
            }, log), "metronome");
            content.add(routine, "pomodoro");
            content.add(memos, "memos");
            content.add(buildSettings(), "settings");
            add(content, BorderLayout.CENTER);
            buildReminderBanner();
            add(reminderBanner, BorderLayout.SOUTH);
            DesktopTheme.apply(getContentPane(), darkMode);
            showCard("home");
        }

        private void buildReminderBanner() {
            reminderBanner.setBackground(SURFACE);
            reminderBanner.setBorder(new EmptyBorder(4, 18, 6, 18));
            JLabel message = new JLabel("Koda: Ready for your daily practice?", KodaPortrait.timer(32).getIcon(),
                    SwingConstants.LEFT);
            reminderBanner.add(message, BorderLayout.CENTER);
            JButton dismiss = button("Dismiss");
            dismiss.addActionListener(e -> reminderBanner.setVisible(false));
            reminderBanner.add(dismiss, BorderLayout.EAST);
            reminderBanner.setVisible(false);
        }

        private void updateProgressClock() {
            var now = java.time.LocalDateTime.now();
            var date = now.toLocalDate();
            if (!date.equals(progressDate)) {
                progressDate = date;
                reminderBanner.setVisible(false);
                home.refreshSessions();
                history.repaint();
            }
            if (!isShowing() || !reminderEnabled || practiceTimer.running) {
                reminderBanner.setVisible(false);
                return;
            }
            var summary = PracticeProgress.summarize(log.sessions(), date);
            if (summary.practicedToday()) reminderBanner.setVisible(false);
            if (PracticeProgress.reminderDue(now, reminderTime, lastReminder, true, false, summary)) {
                lastReminder = date;
                log.values.setProperty("reminder.lastShown", date.toString());
                log.save(this, false);
                reminderBanner.setVisible(true);
            }
        }

        /** Construct the title, navigation buttons, and live-session badge. */
        private JPanel buildHeader() {
            // Horizontal/vertical gaps passed to BorderLayout separate regions.
            JPanel header = new JPanel(new BorderLayout(20, 0));
            // false means let the frame's background show through this panel.
            header.setOpaque(false);
            // EmptyBorder acts as padding: top, left, bottom, right.
            header.setBorder(new EmptyBorder(6, 14, 6, 14));

            JLabel name = label("Practice with Koda", 25, Font.BOLD, INK);
            JPanel brand = new JPanel(new BorderLayout(8, 0));
            brand.setOpaque(false);
            brand.add(KodaPortrait.label(42), BorderLayout.WEST);
            brand.add(name, BorderLayout.CENTER);

            JPanel nav = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
            nav.setOpaque(false);
            nav.add(homeButton);
            nav.add(earButton);
            nav.add(tunerButton);
            JButton routineLink = headerButton(accentButton("Routine", new Color(166, 70, 40)));
            routineLink.addActionListener(e -> showCard("pomodoro"));
            nav.add(routineLink);
            memoButton.addActionListener(e -> showCard("memos"));
            nav.add(memoButton);
            settingsButton.addActionListener(e -> showCard("settings"));
            nav.add(settingsButton);
            for (Component child : nav.getComponents()) {
                if (child instanceof JButton button) {
                    button.setBorder(new EmptyBorder(12, 7, 12, 7));
                    button.setFont(button.getFont().deriveFont(Font.BOLD, 14f));
                }
            }
            // addActionListener receives code to execute after a click. The
            // variable e is the ActionEvent; we do not need its details here.
            homeButton.addActionListener(e -> showCard("home"));
            earButton.addActionListener(e -> showCard("ear"));
            tunerButton.addActionListener(e -> showCard("tuner"));
            JPanel headerRow = new JPanel(new BorderLayout(8, 0));
            headerRow.setOpaque(false);
            headerRow.add(brand, BorderLayout.WEST);
            JPanel centeredNav = new JPanel(new java.awt.GridBagLayout());
            centeredNav.setOpaque(false);
            centeredNav.add(nav, new java.awt.GridBagConstraints(0, 0, 1, 1, 1, 1,
                    java.awt.GridBagConstraints.WEST, java.awt.GridBagConstraints.NONE,
                    new java.awt.Insets(0, 0, 0, 0), 0, 0));
            headerRow.add(centeredNav, BorderLayout.CENTER);
            header.add(headerRow, BorderLayout.CENTER);

            // JLabel backgrounds are invisible unless opaque is true.
            statusPill.setOpaque(true);
            statusPill.setBackground(SURFACE);
            statusPill.setForeground(BLUE);
            statusPill.setFont(statusPill.getFont().deriveFont(Font.BOLD, 14f));
            statusPill.setBorder(new CompoundBorder(new LineBorder(LINE), new EmptyBorder(9, 8, 9, 8)));
            JButton sessionHistory = navButton("Session History");
            sessionHistory.addActionListener(e -> SessionReview.showHistory(this, log, demoChart));
            JPanel trailing = new JPanel(new FlowLayout(FlowLayout.RIGHT, 7, 0));
            trailing.setOpaque(false);
            trailing.add(sessionHistory);
            trailing.add(statusPill);
            headerRow.add(trailing, BorderLayout.EAST);
            JPanel sessionControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
            sessionControls.setOpaque(false);
            JLabel recordingStatus = new JLabel();
            recordingStatus.setVisible(false);
            JTextField piece = new JTextField(16);
            JLabel currentPiece = new JLabel("Current piece: Unassigned");
            currentPiece.putClientProperty("html.disable", true);
            currentPiece.setLabelFor(piece);
            piece.getAccessibleContext().setAccessibleName("Next piece name");
            JButton switchPiece = button("Switch Piece");
            Runnable switchAction = () -> {
                practiceTimer.switchPiece(piece.getText());
                piece.setText("");
            };
            switchPiece.addActionListener(e -> switchAction.run());
            piece.addActionListener(e -> switchAction.run());
            JButton endSession = button("End Practice");
            endSession.addActionListener(e -> endPractice());
            sessionControls.add(recordingStatus);
            sessionControls.add(currentPiece);
            sessionControls.add(piece);
            sessionControls.add(switchPiece);
            sessionControls.add(endSession);
            JButton routineClock = accentButton("Routine  00:00", TEAL);
            routineClock.addActionListener(e -> showCard("pomodoro"));
            sessionControls.add(routineClock);
            routine.bindHeader(routineClock);
            header.add(sessionControls, BorderLayout.SOUTH);
            // The ternary expression chooses one of two strings:
            // condition ? textWhenTrue : textWhenFalse.
            practiceTimer.addListener((text, running) -> {
                statusPill.setText(running ? (practiceTimer.paused ? "Paused " : "Live ") + text : "Koda ready");
                recordingStatus.setText(practiceTimer.paused ? "Recording paused" : "Recording");
                recordingStatus.setVisible(running && recordingActive);
                String pieceName = practiceTimer.currentPiece;
                currentPiece.setText("Current piece: " + (pieceName.length() > 28
                        ? pieceName.substring(0, 27) + "…" : pieceName));
                currentPiece.setToolTipText(practiceTimer.currentPiece);
                currentPiece.setVisible(running);
                piece.setVisible(running);
                switchPiece.setVisible(running);
                switchPiece.setEnabled(!finishing && pendingSession == null);
                piece.setEnabled(!finishing && pendingSession == null);
                endSession.setVisible(running);
                if (!running) piece.setText("");
            });
            return header;
        }

        void showCard(String name) {
            visiblePage = name;
            if (!name.equals("memos")) memos.stopPlayback();
            if (name.equals("ear")) earTraining.refreshGoal();
            else earTraining.stopAudio();
            if (!name.equals("tuner")) tuner.stopListening();
            // Switch the visible page and then update the selected nav button.
            cards.show(content, name);
            if (name.equals("home")) home.refreshSessions();
            if (name.equals("tuner")) tuner.startListening();
            // String.equals compares text values. Using == would compare object
            // identity and is a common beginner Java bug.
            homeButton.setBackground(name.equals("home") ? TEAL : SURFACE);
            earButton.setBackground(name.equals("ear") ? TEAL : SURFACE);
            tunerButton.setBackground(name.equals("tuner") ? TEAL : SURFACE);
            settingsButton.setBackground(name.equals("settings") ? TEAL : SURFACE);
            homeButton.setForeground(name.equals("home") ? Color.WHITE : DesktopTheme.ink(INK));
            earButton.setForeground(name.equals("ear") ? Color.WHITE : DesktopTheme.ink(INK));
            tunerButton.setForeground(name.equals("tuner") ? Color.WHITE : DesktopTheme.ink(INK));
            settingsButton.setForeground(name.equals("settings") ? Color.WHITE : DesktopTheme.ink(INK));
            updateMemoButton();
        }

        private void updateMemoButton() {
            boolean busy = memos.busy();
            boolean selected = visiblePage.equals("memos");
            memoButton.setBackground(busy ? new Color(166, 70, 40) : selected ? TEAL : SURFACE);
            memoButton.setForeground(busy || selected ? Color.WHITE : DesktopTheme.ink(INK));
            memoButton.setToolTipText(busy ? "Voice memo capture is active" : "Voice Memos");
            memoButton.getAccessibleContext().setAccessibleName(busy ? "Voice Memos: capture active" : "Voice Memos");
        }

        private JPanel buildSettings() {
            JPanel page = new JPanel(new BorderLayout());
            page.setOpaque(false);
            JPanel panel = surface(new BorderLayout(0, 10));
            panel.setBorder(new EmptyBorder(12, 16, 14, 16));
            panel.add(label("Settings", 23, Font.BOLD, INK), BorderLayout.NORTH);
            JPanel options = new JPanel(new GridLayout(0, 1, 0, 8));
            options.setOpaque(false);
            JCheckBox theme = new JCheckBox("Dark mode", darkMode);
            JCheckBox demo = new JCheckBox("Show demo practice graph and sessions", demoChart);
            theme.addActionListener(e -> {
                if (savePreference("ui.darkMode", theme.isSelected())) {
                    darkMode = theme.isSelected();
                    DesktopTheme.apply(getContentPane(), darkMode);
                    home.refreshProgress();
                } else theme.setSelected(darkMode);
            });
            demo.addActionListener(e -> {
                if (savePreference("ui.demoChart", demo.isSelected())) {
                    demoChart = demo.isSelected();
                    history.repaint();
                    home.refreshSessions();
                } else demo.setSelected(demoChart);
            });
            options.add(theme);
            options.add(demo);
            JCheckBox reminder = new JCheckBox("Practice Reminder", reminderEnabled);
            JSpinner reminderClock = new JSpinner(new javax.swing.SpinnerDateModel(reminderDate(reminderTime),
                    null, null, java.util.Calendar.MINUTE));
            var timeEditor = new JSpinner.DateEditor(reminderClock, "h:mm a");
            timeEditor.getFormat().setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
            reminderClock.setEditor(timeEditor);
            timeEditor.getTextField().setValue(reminderClock.getValue());
            reminder.addActionListener(e -> {
                if (savePreference("reminder.enabled", reminder.isSelected())) {
                    reminderEnabled = reminder.isSelected();
                    updateProgressClock();
                } else reminder.setSelected(reminderEnabled);
            });
            reminderClock.addChangeListener(e -> {
                var time = ((java.util.Date) reminderClock.getValue()).toInstant()
                        .atOffset(java.time.ZoneOffset.UTC).toLocalTime().withSecond(0).withNano(0);
                if (time.equals(reminderTime)) return;
                log.values.setProperty("reminder.minutes", Integer.toString(time.getHour() * 60 + time.getMinute()));
                if (log.save(this)) {
                    reminderTime = time;
                    updateProgressClock();
                } else {
                    log.values.setProperty("reminder.minutes", Integer.toString(reminderTime.getHour() * 60 + reminderTime.getMinute()));
                    reminderClock.setValue(reminderDate(reminderTime));
                }
            });
            var reminderRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            reminderRow.setOpaque(false);
            reminderClock.getAccessibleContext().setAccessibleName("Practice reminder time");
            reminderRow.add(reminder);
            reminderRow.add(reminderClock);
            options.add(reminderRow);
            panel.add(options, BorderLayout.CENTER);
            page.add(panel, BorderLayout.NORTH);
            return page;
        }

        private static java.util.Date reminderDate(java.time.LocalTime time) {
            return java.util.Date.from(time.atDate(java.time.LocalDate.of(2000, 1, 1))
                    .toInstant(java.time.ZoneOffset.UTC));
        }

        private boolean savePreference(String key, boolean value) {
            String previous = log.values.getProperty(key);
            log.values.setProperty(key, Boolean.toString(value));
            if (log.save(this)) return true;
            if (previous == null) log.values.remove(key); else log.values.setProperty(key, previous);
            return false;
        }

        private void addPracticeTime() {
            JTextField date = new JTextField(java.time.LocalDate.now().toString(), 12);
            JSpinner minutes = new JSpinner(new SpinnerNumberModel(30, 1, 1440, 1));
            JTextField piece = new JTextField(18);
            JTextField reflection = new JTextField(18);
            JPanel form = new JPanel(new GridLayout(0, 2, 8, 5));
            String[] labels = {"Date (YYYY-MM-DD)", "Minutes practiced", "Piece (optional)", "Reflection (optional)"};
            JComponent[] inputs = {date, minutes, piece, reflection};
            for (int i = 0; i < inputs.length; i++) {
                JLabel label = new JLabel(labels[i]);
                label.setLabelFor(inputs[i]);
                form.add(label);
                form.add(inputs[i]);
            }
            var id = java.util.UUID.randomUUID();
            while (JOptionPane.showConfirmDialog(this, form, "Log Practice", JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
                java.time.LocalDate day;
                try {
                    minutes.commitEdit();
                    day = java.time.LocalDate.parse(date.getText().strip());
                    if (day.isAfter(java.time.LocalDate.now())) throw new java.time.DateTimeException("Future date");
                } catch (java.time.DateTimeException | java.text.ParseException ex) {
                    JOptionPane.showMessageDialog(this, "Enter a valid date up to today and 1–1440 minutes.");
                    continue;
                }
                long millis = ((Number) minutes.getValue()).longValue() * 60_000;
                String name = piece.getText().strip();
                var endedAt = day.equals(java.time.LocalDate.now()) ? java.time.Instant.now()
                        : day.atTime(12, 0).atZone(java.time.ZoneId.systemDefault()).toInstant();
                var session = new PracticeLog.Session(id, endedAt, millis,
                        Map.of(name.isEmpty() ? "Unassigned" : name, millis), reflection.getText().strip());
                if (log.saveSession(this, session)) {
                    history.repaint();
                    home.refreshSessions();
                    updateProgressClock();
                    SessionReview.show(this, log, session);
                    return;
                }
            }
        }

        private void startPractice(boolean openTuner, boolean recordAudio) {
            reminderBanner.setVisible(false);
            practiceTimer.start();
            recordingRequested = recordAudio;
            if (recordAudio) {
                microphone.startRecording(log.recordingPath(practiceTimer.sessionId), () -> {
                    recordingActive = true;
                    practiceTimer.publish();
                }, this::recordingFailed);
            }
            tuner.continueToRoutine.setVisible(openTuner);
            if (openTuner) showCard("tuner");
            else openRoutine();
        }

        private void openRoutine() {
            tuner.continueToRoutine.setVisible(false);
            showCard("pomodoro");
            routine.startRoutine();
        }

        private void endPractice() {
            if (!practiceTimer.running || finishing) return;
            if (pendingSession != null) {
                saveCompletedPractice();
                return;
            }
            if (!practiceTimer.paused) practiceTimer.togglePause();
            var session = practiceTimer.snapshot();
            finishing = true;
            practiceTimer.publish();
            if (recordingRequested) microphone.finish(saved -> {
                recordingActive = false;
                practiceTimer.publish();
                pendingSession = new PracticeLog.Session(session.id(), session.endedAt(), session.activeMillis(),
                        session.pieces(), session.reflection(), saved ? session.id() + ".wav" : null);
                saveCompletedPractice();
            }, this::recordingFailed);
            else {
                pendingSession = session;
                saveCompletedPractice();
            }
        }

        private void recordingFailed(String message) {
            recordingActive = false;
            practiceTimer.publish();
            JOptionPane.showMessageDialog(this, message, "Practice recording", JOptionPane.WARNING_MESSAGE);
        }

        private void togglePracticePause() {
            if (finishing || pendingSession != null) return;
            practiceTimer.togglePause();
            if (recordingRequested) microphone.setPaused(practiceTimer.paused);
        }

        private void saveCompletedPractice() {
            finishing = true;
            var session = pendingSession;
            if (!log.saveSession(this, session)) {
                finishing = false;
                closeAfterSave = false;
                practiceTimer.publish();
                return;
            }
            pendingSession = null;
            finishing = false;
            recordingRequested = false;
            practiceTimer.end();
            tuner.continueToRoutine.setVisible(false);
            routine.stop("Practice ended");
            history.repaint();
            home.refreshSessions();
            updateProgressClock();
            if (closeAfterSave) System.exit(0);
            SessionReview.show(this, log, session);
        }
    }

    // =====================================================================
    // HOME DASHBOARD
    // =====================================================================

    /** Builds the dashboard and connects its controls to the shared timer. */
    static final class HomePanel extends JPanel {
        private static final long serialVersionUID = 1L;
        private final KodaFrame frame;
        private final javax.swing.DefaultListModel<SessionReview.Entry> recent = new javax.swing.DefaultListModel<>();
        private final javax.swing.JList<SessionReview.Entry> recentList = new javax.swing.JList<>(recent);
        private final JButton openRecent = button("Open Session");
        private final JLabel emptyHistory = new JLabel("No completed sessions yet.", SwingConstants.CENTER);
        private final JPanel recentBody = new JPanel(new CardLayout());
        private final JLabel streak = new JLabel();
        private final java.util.EnumMap<PracticeProgress.Badge, JLabel> badges =
                new java.util.EnumMap<>(PracticeProgress.Badge.class);

        HomePanel(KodaFrame frame, PracticeTimer timer) {
            // Calling super(...) selects this JPanel's layout manager.
            super(new BorderLayout(12, 12));
            this.frame = frame;
            setOpaque(false);

            JPanel hero = surface(new BorderLayout(8, 10));
            hero.setBorder(new CompoundBorder(new LineBorder(LINE), new EmptyBorder(12, 14, 12, 14)));

            JPanel copy = new JPanel();
            copy.setOpaque(false);
            copy.setLayout(new BorderLayout(0, 7));
            JLabel headline = new JLabel("Practice Session", SwingConstants.CENTER);
            headline.setFont(headline.getFont().deriveFont(Font.BOLD, 26f));
            copy.add(headline, BorderLayout.NORTH);
            JPanel actions = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
            actions.setOpaque(false);
            JButton start = largeButton(accentButton("Start Practice", CORAL));
            JButton manual = navButton("Log Practice");
            manual.addActionListener(e -> frame.addPracticeTime());
            // These lambdas connect visible buttons to application behavior.
            JCheckBox tuneFirst = new JCheckBox("Open tuner first",
                    Boolean.parseBoolean(frame.log.values.getProperty("tuner.first", "true")));
            tuneFirst.setOpaque(false);
            tuneFirst.addActionListener(e -> {
                frame.log.values.setProperty("tuner.first", Boolean.toString(tuneFirst.isSelected()));
                frame.log.save(frame);
            });
            JCheckBox recordAudio = new JCheckBox("Record audio");
            recordAudio.setOpaque(false);
            start.addActionListener(e -> frame.startPractice(tuneFirst.isSelected(), recordAudio.isSelected()));
            actions.add(start);
            actions.add(manual);
            copy.add(actions, BorderLayout.CENTER);
            JPanel sessionOptions = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
            sessionOptions.setOpaque(false);
            sessionOptions.add(tuneFirst);
            sessionOptions.add(recordAudio);
            copy.add(sessionOptions, BorderLayout.SOUTH);
            hero.add(copy, BorderLayout.NORTH);

            JPanel session = new JPanel();
            session.setOpaque(false);
            session.setLayout(new BoxLayout(session, BoxLayout.Y_AXIS));
            JComponent koda = KodaPortrait.fittedHome(210);
            JLabel sessionStatus = label("Ready to begin", 15, Font.BOLD, MUTED);
            sessionStatus.setAlignmentX(Component.CENTER_ALIGNMENT);
            JLabel clock = label("00:00", 35, Font.BOLD, INK);
            clock.setAlignmentX(Component.CENTER_ALIGNMENT);
            JPanel controls = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
            controls.setOpaque(false);
            controls.setVisible(false);
            JButton pause = button("Pause");
            JButton end = button("End");
            pause.setEnabled(false);
            end.setEnabled(false);
            pause.addActionListener(e -> frame.togglePracticePause());
            end.addActionListener(e -> frame.endPractice());
            controls.add(pause);
            controls.add(end);
            session.add(sessionStatus);
            session.add(clock);
            session.add(Box.createVerticalStrut(5));
            session.add(controls);
            JPanel live = new JPanel(new BorderLayout(8, 0));
            live.setOpaque(false);
            live.add(session, BorderLayout.CENTER);
            live.add(koda, BorderLayout.EAST);
            hero.add(live, BorderLayout.CENTER);

            JPanel practiceTools = new JPanel(new GridLayout(2, 2, 6, 6));
            practiceTools.setOpaque(false);
            JButton ear = navButton("Ear Training");
            JButton tune = navButton("Tuner");
            JButton metronome = navButton("Metronome");
            JButton pomodoro = navButton("Pomodoro");
            ear.addActionListener(e -> frame.showCard("ear"));
            tune.addActionListener(e -> frame.showCard("tuner"));
            metronome.addActionListener(e -> frame.showCard("metronome"));
            pomodoro.addActionListener(e -> frame.showCard("pomodoro"));
            practiceTools.add(ear);
            practiceTools.add(tune);
            practiceTools.add(metronome);
            practiceTools.add(pomodoro);
            hero.add(practiceTools, BorderLayout.SOUTH);

            JPanel trend = surface(new BorderLayout());
            ChoiceButton<String> range = new ChoiceButton<>(new String[]{"7 days", "10 weeks"});
            range.select(frame.dailyChart ? 0 : 1);
            range.addActionListener(e -> {
                frame.dailyChart = range.getSelectedIndex() == 0;
                frame.log.remember(frame, "ui.dailyChart", frame.dailyChart);
                frame.history.repaint();
            });
            JPanel chartControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 5));
            chartControls.setOpaque(false);
            chartControls.add(range);
            trend.add(chartControls, BorderLayout.NORTH);
            trend.add(frame.history, BorderLayout.CENTER);
            JPanel dashboard = new JPanel(new BorderLayout(12, 0));
            dashboard.setOpaque(false);
            dashboard.add(hero, BorderLayout.WEST);
            dashboard.add(trend, BorderLayout.CENTER);
            add(dashboard, BorderLayout.CENTER);
            JPanel lower = new JPanel(new BorderLayout(0, 8));
            lower.setOpaque(false);
            lower.add(buildProgress(), BorderLayout.NORTH);
            lower.add(buildRecentSessions(), BorderLayout.CENTER);
            add(lower, BorderLayout.SOUTH);

            // Register one observer for all timer-dependent controls on Home.
            timer.addListener((text, running) -> {
                clock.setText(text);
                sessionStatus.setText(running ? (timer.paused ? "Practice paused" : "Koda is tracking") : "Ready to begin");
                controls.setVisible(running);
                pause.setEnabled(running && !frame.finishing && frame.pendingSession == null);
                end.setEnabled(running);
                pause.setText(timer.paused ? "Resume" : "Pause");
                start.setEnabled(!running);
                recordAudio.setEnabled(!running);
            });
        }

        private JPanel buildProgress() {
            JPanel section = surface(new BorderLayout(12, 5));
            section.setBorder(new CompoundBorder(new LineBorder(LINE), new EmptyBorder(7, 14, 7, 14)));
            section.add(label("Practice Progress", 17, Font.BOLD, INK), BorderLayout.WEST);
            streak.setFont(streak.getFont().deriveFont(Font.BOLD, 14f));
            section.add(streak, BorderLayout.CENTER);
            JPanel milestones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
            milestones.setOpaque(false);
            for (var badge : PracticeProgress.Badge.values()) {
                var badgeLabel = new JLabel(badge.label);
                badges.put(badge, badgeLabel);
                milestones.add(badgeLabel);
            }
            section.add(milestones, BorderLayout.EAST);
            return section;
        }

        void refreshProgress() {
            var summary = PracticeProgress.summarize(frame.log.sessions(), java.time.LocalDate.now());
            streak.setText("Current: " + summary.current() + " d  |  Best: " + summary.longest() + " d");
            badges.forEach((badge, badgeLabel) -> {
                boolean earned = badge.earned(summary);
                badgeLabel.setFont(badgeLabel.getFont().deriveFont(earned ? Font.BOLD : Font.PLAIN));
                badgeLabel.setForeground(earned ? (DesktopTheme.isDark() ? new Color(131, 224, 205) : TEAL)
                        : (DesktopTheme.isDark() ? new Color(162, 177, 175) : MUTED));
                badgeLabel.setToolTipText(badge.label + (earned ? " (earned)" : " (not earned yet)"));
                badgeLabel.getAccessibleContext().setAccessibleName(badgeLabel.getToolTipText());
            });
        }

        private JComponent buildRecentSessions() {
            JPanel section = surface(new BorderLayout(0, 6));
            section.setBorder(new CompoundBorder(new LineBorder(LINE), new EmptyBorder(8, 14, 9, 14)));
            JPanel header = new JPanel(new BorderLayout());
            header.setOpaque(false);
            header.add(label("Recent Sessions", 19, Font.BOLD, INK), BorderLayout.WEST);
            JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            actions.setOpaque(false);
            JButton all = button("View History");
            all.addActionListener(e -> SessionReview.showHistory(frame, frame.log, frame.demoChart));
            openRecent.addActionListener(e -> showSelectedSession());
            actions.add(openRecent);
            actions.add(all);
            header.add(actions, BorderLayout.EAST);
            section.add(header, BorderLayout.NORTH);
            recentList.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
            recentList.setFixedCellHeight(27);
            recentList.setVisibleRowCount(3);
            recentList.addListSelectionListener(e -> openRecent.setEnabled(recentList.getSelectedValue() != null));
            recentList.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                    int row = recentList.locationToIndex(e.getPoint());
                    if (e.getClickCount() == 2 && row >= 0 && recentList.getCellBounds(row, row).contains(e.getPoint()))
                        showSelectedSession();
                }
            });
            recentList.getInputMap().put(javax.swing.KeyStroke.getKeyStroke("ENTER"), "open-session");
            recentList.getActionMap().put("open-session", new javax.swing.AbstractAction() {
                @Override public void actionPerformed(java.awt.event.ActionEvent e) { showSelectedSession(); }
            });
            JScrollPane listPane = new JScrollPane(recentList);
            listPane.setBorder(null);
            recentBody.add(listPane, "list");
            recentBody.add(emptyHistory, "empty");
            section.add(recentBody, BorderLayout.CENTER);
            return section;
        }

        void refreshSessions() {
            refreshProgress();
            recent.clear();
            SessionReview.entries(frame.log, frame.demoChart, java.time.LocalDate.now()).stream()
                    .limit(3).forEach(recent::addElement);
            boolean hasSessions = !recent.isEmpty();
            ((CardLayout) recentBody.getLayout()).show(recentBody, hasSessions ? "list" : "empty");
            if (hasSessions) recentList.setSelectedIndex(0);
            openRecent.setEnabled(hasSessions);
        }

        private void showSelectedSession() {
            var entry = recentList.getSelectedValue();
            if (entry != null) SessionReview.show(frame, frame.log, entry);
        }
    }

    // =====================================================================
    // PRACTICE SESSION TIMER
    // =====================================================================

    /**
     * Tracks one practice session.
     *
     * <p>Elapsed times come from a monotonic clock. A small Swing Timer asks us to refresh the
     * labels four times per second.</p>
     */
    static final class PracticeTimer {
        // javax.swing.Timer runs its callback on Swing's EDT. It is different
        // from java.util.Timer, which runs callbacks on its own background thread.
        private final javax.swing.Timer pulse;
        // Several labels may observe the same timer, so listeners are a List.
        private final List<TimerListener> listeners = new ArrayList<>();
        // Monotonic start time for the current running stretch.
        private long startedAt;
        // Milliseconds already completed before the most recent pause/resume.
        private long accumulated;
        private boolean running;
        private boolean paused;
        private final java.util.Map<String, Long> pieceMillis = new java.util.LinkedHashMap<>();
        private String currentPiece = "Unassigned";
        private long pieceStartedAtElapsed;
        private java.util.UUID sessionId;
        private final java.util.function.LongSupplier clock;

        void switchPiece(String name) {
            if (!running) return;
            long elapsed = elapsed();
            recordPiece(elapsed);
            String label = name.strip();
            if (label.isEmpty()) label = "Unassigned";
            for (String existing : pieceMillis.keySet()) {
                if (existing.equalsIgnoreCase(label)) {
                    label = existing;
                    break;
                }
            }
            currentPiece = label;
            publish();
        }

        private void recordPiece(long elapsed) {
            long segment = elapsed - pieceStartedAtElapsed;
            if (segment > 0) pieceMillis.merge(currentPiece, segment, Long::sum);
            pieceStartedAtElapsed = elapsed;
        }

        PracticeLog.Session snapshot() {
            long total = elapsed();
            recordPiece(total);
            return new PracticeLog.Session(sessionId, java.time.Instant.now(), total, pieceMillis, "");
        }

        PracticeTimer() {
            this(() -> java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime()));
        }

        PracticeTimer(java.util.function.LongSupplier clock) {
            this.clock = clock;
            // 250 ms = four visual updates per second. The displayed seconds
            // remain accurate because elapsed() uses the system clock.
            pulse = new javax.swing.Timer(250, e -> publish());
        }

        void addListener(TimerListener listener) {
            listeners.add(listener);
            // Immediately provide current state instead of waiting 250 ms.
            publish();
        }

        /** Start a new session, or resume a session after it was paused. */
        void start() {
            // A second click while already running should not reset the session.
            if (running && !paused) return;
            if (!running) sessionId = java.util.UUID.randomUUID();
            running = true;
            paused = false;
            startedAt = nowMillis();
            pulse.start();
            publish();
        }
        void togglePause() {
            if (!running) return;
            if (paused) {
                // Resuming begins a fresh timed stretch; accumulated stays saved.
                paused = false;
                startedAt = nowMillis();
            } else {
                // Save the stretch that just ended before entering paused state.
                accumulated += nowMillis() - startedAt;
                paused = true;
            }
            publish();
        }
        void end() {
            // KodaFrame saves the elapsed time before clearing this session.
            running = false;
            paused = false;
            accumulated = 0;
            currentPiece = "Unassigned";
            pieceStartedAtElapsed = 0;
            pieceMillis.clear();
            pulse.stop();
            publish();
        }
        /** Total elapsed session time, including time saved before a pause. */
        private long elapsed() {
            long currentStretch = running && !paused ? nowMillis() - startedAt : 0;
            return accumulated + currentStretch;
        }

        private long nowMillis() {
            return clock.getAsLong();
        }

        /** Convert the timer state into display text and notify every screen. */
        private void publish() {
            long seconds = elapsed() / 1000;
            String text = "%02d:%02d".formatted(seconds / 60, seconds % 60);
            listeners.forEach(listener -> listener.changed(text, running));
        }
    }

    /** A callback used by labels that want to react to timer updates. */
    interface TimerListener { void changed(String text, boolean running); }

    // =====================================================================
    // HARMONIC DICTATION SCREEN
    // =====================================================================

    /** Owns the dictation toolbar, settings, staff, answer boxes, and playback. */
    static final class EarTrainingPanel extends JPanel {
        private static final long serialVersionUID = 1L;

        // These are fields rather than constructor-local variables because
        // generate(), showSettings(), and button listeners all need them later.
        private final StaffPanel staff = new StaffPanel();
        private final JPanel answers = new JPanel();
        private final List<JButton> choices = new ArrayList<>();
        private final List<JLabel> marks = new ArrayList<>();
        private final JLabel feedback = new JLabel(" ");
        private final JButton reveal = button("Show Solution");
        private final JSpinner tempo = new JSpinner(new SpinnerNumberModel(72, 30, 240, 1));

        // JComboBox<String> means this drop-down is allowed to contain Strings.
        // Java generics (<String>) help the compiler catch incorrect value types.
        private final javax.swing.JComboBox<String> key = new javax.swing.JComboBox<>(ProgressionGenerator.KEYS);
        private final ChoiceButton<String> sound = new ChoiceButton<>(new String[]{"Piano", "Electric Piano", "String Ensemble"});

        // SpinnerNumberModel(initial value, minimum, maximum, step size).
        private final JSpinner measures = new JSpinner(new SpinnerNumberModel(4, 2, 8, 1));
        private final JCheckBox inversions = new JCheckBox("Inversions", true);
        private final JCheckBox sevenths = new JCheckBox("Seventh chords");
        private final JCheckBox applied = new JCheckBox("Applied chords");
        private final JCheckBox mixture = new JCheckBox("Modal mixture");
        // List.of() creates an empty immutable list until generate() replaces it.
        private List<Chord> progression = List.of();
        private final MidiPlayer player = new MidiPlayer();

        private final Runnable completeExercise;
        private boolean goalResolved;

        EarTrainingPanel(Runnable completeExercise, PracticeLog log) {
            super(new BorderLayout(0, 3));
            setOpaque(false);
            this.completeExercise = completeExercise;

            // NORTH holds commands. CENTER holds the scrollable score.
            JPanel toolbar = surface(new FlowLayout(FlowLayout.LEFT, 7, 3));
            JButton generate = accentButton("New Progression", TEAL);
            JButton play = button("Play Cadence");
            JButton dictation = button("Play Dictation");
            JButton settings = button("Settings");
            JButton check = accentButton("Check Answers", TEAL);
            toolbar.add(generate);
            toolbar.add(play);
            toolbar.add(dictation);
            toolbar.add(reveal);
            toolbar.add(settings);
            JLabel bpm = new JLabel("BPM");
            bpm.setLabelFor(tempo);
            toolbar.add(bpm);
            toolbar.add(tempo);
            toolbar.add(check);
            ChoiceButton<String> bassAccidental = new ChoiceButton<>(new String[]{"Key signature", "Natural", "Sharp", "Flat"});
            bassAccidental.setToolTipText("Accidental for the next bass note");
            bassAccidental.addActionListener(e -> staff.bassAlteration = switch (bassAccidental.getSelectedIndex()) {
                case 1 -> 0;
                case 2 -> 1;
                case 3 -> -1;
                default -> 2;
            });
            JPanel bassTools = new JPanel(new FlowLayout(FlowLayout.LEFT, 7, 2));
            bassTools.add(new JLabel("Bass note accidental"));
            bassTools.add(bassAccidental);
            check.addActionListener(e -> checkAnswers());
            JPanel toolRows = new JPanel(new BorderLayout());
            toolRows.add(toolbar, BorderLayout.NORTH);
            toolRows.add(bassTools, BorderLayout.SOUTH);
            add(toolRows, BorderLayout.NORTH);

            JPanel score = surface(new BorderLayout(0, 3));
            score.setBorder(new EmptyBorder(2, 4, 3, 4));
            JPanel aligned = new JPanel(new BorderLayout());
            aligned.setBackground(Color.WHITE);
            aligned.add(staff, BorderLayout.NORTH);
            answers.setBackground(Color.WHITE);
            answers.setBorder(new EmptyBorder(0, StaffPanel.LEFT, 4, 35));
            aligned.add(answers, BorderLayout.CENTER);
            // The answer cells share the score's scroll position and column widths.
            JScrollPane staffScroll = new JScrollPane(
                    aligned,
                    ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER,
                    ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED
            );
            staffScroll.setBorder(null);
            score.add(staffScroll, BorderLayout.CENTER);
            feedback.setBorder(new EmptyBorder(1, 6, 2, 6));
            score.add(feedback, BorderLayout.SOUTH);
            JPanel scoreLayout = new JPanel(new BorderLayout());
            scoreLayout.setOpaque(false);
            scoreLayout.add(score, BorderLayout.NORTH);
            JScrollPane exerciseBody = new JScrollPane(scoreLayout,
                    ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                    ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
            exerciseBody.setBorder(null);
            add(exerciseBody, BorderLayout.CENTER);

            generate.addActionListener(e -> generate());
            play.addActionListener(e ->
                    playExercise(true));
            dictation.addActionListener(e ->
                    playExercise(false));
            reveal.addActionListener(e -> {
                // Toggle a boolean, update the button wording, and request a redraw.
                staff.reveal = !staff.reveal;
                if (staff.reveal) goalResolved = true;
                reveal.setText(staff.reveal ? "Hide Solution" : "Show Solution");
                staff.refreshPointer();
            });
            settings.addActionListener(e -> showSettings());
            if (log != null) {
                key.setSelectedIndex(log.setting("harmonic.key", 0, 0, ProgressionGenerator.KEYS.length - 1));
                sound.select(log.setting("harmonic.sound", 0, 0, 2));
                measures.setValue(log.setting("harmonic.measures", 4, 2, 8));
                tempo.setValue(log.setting("harmonic.tempo", 72, 30, 240));
                JCheckBox[] options = {inversions, sevenths, applied, mixture};
                for (int i = 0; i < options.length; i++)
                    options[i].setSelected(Boolean.parseBoolean(log.values.getProperty("harmonic.option." + i, Boolean.toString(i == 0))));
                tempo.addChangeListener(e -> log.remember(this, "harmonic.tempo", tempo.getValue()));
                preferenceLog = log;
            }
            generate();
        }

        private PracticeLog preferenceLog;


        private void playExercise(boolean cadence) {
            try {
                tempo.commitEdit();
                player.stop();
                var chords = cadence ? ProgressionGenerator.cadence(progression.get(0)) : progression;
                player.play(chords, false, String.valueOf(sound.getSelectedItem()),
                        Math.round(120_000.0 / (int) tempo.getValue()));
            } catch (java.text.ParseException ex) {
                feedback.setText("Enter a tempo from 30 to 240 BPM.");
            }
        }

        private static String chordAnswer(Chord chord) {
            return chord.roman() + (chord.figure().isBlank() ? "" : "  " + chord.figure());
        }

        private void checkAnswers() {
            int correct = 0;
            int unanswered = 0;
            for (int i = 0; i < choices.size(); i++) {
                JButton box = choices.get(i);
                Object answer = box.getClientProperty("chord");
                boolean blank = answer == null;
                boolean match = chordAnswer(progression.get(i)).equals(answer);
                if (match) correct++;
                if (blank) unanswered++;
                marks.get(i).setText(blank ? "Unanswered" : match ? "Correct" : "Try again");
                marks.get(i).setForeground(match ? TEAL : blank ? MUTED : CORAL);
            }
            feedback.setText(correct + " / " + choices.size() + " correct"
                    + (unanswered > 0 ? "  ·  " + unanswered + " unanswered" : "")
                    + staff.bassFeedback());
            if (unanswered == 0 && !goalResolved) {
                goalResolved = true;
                completeExercise.run();
            }
        }

        void stopAudio() { player.stop(); }

        private void showSettings() {
            int priorKey = key.getSelectedIndex();
            int priorSound = sound.getSelectedIndex();
            Object priorMeasures = measures.getValue();
            JCheckBox[] options = {inversions, sevenths, applied, mixture};
            boolean[] priorOptions = new boolean[options.length];
            for (int i = 0; i < options.length; i++) priorOptions[i] = options[i].isSelected();
            // JOptionPane gives us a compact modal settings window without
            // needing to create and manage another JFrame.
            JPanel panel = new JPanel(new GridLayout(0, 2, 8, 8));
            // GridLayout fills cells from left to right, then starts a new row.
            panel.add(new JLabel("Key"));
            panel.add(key);
            panel.add(new JLabel("Measures"));
            panel.add(measures);
            panel.add(new JLabel("Sound"));
            panel.add(sound);
            panel.add(inversions);
            panel.add(sevenths);
            panel.add(applied);
            panel.add(mixture);
            DesktopTheme.recolor(panel);

            // showConfirmDialog blocks until OK or Cancel. It returns an int
            // constant that tells us which button was pressed.
            int choice = JOptionPane.showConfirmDialog(
                    this,
                    panel,
                    "Dictation Settings",
                    JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.PLAIN_MESSAGE
            );
            if (choice == JOptionPane.OK_OPTION) {
                if (preferenceLog != null) {
                    var values = preferenceLog.values;
                    values.setProperty("harmonic.key", Integer.toString(key.getSelectedIndex()));
                    values.setProperty("harmonic.sound", Integer.toString(sound.getSelectedIndex()));
                    values.setProperty("harmonic.measures", measures.getValue().toString());
                    for (int i = 0; i < options.length; i++)
                        values.setProperty("harmonic.option." + i, Boolean.toString(options[i].isSelected()));
                    preferenceLog.save(this);
                }
                generate();
            } else {
                key.setSelectedIndex(priorKey);
                sound.select(priorSound);
                measures.setValue(priorMeasures);
                for (int i = 0; i < options.length; i++) options[i].setSelected(priorOptions[i]);
            }
        }

        private void generate() {
            stopAudio();
            goalResolved = false;
            // Read settings, ask the theory generator for Chord objects, then
            // rebuild both the notation canvas and the figured-bass inputs.
            // getSelectedItem returns Object because JComboBox can hold any type.
            // String.valueOf safely converts that selected Object into text.
            String selected = String.valueOf(key.getSelectedItem());
            if (selected.equals("Random")) {
                // ThreadLocalRandom chooses [0, choices.length), so it can never
                // produce an array index that is too large.
                selected = ProgressionGenerator.KEYS[ThreadLocalRandom.current().nextInt(1, ProgressionGenerator.KEYS.length)];
            }
            // This version uses two harmonic events per measure.
            int slots = (int) measures.getValue() * 2;
            progression = ProgressionGenerator.generate(
                    selected,
                    slots,
                    inversions.isSelected(),
                    sevenths.isSelected(),
                    applied.isSelected(),
                    mixture.isSelected()
            );

            // Hand the generated model data to the custom-painted component.
            staff.keyName = selected;
            staff.progression = progression;
            staff.reveal = false;
            staff.bassNotes.clear();
            staff.setPreferredSize(new Dimension(Math.max(780, 160 + slots * 76), 260));

            answers.removeAll();
            choices.clear();
            marks.clear();
            feedback.setText(" ");
            reveal.setText("Show Solution");
            answers.setLayout(new GridLayout(1, slots, 0, 0));
            for (int i = 0; i < slots; i++) {
                JPanel cell = new JPanel(new BorderLayout(0, 4));
                cell.setOpaque(false);
                cell.setBorder(new EmptyBorder(0, 3, 0, 3));
                JButton field = button("Choose");
                field.setBorder(new EmptyBorder(7, 4, 7, 4));
                JLabel number = new JLabel("Chord " + (i + 1));
                number.setLabelFor(field);
                JLabel mark = new JLabel(" ");
                field.addActionListener(e -> ChordWheel.show(field, answer -> {
                    field.putClientProperty("chord", answer);
                    field.setText(answer);
                    mark.setText(" ");
                    feedback.setText(" ");
                }));
                choices.add(field);
                marks.add(mark);
                cell.add(number, BorderLayout.NORTH);
                cell.add(field, BorderLayout.CENTER);
                cell.add(mark, BorderLayout.SOUTH);
                answers.add(cell);
            }
            // revalidate recalculates layout; repaint redraws pixels.
            answers.revalidate();
            staff.revalidate();
            staff.refreshPointer();
        }
    }

    /**
     * One generated harmony.
     * roman is its analysis, figure is its inversion, bassMidi is the bass
     * note, and midiNotes contains the upper voices used for drawing/playback.
     */
    record Chord(String roman, String figure, int bassMidi, int[] midiNotes) {
        // A record automatically gives us a constructor and accessor methods:
        // roman(), figure(), bassMidi(), and midiNotes(). It is useful for data
        // that should not change after creation.
    }

    // =====================================================================
    // COMMON-PRACTICE PROGRESSION GENERATOR
    // =====================================================================

    /** Creates a logical chord list from the user's complexity settings. */
    static final class ProgressionGenerator {
        // Pitch classes use C=0, C-sharp=1 ... B=11.
        static final String[] KEYS = {"Random", "C major", "G major", "D major", "A major", "F major", "B-flat major",
                "E-flat major", "A minor", "E minor", "D minor", "G minor", "D-flat major", "E major", "F-sharp major",
                "A-flat major", "B major", "C minor", "C-sharp minor", "E-flat minor", "F minor", "F-sharp minor",
                "G-sharp minor", "B-flat minor", "B minor"};
        private static final String[] MINORS = {"C minor", "C-sharp minor", "D minor", "E-flat minor", "E minor", "F minor",
                "F-sharp minor", "G minor", "G-sharp minor", "A minor", "B-flat minor", "B minor"};
        private static final int[] MINOR_FIFTHS = {-3, 4, -1, -6, 1, -4, 3, -2, 5, 0, -5, 2};

        static int tonic(String key) {
            if (key.endsWith("minor")) return Math.max(0, java.util.Arrays.asList(MINORS).indexOf(key));
            for (var major : PartWritingPanel.Key.values()) if (major.label.equals(key)) return major.tonic;
            return 0;
        }

        static int fifths(String key) {
            if (key.endsWith("minor")) return MINOR_FIFTHS[tonic(key)];
            for (var major : PartWritingPanel.Key.values()) if (major.label.equals(key)) return major.fifths;
            return 0;
        }

        static List<Chord> generate(String key, int slots, boolean inversions, boolean sevenths, boolean applied, boolean mixture) {
            return generate(key, slots, inversions, sevenths, applied, mixture, ThreadLocalRandom.current());
        }

        static List<Chord> generate(String key, int slots, boolean inversions, boolean sevenths, boolean applied,
                                    boolean mixture, Random random) {
            // endsWith checks mode from the human-readable key name.
            boolean minor = key.endsWith("minor");
            // getOrDefault uses C (0) if a future unknown key reaches this method.
            int tonic = tonic(key);

            // This grammar is the pool from which middle chords may be selected.
            // A new ArrayList is mutable, unlike List.of(...).
            List<String> grammar = new ArrayList<>(List.of("I", "IV", "ii", "V", "vi"));
            if (minor) grammar = new ArrayList<>(List.of("i", "iv", "iio", "V", "VI"));
            if (applied) grammar.add("V/V");
            if (mixture) grammar.add(minor ? "N" : "iv");

            List<Chord> result = new ArrayList<>();
            // Every progression begins on tonic to establish the key.
            result.add(make(tonic, minor ? "i" : "I", 0, false, minor));
            // Fill the middle of the phrase with permitted harmonic functions.
            for (int i = 1; i < Math.max(1, slots - 3); i++) {
                String roman = grammar.get(random.nextInt(grammar.size()));
                // Roughly 35% of eligible chords use first inversion.
                int inversion = inversions && random.nextDouble() < .35 ? 1 : 0;
                // Limit sevenths primarily to dominant/predominant functions.
                boolean seventh = sevenths
                        && (roman.startsWith("V") || roman.startsWith("ii"))
                        && random.nextDouble() < .45;
                result.add(make(tonic, roman, inversion, seventh, minor));
                if (roman.equals("V/V")) {
                    // In the temporarily tonicized dominant key, V resolves to I or vi.
                    result.add(make(tonic, random.nextInt(4) == 0 ? "iii" : "V", 0, false, minor));
                    i++;
                }
            }
            // If the random middle did not fill enough slots, use predominant
            // harmony until only V-I remains.
            while (result.size() < slots - 2) {
                result.add(make(tonic, minor ? "iv" : "IV", inversions ? 1 : 0, false, minor));
            }
            // Always finish with a dominant-tonic cadence.
            if (slots > 1) result.add(make(tonic, "V", 0, sevenths, minor));
            result.add(make(tonic, minor ? "i" : "I", 0, false, minor));
            // subList guarantees the caller receives exactly the requested count.
            return result.subList(0, slots);
        }

        private static Chord make(int tonic, String roman, int inversion, boolean seventh, boolean minorKey) {
            // Convert a Roman numeral into a scale-degree offset in semitones.
            String normalizedRoman = roman
                    .replace("V/V", "II")
                    .replace("N", "II")
                    .toUpperCase(Locale.ROOT)
                    .replace("O", "");
            int degree = switch (normalizedRoman) {
                case "II" -> roman.equals("N") ? 1 : 2;
                case "III" -> 4; // iii is vi of the temporarily tonicized major dominant.
                case "IV" -> 5;
                case "V" -> 7;
                case "VI" -> minorKey ? 8 : 9;
                case "VII" -> 11;
                default -> 0;
            };
            // floorMod always returns 0..11, even if future math becomes negative.
            int root = Math.floorMod(tonic + degree, 12);
            // Lowercase Roman numerals indicate minor-quality chords.
            boolean minorChord = Character.isLowerCase(roman.charAt(0));
            int third = minorChord ? 3 : 4;
            // Intervals are measured above the chord root: root, third, fifth,
            // and optionally seventh.
            int fifth = roman.endsWith("o") ? 6 : 7;
            int[] pcs = seventh ? new int[]{0, third, fifth, 10} : new int[]{0, third, fifth};
            int[] notes = new int[pcs.length];
            // MIDI 60 is middle C. Add each pitch class near middle C so the
            // upper voices stay in a comfortable audible/drawable register.
            for (int i = 0; i < pcs.length; i++) {
                notes[i] = 60 + Math.floorMod(root + pcs[i], 12);
            }
            Arrays.sort(notes);
            // Inversion chooses which chord member appears in the bass.
            int bassPc = Math.floorMod(root + pcs[Math.min(inversion, pcs.length - 1)], 12);
            int bass = 36 + bassPc;
            // Raise very low results by an octave into a practical bass register.
            while (bass < 40) bass += 12;
            String figure = seventh ? (inversion == 1 ? "6/5" : "7") : (inversion == 1 ? "6" : "");
            return new Chord(roman, figure, bass, notes);
        }

        static List<Chord> cadence(Chord tonic) {
            int pitch = Math.floorMod(tonic.bassMidi(), 12);
            boolean minor = tonic.roman().equals("i");
            return List.of(tonic, make(pitch, minor ? "iv" : "IV", 0, false, minor),
                    make(pitch, "V", 0, false, minor), tonic);
        }
    }

    // =====================================================================
    // MUSIC NOTATION CANVAS
    // =====================================================================

    /** Custom-painted grand staff. Swing calls paintComponent when redrawing. */
    static final class StaffPanel extends StaffNoteEntry {
        private static final long serialVersionUID = 1L;

        // Package-private fields keep this prototype simple: EarTrainingPanel
        // writes model data here, then calls repaint().
        List<Chord> progression = List.of();
        String keyName = "C major";
        boolean reveal;
        private record BassNote(int step, int alteration) {
            int midi() { return 12 * (Math.floorDiv(step, 7) + 1) + NATURAL[Math.floorMod(step, 7)] + alteration; }
        }
        final Map<Integer, BassNote> bassNotes = new java.util.HashMap<>();
        int bassAlteration = 2;
        private static final int LEFT = 198;
        static final int TREBLE = 46;
        static final int BASS = 148;

        StaffPanel() {
            setBackground(Color.WHITE);
            putClientProperty("koda.musicPaper", true);
            setToolTipText("Click the bass staff to place a note. Right-click to clear it.");
        }

        private record BassTarget(int column, BassNote note) {}

        private BassTarget bassTarget(java.awt.Point point) {
            if (reveal || progression.isEmpty() || point.x < LEFT || point.x >= getWidth() - 35
                    || point.y < BASS - 24 || point.y > BASS + 72) return null;
            int column = (int) ((point.x - LEFT) / columnWidth());
            int step = 18 + Math.round((BASS + 48 - point.y) / 6f);
            return new BassTarget(column, new BassNote(step, bassAlteration == 2 ? keyAccidental(step) : bassAlteration));
        }

        private double columnWidth() { return (getWidth() - 35 - LEFT) / (double) progression.size(); }
        private int columnCenter(int column) { return (int) (LEFT + columnWidth() * (column + .5)); }
        private static int bassY(BassNote note) { return BASS + 48 - (note.step() - 18) * 6; }

        @Override Preview previewAt(java.awt.Point point) {
            BassTarget target = bassTarget(point);
            return target == null ? null : new Preview(columnCenter(target.column()), bassY(target.note()),
                    12, 8, false, BASS, true, false);
        }

        @Override java.awt.Point keyboardOrigin() {
            return progression.isEmpty() ? null : new java.awt.Point(columnCenter(0), BASS + 24);
        }

        @Override java.awt.Point keyboardMove(java.awt.Point from, int dx, int dy) {
            BassTarget target = bassTarget(from);
            if (target == null) return from;
            int next = Math.max(0, Math.min(progression.size() - 1, target.column() + dx));
            return new java.awt.Point(columnCenter(next), Math.max(BASS - 24, Math.min(BASS + 72, from.y + dy * 6)));
        }

        @Override void edit(java.awt.event.MouseEvent event) {
            BassTarget target = bassTarget(event.getPoint());
            if (target == null) return;
            if (SwingUtilities.isRightMouseButton(event)) bassNotes.remove(target.column());
            else if (SwingUtilities.isLeftMouseButton(event)) bassNotes.put(target.column(), target.note());
        }

        String bassFeedback() {
            if (bassNotes.isEmpty()) return "";
            long correct = bassNotes.entrySet().stream().filter(entry ->
                    entry.getValue().midi() == progression.get(entry.getKey()).bassMidi()).count();
            return "  ·  Bass " + correct + "/" + progression.size() + " correct";
        }

        private int fifths() {
            return ProgressionGenerator.fifths(keyName);
        }

        private int keyAccidental(int step) {
            int fifths = fifths();
            int[] order = fifths < 0 ? new int[]{6, 2, 5, 1, 4, 0, 3} : new int[]{3, 0, 4, 1, 5, 2, 6};
            for (int i = 0; i < Math.abs(fifths); i++) {
                if (Math.floorMod(step, 7) == order[i]) return Integer.signum(fifths);
            }
            return 0;
        }

        private void signature(Graphics2D g, int treble, int bass) {
            int fifths = fifths();
            int[] trebleOffsets = MusicGlyphs.signatureOffsets(fifths);
            for (int i = 0; i < Math.abs(fifths); i++) {
                MusicGlyphs.accidental(g, 83 + i * 12, treble + trebleOffsets[i], 12, Integer.signum(fifths));
                MusicGlyphs.accidental(g, 83 + i * 12, bass + trebleOffsets[i] + 12, 12, Integer.signum(fifths));
            }
        }

        @Override protected void paintComponent(Graphics graphics) {
            // Work with a copy so our fonts/colors/strokes do not leak into
            // other Swing components.
            Graphics2D g = (Graphics2D) graphics.create();
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, getWidth(), getHeight());
            // Antialiasing smooths diagonal stems, curves, and text edges.
            g.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );
            g.setColor(INK);
            // Screen coordinates begin at (0,0) in the top-left corner.
            int left = LEFT;
            int right = getWidth() - 35;
            int treble = TREBLE;
            int bass = BASS;
            int gap = 12;
            g.setStroke(new BasicStroke(1.3f));
            // Draw five horizontal lines for each staff.
            for (int staff : new int[]{treble, bass}) {
                for (int i = 0; i < 5; i++) {
                    g.drawLine(35, staff + i * gap, right, staff + i * gap);
                }
            }
            MusicGlyphs.clef(g, 43, treble, gap, true);
            MusicGlyphs.clef(g, 43, bass, gap, false);
            signature(g, treble, bass);
            MusicGlyphs.fourFour(g, 96 + Math.abs(fifths()) * 12, treble, gap);
            MusicGlyphs.fourFour(g, 96 + Math.abs(fifths()) * 12, bass, gap);
            g.setFont(new Font("SansSerif", Font.BOLD, 14));
            g.drawString(keyName + "  /  Harmonic dictation", 35, 21);
            g.drawLine(35, treble, 35, bass + 4 * gap);

            if (!progression.isEmpty()) {
                // Divide available width evenly among generated chords.
                double slot = columnWidth();
                var trebleAccidentals = new java.util.HashMap<Integer, Integer>();
                var bassAccidentals = new java.util.HashMap<Integer, Integer>();
                for (int i = 0; i < progression.size(); i++) {
                    // +0.5 places the note in the center of its slot.
                    int x = columnCenter(i);
                    // With two chords per measure, every even slot begins a bar.
                    if (i % 2 == 0) {
                        trebleAccidentals.clear();
                        bassAccidentals.clear();
                        int barX = (int) (left + slot * i);
                        g.drawLine(barX, treble, barX, bass + 4 * gap);
                    }
                    if (!reveal && bassNotes.containsKey(i)) {
                        BassNote note = bassNotes.get(i);
                        int y = bassY(note);
                        g.setColor(TEAL);
                        ledger(g, x, y, bass);
                        int previous = bassAccidentals.getOrDefault(note.step(), keyAccidental(note.step()));
                        if (note.alteration() != previous) MusicGlyphs.accidental(g, x - 22, y, gap, note.alteration());
                        bassAccidentals.put(note.step(), note.alteration());
                        MusicGlyphs.note(g, x, y, gap, 8, false, false);
                        g.setColor(INK);
                    } else if (reveal) {
                        Chord chord = progression.get(i);
                        boolean flats = List.of("F major", "B-flat major", "E-flat major", "D minor", "G minor")
                                .contains(keyName);
                        drawVoicing(g, x, bass, 18, new int[]{chord.bassMidi()}, false, flats, bassAccidentals);
                        drawVoicing(g, x, treble, 30, chord.midiNotes(), true, flats, trebleAccidentals);
                        g.setColor(BLUE);
                        g.setFont(new Font("Serif", Font.BOLD, 15));
                        String solution = EarTrainingPanel.chordAnswer(chord);
                        g.drawString(solution, x - g.getFontMetrics().stringWidth(solution) / 2, BASS + 98);
                        g.setColor(INK);
                    }
                }
                g.drawLine(right - 5, treble, right - 5, bass + 4 * gap);
                g.setStroke(new BasicStroke(3f));
                g.drawLine(right, treble, right, bass + 4 * gap);
            }
            g.setStroke(new BasicStroke(1.3f));
            paintPreview(g);
            // Always dispose a copied Graphics2D context when finished.
            g.dispose();
        }

        private static final int[] SHARP_LETTERS = {0, 0, 1, 1, 2, 3, 3, 4, 4, 5, 5, 6};
        private static final int[] FLAT_LETTERS = {0, 1, 1, 2, 2, 3, 4, 4, 5, 5, 6, 6};
        private static final int[] NATURAL = {0, 2, 4, 5, 7, 9, 11};

        static void ledger(Graphics2D g, int x, int y, int top) {
            for (int at = top - 12; at >= y; at -= 12) g.drawLine(x - 12, at, x + 12, at);
            for (int at = top + 60; at <= y; at += 12) g.drawLine(x - 12, at, x + 12, at);
        }

        private void drawVoicing(Graphics2D g, int x, int top, int bottomStep,
                                        int[] notes, boolean up, boolean flats,
                                        java.util.Map<Integer, Integer> accidentals) {
            int previousY = Integer.MAX_VALUE;
            int lowest = Integer.MIN_VALUE;
            int highest = Integer.MAX_VALUE;
            boolean displaced = false;
            double stemX = x;
            g.setFont(new Font("Serif", Font.PLAIN, 17));
            for (int midi : notes) {
                int pc = Math.floorMod(midi, 12);
                boolean raisedLeading = keyName.endsWith("minor")
                        && ((keyName.equals("G minor") && pc == 6) || (keyName.equals("D minor") && pc == 1));
                int letter = (flats && !raisedLeading ? FLAT_LETTERS : SHARP_LETTERS)[pc];
                int step = (midi / 12 - 1) * 7 + letter;
                int y = top + 48 - (step - bottomStep) * 6;
                // Adjacent written pitches alternate sides of the shared stem.
                displaced = previousY - y <= 6 && !displaced;
                int headX = x + (displaced ? 16 : 0);
                for (int ledger = top - 12; ledger >= y; ledger -= 12) {
                    g.drawLine(headX - 11, ledger, headX + 11, ledger);
                    if (displaced) g.drawLine(x - 11, ledger, headX, ledger);
                }
                for (int ledger = top + 60; ledger <= y; ledger += 12) {
                    g.drawLine(headX - 11, ledger, headX + 11, ledger);
                    if (displaced) g.drawLine(x - 11, ledger, headX, ledger);
                }
                int alteration = pc - NATURAL[letter];
                if (alteration != accidentals.getOrDefault(step, keyAccidental(step))) {
                    MusicGlyphs.accidental(g, x - 25 - (previousY - y <= 12 ? 12 : 0), y, 12, alteration);
                }
                accidentals.put(step, alteration);
                double halfWidth = MusicGlyphs.head(g, headX, y, 12, 8);
                if (previousY == Integer.MAX_VALUE) stemX = x + (up ? halfWidth - .8 : -halfWidth + .8);
                previousY = y;
                highest = Math.min(highest, y);
                lowest = Math.max(lowest, y);
            }
            g.draw(new java.awt.geom.Line2D.Double(stemX, up ? lowest + 1 : highest - 1,
                    stemX, up ? highest - 34 : lowest + 34));
        }
    }

    // =====================================================================
    // MIDI PLAYBACK
    // =====================================================================

    /** Plays Chord objects through Java's built-in MIDI synthesizer. */
    static final class MidiPlayer {
        // Synthesizer owns the sound engine; MidiChannel accepts commands.
        private Synthesizer synth;
        private MidiChannel channel;

        MidiPlayer() {
            // Some systems have no MIDI synthesizer. In that case channel stays
            // null and play() safely does nothing.
            try {
                synth = MidiSystem.getSynthesizer();
                synth.open();
                channel = synth.getChannels()[0];
            } catch (Exception ignored) {
                // Playback buttons remain safe if this computer lacks MIDI.
            }
        }

        void play(List<Chord> chords, boolean cadence, String instrument) {
            play(chords, cadence, instrument, 840);
        }

        private Thread playback;

        synchronized void stop() {
            if (playback != null) playback.interrupt();
            playback = null;
            if (channel != null) channel.allSoundOff();
            if (channel != null && percussion() != null) percussion().allSoundOff();
        }

        private MidiChannel percussion() {
            var channels = synth.getChannels();
            return channels.length > 9 ? channels[9] : null;
        }

        private synchronized boolean sound(int[] notes, MidiChannel voice) {
            if (playback != Thread.currentThread() || Thread.currentThread().isInterrupted()) return false;
            for (int note : notes) voice.noteOn(note, 78);
            return true;
        }

        private synchronized void release(MidiChannel voice) {
            if (playback == Thread.currentThread()) voice.allNotesOff();
        }

        private synchronized void finishPlayback() {
            if (playback == Thread.currentThread()) stop();
        }

        synchronized boolean playPhrases(List<EarTrainingSuite.Event> phrase) {
            if (channel == null) return false;
            if (playback != null && playback.isAlive()) return true;
            channel.programChange(0);
            playback = new Thread(() -> {
                try {
                    for (var event : phrase) {
                        MidiChannel voice = event.percussion() && percussion() != null ? percussion() : channel;
                        if (!sound(event.notes(), voice)) return;
                        Thread.sleep(event.gateMillis());
                        release(voice);
                        Thread.sleep(event.millis() - event.gateMillis());
                    }
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } finally {
                    finishPlayback();
                }
            }, "koda-recognition-midi");
            playback.setDaemon(true);
            playback.start();
            return true;
        }

        synchronized void play(List<Chord> chords, boolean cadence, String instrument, long chordMillis) {
            if (channel == null || chords.isEmpty() || (playback != null && playback.isAlive())) return;

            // General MIDI program numbers: 0 acoustic piano, 4 electric
            // piano, 48 string ensemble. programChange selects the timbre.
            int program;
            if (instrument.startsWith("String")) {
                program = 48;
            } else if (instrument.startsWith("Electric")) {
                program = 4;
            } else {
                program = 0;
            }
            channel.programChange(program);
            // Sleeping on Swing's EDT would freeze every button and repaint,
            // so playback runs on a dedicated background thread.
            playback = new Thread(() -> {
                try {
                    List<Chord> sequence = new ArrayList<>();
                    if (cadence) {
                        sequence.addAll(ProgressionGenerator.cadence(chords.get(0)));
                    }
                    sequence.addAll(chords);
                    for (Chord chord : sequence) {
                        // noteOn(note number, velocity). Velocity is volume/attack
                        // from 0 to 127; note 60 is middle C.
                        int[] notes = Arrays.copyOf(chord.midiNotes(), chord.midiNotes().length + 1);
                        notes[notes.length - 1] = chord.bassMidi();
                        if (!sound(notes, channel)) return;
                        long gap = chordMillis / 10;
                        Thread.sleep(chordMillis - gap);
                        // Stop the current chord before beginning the next one.
                        release(channel);
                        Thread.sleep(gap);
                    }
                } catch (InterruptedException ex) {
                    // Restore the interrupted flag so calling code can detect it.
                    Thread.currentThread().interrupt();
                } finally {
                    finishPlayback();
                }
            }, "koda-midi");
            playback.start();
        }
    }

    // =====================================================================
    // INSTRUMENT TUNER SCREEN
    // =====================================================================

    /** Connects microphone analysis to the tuner readout and needle. */
    static final class TunerPanel extends JPanel {
        private static final long serialVersionUID = 1L;

        // JComboBox<InstrumentPreset> can hold enum values directly. Swing calls
        // each value's toString() method to decide what text to display.
        private final javax.swing.JComboBox<InstrumentPreset> instrument = new javax.swing.JComboBox<>(InstrumentPreset.values());
        private final JLabel note = label("--", 86, Font.BOLD, INK);
        private final JLabel frequency = label("0.0 Hz", 18, Font.BOLD, MUTED);
        private final JLabel cents = label("Play a steady note", 17, Font.BOLD, MUTED);
        // TunerGauge is our own JComponent subclass, not a built-in Swing widget.
        private final TunerGauge gauge = new TunerGauge();
        private final javax.swing.JComboBox<String> droneNote = new javax.swing.JComboBox<>(new String[]{
                "C", "C#", "D", "E-flat", "E", "F", "F#", "G", "A-flat", "A", "B-flat", "B"});
        private final JButton drone = button("Play Drone");
        // null means the tuner is not currently listening.
        private PitchDetector detector;
        private final PracticeMicrophone microphone;
        private final JButton continueToRoutine = button("Done Tuning");
        private ReferenceAudio referenceAudio;
        private long droneRequest;
        private boolean droneLoading;
        private final JLabel droneSource = new JLabel();

        TunerPanel(Runnable onDone, PracticeMicrophone microphone) {
            super(new BorderLayout(16, 16));
            this.microphone = microphone;
            setOpaque(false);
            JPanel settingsRows = surface(new BorderLayout(16, 4));
            settingsRows.setBorder(new EmptyBorder(8, 12, 8, 12));
            JPanel instrumentRow = new JPanel(new BorderLayout(0, 5));
            instrumentRow.setOpaque(false);
            JLabel instrumentLabel = label("Instrument", 13, Font.BOLD, MUTED);
            instrumentLabel.setLabelFor(instrument);
            instrumentRow.add(instrumentLabel, BorderLayout.NORTH);
            instrument.setFont(new Font("Segoe UI", Font.PLAIN, 14));
            instrument.setPreferredSize(new Dimension(226, 36));
            instrumentRow.add(instrument, BorderLayout.CENTER);
            settingsRows.add(instrumentRow, BorderLayout.WEST);
            JPanel reference = new JPanel(new BorderLayout(0, 5));
            reference.setOpaque(false);
            reference.add(label("Reference Drone", 13, Font.BOLD, MUTED), BorderLayout.NORTH);
            JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
            top.setOpaque(false);
            droneNote.getAccessibleContext().setAccessibleName("Reference key");
            top.add(droneNote);
            drone.setPreferredSize(new Dimension(116, 36));
            top.add(drone);
            top.add(droneSource);
            updateDroneSource();
            droneNote.addActionListener(e -> changeReference());
            continueToRoutine.setVisible(false);
            continueToRoutine.addActionListener(e -> onDone.run());
            top.add(continueToRoutine);
            reference.add(top, BorderLayout.CENTER);
            settingsRows.add(reference, BorderLayout.CENTER);
            add(settingsRows, BorderLayout.NORTH);

            JPanel center = surface(new BorderLayout(0, 12));
            center.setBorder(new EmptyBorder(10, 14, 12, 14));
            JPanel readout = new JPanel();
            readout.setOpaque(false);
            readout.setLayout(new BoxLayout(readout, BoxLayout.Y_AXIS));
            note.setAlignmentX(Component.CENTER_ALIGNMENT);
            frequency.setAlignmentX(Component.CENTER_ALIGNMENT);
            cents.setAlignmentX(Component.CENTER_ALIGNMENT);
            readout.add(note);
            readout.add(frequency);
            readout.add(Box.createVerticalStrut(7));
            readout.add(cents);
            JPanel tuning = new JPanel(new BorderLayout(0, 12));
            tuning.setOpaque(false);
            tuning.add(readout, BorderLayout.NORTH);
            tuning.add(gauge, BorderLayout.CENTER);
            center.add(tuning, BorderLayout.CENTER);
            center.add(KodaPortrait.listening(252), BorderLayout.WEST);
            JPanel tunerBody = new JPanel(new BorderLayout());
            tunerBody.setOpaque(false);
            tunerBody.add(center, BorderLayout.CENTER);
            add(tunerBody, BorderLayout.CENTER);

            drone.addActionListener(e -> toggleDrone());
        }

        private void startListening() {
            if (detector != null) return;
            // PitchDetector works on a background thread. Swing components may
            // only be changed safely on the EDT, hence invokeLater here.
            Object request = new Object();
            listeningRequest = request;
            detector = new PitchDetector(result -> SwingUtilities.invokeLater(() -> {
                if (listeningRequest == request) updatePitch(result);
            }));
            microphone.listen(detector::analyze, error -> {
                if (listeningRequest != request) return;
                stopListening();
                JOptionPane.showMessageDialog(this, error, "Tuner", JOptionPane.WARNING_MESSAGE);
            });
        }

        private Object listeningRequest;

        private void stopListening() {
            stopDroneFile();
            if (detector == null) return;
            microphone.stopListening();
            listeningRequest = null;
            detector = null;
        }

        private void updatePitch(PitchResult result) {
            // Transposing instruments see their written pitch while the detector
            // itself always measures concert pitch.
            InstrumentPreset preset = (InstrumentPreset) instrument.getSelectedItem();
            int transposition = preset == null ? 0 : preset.transposition;
            int writtenMidi = result.midi() + transposition;
            note.setText(noteName(writtenMidi));
            frequency.setText("%.1f Hz".formatted(result.frequency()));

            // Cents measure the distance from the nearest equal-tempered note.
            // 100 cents = one semitone. Within 5 cents counts as in tune here.
            if (Math.abs(result.cents()) < 5) {
                cents.setText("In tune");
            } else {
                String direction = result.cents() < 0 ? "flat" : "sharp";
                cents.setText("%.1f cents %s".formatted(Math.abs(result.cents()), direction));
            }
            gauge.cents = result.cents();
            // Updating a field does not automatically redraw custom graphics.
            gauge.repaint();
        }

        private void toggleDrone() {
            if (referenceAudio != null || droneLoading) {
                stopDroneFile();
                return;
            }
            int index = droneNote.getSelectedIndex();
            long request = ++droneRequest;
            droneLoading = true;
            drone.setText("Stop");
            Thread loader = new Thread(() -> {
                ReferenceAudio audio;
                try {
                    audio = ReferenceAudio.drone(index);
                } catch (java.io.IOException | javax.sound.sampled.UnsupportedAudioFileException |
                         LineUnavailableException | RuntimeException ex) {
                    audio = null;
                }
                var loaded = audio;
                SwingUtilities.invokeLater(() -> {
                    if (request != droneRequest) {
                        if (loaded != null) loaded.close();
                        return;
                    }
                    droneLoading = false;
                    referenceAudio = loaded;
                    if (loaded != null) {
                        try { loaded.start(); return; }
                        catch (RuntimeException ex) { stopDroneFile(); }
                    }
                    updateDroneSource();
                    droneSource.setText("Audio unavailable");
                });
            }, "koda-reference-loader");
            loader.setDaemon(true);
            loader.start();
        }

        private void changeReference() {
            boolean wasPlaying = referenceAudio != null || droneLoading;
            stopDroneFile();
            if (wasPlaying) toggleDrone();
        }

        private void updateDroneSource() {
            drone.setText("Play Drone");
            droneSource.setText(DroneAudio.isRecorded(droneNote.getSelectedIndex()) ? "" : "Synthesized");
        }

        private void stopDroneFile() {
            droneRequest++;
            droneLoading = false;
            if (referenceAudio != null) {
                referenceAudio.close();
                referenceAudio = null;
            }
            updateDroneSource();
        }
    }

    /** Instrument name plus the semitone offset from concert to written pitch. */
    enum InstrumentPreset {
        CHROMATIC("Chromatic (concert pitch)", 0), VIOLIN("Violin", 0), VIOLA("Viola", 0), CELLO("Cello", 0),
        DOUBLE_BASS("Double bass", 12), GUITAR("Guitar", 12), FLUTE("Flute", 0), OBOE("Oboe", 0),
        CLARINET_B_FLAT("B-flat clarinet", 2), TRUMPET_B_FLAT("B-flat trumpet", 2), ALTO_SAX_E_FLAT("E-flat alto sax", 9), TENOR_SAX_B_FLAT("B-flat tenor sax", 14);
        final String label;
        final int transposition;

        InstrumentPreset(String label, int transposition) {
            this.label = label;
            this.transposition = transposition;
        }

        @Override
        public String toString() {
            // JComboBox uses this instead of enum names like CLARINET_B_FLAT.
            return label;
        }
    }

    /** One tuner reading returned by the microphone analysis thread. */
    record PitchResult(double frequency, int midi, double cents) {}

    // =====================================================================
    // MICROPHONE CAPTURE AND PITCH DETECTION
    // =====================================================================

    /**
     * Captures 44.1 kHz mono microphone audio and estimates its fundamental.
     * This class never touches Swing controls directly; it reports results via
     * the callback supplied by TunerPanel.
     */
    static final class PitchDetector {
        // Consumer<PitchResult> means "a function that accepts PitchResult and
        // returns nothing." TunerPanel provides that function in its constructor.
        private final java.util.function.Consumer<PitchResult> callback;
        private final double[] samples = new double[2048];

        PitchDetector(java.util.function.Consumer<PitchResult> callback) {
            this.callback = callback;
        }

        void analyze(byte[] bytes) {
                // RMS (root mean square) estimates the signal's loudness.
                double rms = 0;
                for (int i = 0; i < samples.length; i++) {
                    // The format is little-endian, so the low byte comes first.
                    // & 0xff prevents Java's signed byte from sign-extending.
                    int lo = bytes[i * 2] & 0xff;
                    int hi = bytes[i * 2 + 1];
                    // Join two bytes into a signed 16-bit sample, then normalize
                    // from roughly -32768..32767 into -1.0..1.0.
                    samples[i] = (short) ((hi << 8) | lo) / 32768.0;
                    rms += samples[i] * samples[i];
                }
                // Ignore room noise instead of displaying a constantly jumping
                // note while no instrument is playing.
                if (Math.sqrt(rms / samples.length) < .015) return;
                double hz = autoCorrelate(samples, PracticeMicrophone.FORMAT.getSampleRate());
                if (hz >= 35 && hz <= 2000) {
                    // Equal temperament formula. A4 is MIDI 69 at 440 Hz.
                    // log2(frequency / 440) tells us the distance in octaves;
                    // multiplying by 12 converts octaves into semitones.
                    double midiExact = 69 + 12 * (Math.log(hz / 440.0) / Math.log(2));
                    int midi = (int) Math.round(midiExact);
                    // Fractional semitone distance * 100 = cents deviation.
                    callback.accept(new PitchResult(hz, midi, (midiExact - midi) * 100));
                }
        }
        private static double autoCorrelate(double[] data, float sampleRate) {
            // Autocorrelation compares the waveform with delayed copies of
            // itself. The delay producing the best match is one pitch period.
            int minLag = (int) (sampleRate / 2000), maxLag = Math.min(data.length / 2, (int) (sampleRate / 35));
            double best = 0;
            int bestLag = -1;
            for (int lag = minLag; lag <= maxLag; lag++) {
                double sum = 0;
                // Multiply each sample by the sample "lag" positions later. A
                // periodic signal scores highest when lag equals its period.
                for (int i = 0; i < data.length - lag; i++) {
                    sum += data[i] * data[i + lag];
                }
                if (sum > best) {
                    best = sum;
                    bestLag = lag;
                }
            }
            // frequency = samples per second / samples per period.
            return bestLag > 0 ? sampleRate / bestLag : -1;
        }
    }

    // =====================================================================
    // TUNER NEEDLE DRAWING
    // =====================================================================

    /** Draws the -50 to +50 cents arc and its moving needle. */
    static final class TunerGauge extends JComponent {
        private static final long serialVersionUID = 1L;

        // TunerPanel writes the latest reading here before calling repaint().
        double cents;

        TunerGauge() {
            setPreferredSize(new Dimension(700, 260));
        }

        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            // cx/y is the pivot point of the needle. Radius shrinks when the
            // window becomes narrow, preventing the gauge from being clipped.
            int cx = getWidth() / 2;
            int y = getHeight() / 2 + 35;
            int radius = Math.min(Math.max(0, y - 12), Math.min(310, getWidth() / 3));

            g.setStroke(new BasicStroke(3f));
            g.setColor(LINE);
            g.drawArc(cx - radius, y - radius, radius * 2, radius * 2, 35, 110);

            // Add one tick every ten cents. Trigonometry converts each angle
            // into x/y endpoints on the circular arc.
            for (int i = -50; i <= 50; i += 10) {
                double angle = Math.toRadians(90 - i * 1.1);
                int x1 = cx + (int) ((radius - 14) * Math.cos(angle));
                int y1 = y - (int) ((radius - 14) * Math.sin(angle));
                int x2 = cx + (int) (radius * Math.cos(angle));
                int y2 = y - (int) (radius * Math.sin(angle));
                g.drawLine(x1, y1, x2, y2);
            }

            // Values outside the visible range remain pinned to an edge.
            double clamped = Math.max(-50, Math.min(50, cents));
            double angle = Math.toRadians(90 - clamped * 1.1);
            g.setColor(Math.abs(cents) < 5 ? TEAL : CORAL);
            g.setStroke(new BasicStroke(
                    5f,
                    BasicStroke.CAP_ROUND,
                    BasicStroke.JOIN_ROUND
            ));
            g.drawLine(cx, y, cx + (int) ((radius - 30) * Math.cos(angle)), y - (int) ((radius - 30) * Math.sin(angle)));
            g.fillOval(cx - 8, y - 8, 16, 16);
            g.dispose();
        }
    }

    // =====================================================================
    // SMALL SHARED UI HELPERS
    // These methods keep repeated Swing styling out of the screen classes.
    // =====================================================================

    private static String noteName(int midi) {
        // floorMod maps any MIDI number to one of twelve pitch classes.
        // Integer division by 12 converts MIDI number to scientific octave.
        String[] names = {"C", "C♯", "D", "E♭", "E", "F", "F♯", "G", "A♭", "A", "B♭", "B"};
        return names[Math.floorMod(midi, 12)] + (midi / 12 - 1);
    }

    private static JPanel surface(LayoutManager layout) {
        // Factory/helper method: every major surface should share the same
        // background and outline instead of repeating three setup lines.
        JPanel panel = new JPanel(layout);
        panel.setBackground(SURFACE);
        panel.setBorder(new LineBorder(LINE));
        return panel;
    }

    private static JPanel metricCard(String title, String value, String detail) {
        JPanel panel = surface(new BorderLayout(0, 10));
        // CompoundBorder applies the visible line first and padding second.
        panel.setBorder(new CompoundBorder(
                new LineBorder(LINE),
                new EmptyBorder(18, 18, 18, 18)
        ));
        panel.add(label(title.toUpperCase(Locale.ROOT), 12, Font.BOLD, MUTED), BorderLayout.NORTH);
        panel.add(label(value, 30, Font.BOLD, INK), BorderLayout.CENTER);
        panel.add(label(detail, 14, Font.BOLD, MUTED), BorderLayout.SOUTH);
        return panel;
    }
    private static JButton navButton(String text) {
        return headerButton(button(text));
    }

    private static JButton headerButton(JButton button) {
        largeButton(button);
        button.setBorder(new EmptyBorder(12, 11, 12, 11));
        return button;
    }

    private static JButton largeButton(JButton button) {
        button.setFont(button.getFont().deriveFont(Font.BOLD, 15f));
        button.setBorder(new EmptyBorder(12, 16, 12, 16));
        return button;
    }

    static JButton button(String text) {
        JButton button = new JButton(text) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color fill = getBackground().equals(SURFACE) ? DesktopTheme.surface(SURFACE) : getBackground();
                if (isEnabled() && getModel().isPressed()) fill = fill.darker();
                else if (isEnabled() && getModel().isRollover())
                    fill = getBackground().equals(SURFACE) && !DesktopTheme.isDark()
                            ? new Color(238, 243, 241) : fill.darker();
                g.setColor(fill);
                g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                g.setColor(hasFocus() || getModel().isRollover() ? TEAL
                        : DesktopTheme.isDark() ? new Color(83, 104, 105) : LINE);
                g.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 12, 12);
                g.dispose();
                super.paintComponent(graphics);
            }
        };
        button.setUI(new javax.swing.plaf.basic.BasicButtonUI());
        button.setOpaque(false);
        button.setContentAreaFilled(false);
        button.setRolloverEnabled(true);
        button.setFocusPainted(false);
        button.setBackground(SURFACE);
        button.setForeground(DesktopTheme.ink(INK));
        button.putClientProperty("koda.originalForeground", INK);
        button.setFont(new Font("Segoe UI", Font.BOLD, 13));
        button.setBorder(new EmptyBorder(9, 12, 9, 12));
        return button;
    }

    static JButton accentButton(String text, Color color) {
        // Reuse the base style before applying command emphasis.
        JButton button = button(text);
        button.setBackground(color);
        button.setForeground(Color.WHITE);
        button.putClientProperty("koda.originalForeground", Color.WHITE);
        return button;
    }

    private static JLabel label(String text, int size, int style, Color color) {
        // JLabel understands a small subset of HTML. Replacing newlines with
        // <br> gives us multiline labels without a JTextArea.
        JLabel label = new JLabel("<html>" + text.replace("\n", "<br>") + "</html>");
        label.setFont(new Font("SansSerif", style, size));
        label.setForeground(color);
        return label;
    }
}
