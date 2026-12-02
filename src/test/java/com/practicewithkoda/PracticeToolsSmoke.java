package com.practicewithkoda;

import java.awt.Component;
import java.awt.Container;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import javax.swing.JButton;
import javax.swing.SwingUtilities;
import javax.swing.JTable;
import javax.swing.JScrollPane;

/** Run main to exercise the controls without a window or microphone. */
public final class PracticeToolsSmoke {
    public static void main(String[] args) throws Exception {
        checkPracticeProgress();
        checkRecordingSeek();
        checkConcurrentMemo();
        var questions = new java.util.Random(42);
        require(MusicGlyphs.available());
        var beamImage = new java.awt.image.BufferedImage(160, 100, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        var beamGraphics = beamImage.createGraphics();
        beamGraphics.setColor(java.awt.Color.BLACK);
        MusicGlyphs.beamGroups(beamGraphics, java.util.List.of(
                new MusicGlyphs.BeamNote(0, 1, 25, 36, false),
                new MusicGlyphs.BeamNote(1, 1, 60, 42, false),
                new MusicGlyphs.BeamNote(2, 2, 95, 36, false)), 12, 50);
        beamGraphics.dispose();
        require(beamImage.getRGB(50, 79) == java.awt.Color.BLACK.getRGB());
        require(beamImage.getRGB(50, 73) == java.awt.Color.BLACK.getRGB());
        require(beamImage.getRGB(85, 79) == java.awt.Color.BLACK.getRGB());
        require(beamImage.getRGB(85, 73) == 0);
        require(ChordWheel.variants(0).contains("I  6/4") && ChordWheel.variants(7).contains("V/V"));
        var resolutions = new java.util.HashSet<String>();
        for (String key : new String[]{"C major", "C minor", "F-sharp major"}) {
            for (int slots = 4; slots <= 16; slots += 2) {
                for (int sample = 0; sample < 30; sample++) {
                    var chords = Main.ProgressionGenerator.generate(key, slots, true, true, true, true, questions);
                    require(chords.size() == slots && chords.get(slots - 2).roman().equals("V"));
                    for (int i = 0; i < chords.size(); i++) {
                        if (!chords.get(i).roman().equals("V/V")) continue;
                        var next = chords.get(i + 1);
                        require(next.roman().equals("V") || next.roman().equals("iii"));
                        int tonic = Main.ProgressionGenerator.tonic(key);
                        require(Math.floorMod(next.bassMidi(), 12) == (tonic + (next.roman().equals("V") ? 7 : 4)) % 12);
                        resolutions.add(next.roman());
                    }
                }
            }
        }
        require(resolutions.size() == 2);
        for (int i = 0; i < PartWritingPanel.Key.values().length * 3; i++) {
            var satb = PartWritingPanel.generate(questions, PartWritingPanel.Key.values()[i / 3], i % 3);
            require(satb.chords().size() == 5);
            for (int chord = 0; chord < satb.chords().size(); chord++) {
                require(PartWritingPanel.vertical(satb.chords().get(chord), satb.example()[chord]).isEmpty());
                if (chord > 0) require(PartWritingPanel.transition(satb.chords().get(chord - 1),
                        satb.chords().get(chord), satb.example()[chord - 1], satb.example()[chord]).isEmpty());
            }
        }
        for (int length : new int[]{4, 10}) for (var key : new PartWritingPanel.Key[]{PartWritingPanel.Key.C, PartWritingPanel.Key.EBM}) {
            var satb = PartWritingPanel.generate(questions, key, 2, length);
            require(satb.chords().size() == length);
            require(satb.chords().get(length - 1).label().equals(key.minor() ? "i" : "I"));
            for (int i = 0; i < length; i++) for (int pitch : satb.example()[i])
                require(key.pitchFor(key.step(pitch, satb.chords().get(i)), satb.chords().get(i)) == pitch);
        }
        var phrase = PartWritingPanel.generate(new java.util.Random(1));
        require(PartWritingPanel.transition(phrase.chords().get(0), phrase.chords().get(1),
                new int[]{48, 55, 64, 72}, new int[]{50, 57, 65, 74}).stream()
                .anyMatch(message -> message.contains("Parallel fifths")));
        for (int i = 0; i < 150; i++) {
            int melodyTime = 0;
            var melody = MelodyLibrary.choose(i % 2 == 0, 0, null, questions).notes();
            for (var note : melody) {
                require(note.ticks() == 2 || note.ticks() == 4 || note.ticks() == 8);
                require(melodyTime % 16 + note.ticks() <= 16);
                melodyTime += note.ticks();
            }
            require(melodyTime == 32 && MelodicDictationPanel.midi(7) == 72);
            var advanced = MelodyLibrary.choose(i % 2 == 0, 2, null, questions).notes();
            require(advanced.stream().mapToInt(MelodicDictationPanel.Note::ticks).sum() == 32);
            require(advanced.stream().anyMatch(note -> note.ticks() == 1));
            int offset = 0;
            for (int j = 0; j < advanced.size(); j++) {
                var note = advanced.get(j);
                require(offset % 16 + note.ticks() <= 16);
                if (note.tied()) require(j > 0 && note.pitch() == advanced.get(j - 1).pitch());
                offset += note.ticks();
            }
            var chromatic = EarTrainingSuite.degreeQuestion(69, true, java.util.List.of(1, 6, 11), questions);
            require(chromatic.audio().get(0).notes()[0] == 69 && chromatic.audio().get(0).notes()[1] == 72);
            require(java.util.List.of(70, 75, 80).contains(chromatic.audio().get(5).notes()[0]));
            var interval = EarTrainingSuite.generate(EarTrainingSuite.Mode.INTERVAL, questions);
            require(interval.audio().get(1).notes()[0] - interval.audio().get(0).notes()[0] == interval.correct() + 1);
            var degree = EarTrainingSuite.generate(EarTrainingSuite.Mode.DEGREE, questions);
            int[] major = {0, 2, 4, 5, 7, 9, 11};
            require(degree.audio().get(5).notes()[0] - degree.audio().get(0).notes()[0] == major[degree.correct()]);
            int tonic = degree.audio().get(0).notes()[0];
            require(Math.floorMod(degree.audio().get(1).notes()[0] - tonic, 12) == 5);
            require(Math.floorMod(degree.audio().get(2).notes()[0] - tonic, 12) == 7);
            require(degree.audio().get(3).notes()[0] == tonic);
            for (int difficulty = 0; difficulty < 3; difficulty++) {
                var notes = RhythmDictationPanel.generate(difficulty, questions);
                var multiBar = RhythmDictationPanel.generate(difficulty, 3, questions);
                require(multiBar.stream().mapToInt(RhythmDictationPanel.Note::ticks).sum() == 48);
                require(RhythmDictationPanel.playbackEvents(multiBar, true).stream()
                        .mapToInt(EarTrainingSuite.Event::millis).sum() == 12_000);
                require(notes.stream().mapToInt(RhythmDictationPanel.Note::ticks).sum() == 16);
                var audible = RhythmDictationPanel.audible(notes);
                var playback = RhythmDictationPanel.playbackEvents(notes, true);
                require(playback.subList(0, 4).stream().allMatch(event ->
                        event.millis() == 750 && event.gateMillis() == 85 && event.notes().length == 1 && event.percussion()));
                require(playback.get(0).notes()[0] != playback.get(1).notes()[0]);
                require(audible.stream().mapToInt(RhythmDictationPanel.Note::ticks).sum() == 16);
                if (difficulty == 0) require(notes.stream().allMatch(n -> n.ticks() >= 4 && !n.rest()));
                if (difficulty == 2) {
                    require(notes.stream().anyMatch(n -> n.ticks() == 1));
                    require(notes.stream().anyMatch(RhythmDictationPanel.Note::tiedFromPrevious));
                    require(audible.size() < notes.size());
                }
            }
        }
        for (int pitch = 0; pitch < 12; pitch++) {
            require(DroneAudio.isRecorded(pitch) == (pitch != 6 && pitch != 10));
            try (var drone = DroneAudio.stream(pitch)) {
                require(drone.getFrameLength() >= drone.getFormat().getFrameRate() * 5);
                byte[] pcm = drone.readNBytes(4096);
                require(pcm.length == 4096);
                boolean signal = false;
                for (byte sample : pcm) if (sample != 0) { signal = true; break; }
                require(signal);
            }
        }
        require(IntonationReview.measure(new byte[4096], 4096).quiet());
        for (double cents : new double[]{-35, 0, 25}) {
            byte[] pcm = new byte[4096];
            double frequency = 440 * Math.pow(2, cents / 1200);
            for (int i = 0; i < pcm.length / 2; i++) {
                int sample = (int) (14000 * Math.sin(2 * Math.PI * frequency * i / 44100));
                pcm[2 * i] = (byte) sample;
                pcm[2 * i + 1] = (byte) (sample >> 8);
            }
            require(Math.abs(IntonationReview.measure(pcm, pcm.length).cents() - cents) < 3);
        }
        SwingUtilities.invokeAndWait(() -> {
            checkMelodicEntry();
            AtomicInteger checks = new AtomicInteger();
            RhythmDictationPanel rhythm = new RhythmDictationPanel(new Main.MidiPlayer(), checks::incrementAndGet);
            require(!button(rhythm, "Check Rhythm").isEnabled());
            javax.swing.JPanel body = (javax.swing.JPanel) rhythm.getComponent(1);
            javax.swing.JPanel editor = (javax.swing.JPanel) body.getComponent(0);
            JScrollPane rhythmSheet = (JScrollPane) ((java.awt.BorderLayout) editor.getLayout())
                    .getLayoutComponent(java.awt.BorderLayout.CENTER);
            Component rhythmScore = rhythmSheet.getViewport().getView();
            rhythmScore.setSize(760, 230);
            for (int note = 0; note < 4; note++) {
                int x = 87 + note * 160;
                rhythmScore.dispatchEvent(new java.awt.event.MouseEvent(rhythmScore,
                        java.awt.event.MouseEvent.MOUSE_PRESSED, 0, 0, x, 75, 1, false,
                        java.awt.event.MouseEvent.BUTTON1));
            }
            require(button(rhythm, "Check Rhythm").isEnabled());
            button(rhythm, "Check Rhythm").doClick(0);
            require(checks.get() == 1 && !button(rhythm, "Check Rhythm").isEnabled());
            button(rhythm, "New Rhythm").doClick(0);
            require(!button(rhythm, "Check Rhythm").isEnabled());
            var toolbar = (javax.swing.JPanel) rhythm.getComponent(0);
            var measureCount = (javax.swing.JSpinner) java.util.Arrays.stream(toolbar.getComponents())
                    .filter(component -> component instanceof javax.swing.JSpinner).findFirst().orElseThrow();
            measureCount.setValue(2);
            for (int note = 0; note < 8; note++) {
                rhythmScore.dispatchEvent(new java.awt.event.MouseEvent(rhythmScore,
                        java.awt.event.MouseEvent.MOUSE_PRESSED, 0, 0, 87 + note * 80, 75,
                        1, false, java.awt.event.MouseEvent.BUTTON1));
                require(button(rhythm, "Check Rhythm").isEnabled() == (note == 7));
            }
            measureCount.setValue(8);
            require(!button(rhythm, "Check Rhythm").isEnabled() && rhythmScore.getPreferredSize().width > 760);
            measureCount.setValue(1);
            var rhythmEntry = (javax.swing.JComponent) rhythmScore;
            for (int beat = 0; beat < 4; beat++) {
                keyAction(rhythmEntry, "ENTER");
                keyAction(rhythmEntry, "RIGHT");
            }
            require(button(rhythm, "Check Rhythm").isEnabled());
            keyAction(rhythmEntry, "LEFT");
            keyAction(rhythmEntry, "DELETE");
            require(!button(rhythm, "Check Rhythm").isEnabled());
            require(KodaPortrait.home().getIcon() != null && KodaPortrait.home().getIcon().getIconHeight() == 180);
            var tunerPortrait = (javax.swing.ImageIcon) KodaPortrait.listening(252).getIcon();
            require(tunerPortrait.getIconHeight() == 252 && "Koda listening".equals(tunerPortrait.getDescription()));
            var portraitImage = (java.awt.image.MultiResolutionImage) tunerPortrait.getImage();
            require(portraitImage.getResolutionVariant(tunerPortrait.getIconWidth() * 2, 504).getHeight(null) == 504);
            require(portraitImage.getResolutionVariant(tunerPortrait.getIconWidth() * 1.25, 315).getHeight(null) == 315);
            var harmonic = new Main.EarTrainingPanel(() -> {}, null);
            JButton chordInput = button(harmonic, "Choose");
            JButton solution = button(harmonic, "Show Solution");
            solution.doClick(0);
            require(solution.getText().equals("Hide Solution") && button(harmonic, "Choose") == chordInput);
            solution.doClick(0);
            require(solution.getText().equals("Show Solution"));
            Main.StaffPanel staff = new Main.StaffPanel();
            staff.setSize(800, 350);
            staff.progression = java.util.List.of(new Main.Chord("I", "", 40, new int[]{60, 62, 67}));
            staff.reveal = true;
            var image = new java.awt.image.BufferedImage(800, 350, java.awt.image.BufferedImage.TYPE_INT_RGB);
            var graphics = image.createGraphics();
            staff.paint(graphics);
            graphics.dispose();
            int chordCenter = 481;
            int bassLedger = Main.StaffPanel.BASS + 60;
            require(image.getRGB(chordCenter - 10, Main.StaffPanel.TREBLE + 60) != java.awt.Color.WHITE.getRGB());
            require(image.getRGB(chordCenter - 10, bassLedger) != java.awt.Color.WHITE.getRGB());
            var point = new java.awt.Point(chordCenter + 50, bassLedger + 1);
            require(staff.previewAt(point) == null);
            staff.reveal = false;
            require(staff.previewAt(new java.awt.Point(chordCenter, 100)) == null);
            var preview = staff.previewAt(point);
            require(preview != null && preview.x() == chordCenter && preview.y() == bassLedger && !preview.stemUp());
            staff.dispatchEvent(new java.awt.event.MouseEvent(staff, java.awt.event.MouseEvent.MOUSE_MOVED,
                    0, 0, point.x, point.y, 0, false));
            graphics = image.createGraphics();
            staff.paint(graphics);
            graphics.dispose();
            require(image.getRGB(chordCenter - 10, bassLedger) != java.awt.Color.WHITE.getRGB());
            require(staff.bassFeedback().isEmpty());
            staff.dispatchEvent(new java.awt.event.MouseEvent(staff, java.awt.event.MouseEvent.MOUSE_PRESSED,
                    0, 0, point.x, point.y, 1, false, java.awt.event.MouseEvent.BUTTON1));
            require(staff.bassFeedback().contains("1/1 correct"));
            staff.dispatchEvent(new java.awt.event.MouseEvent(staff, java.awt.event.MouseEvent.MOUSE_PRESSED,
                    0, 0, chordCenter, bassLedger, 1, false, java.awt.event.MouseEvent.BUTTON3));
            require(staff.bassFeedback().isEmpty());
        });
        Path data = Files.createTempDirectory(Path.of("."), "koda-smoke-");
        Path file = data.resolve("practice.properties");
        Path recording = null;
        try {
            PracticeLog log = new PracticeLog(file);
            LocalDate demoDate = LocalDate.of(2026, 12, 1);
            for (int weekday = 0; weekday < 7; weekday++) {
                LocalDate today = demoDate.plusDays(weekday);
                var sampleRows = SessionReview.entries(log, true, today);
                require(sampleRows.stream().allMatch(SessionReview.Entry::demo));
                require(sampleRows.stream().noneMatch(row -> row.toString().contains("Demo")));
                require(sampleRows.stream().filter(row -> row.session().recording() != null).count() == 1);
                var dates = sampleRows.stream().map(row -> row.session().localDate()).toList();
                for (int day = 0; day < 7; day++) require(dates.contains(today.minusDays(day)));
                var weeks = dates.stream().map(PracticeLog::week).distinct().toList();
                require(weeks.size() == 10 && weeks.contains(PracticeLog.week(today).minusWeeks(9)));
                require(SessionReview.entries(log, false, today).isEmpty());
            }
            require(log.values.isEmpty() && DemoSessions.violinRecording() != null);
            var violin = IntonationReview.analyze(DemoSessions.violinRecording());
            require(violin.total() > 17 && violin.total() < 19 && violin.pitched() > 5);
            SwingUtilities.invokeAndWait(() -> {
                var demo = new java.util.concurrent.atomic.AtomicBoolean(true);
                var chart = log.chart(demo::get);
                chart.setSize(620, 220);
                var image = new java.awt.image.BufferedImage(620, 220, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                var graphics = image.createGraphics();
                chart.paint(graphics);
                var hover = new java.awt.event.MouseEvent(chart, java.awt.event.MouseEvent.MOUSE_MOVED,
                        0, 0, 594, 100, 0, false);
                require(chart.getToolTipText(hover).endsWith("44 min"));
                demo.set(false);
                chart.paint(graphics);
                graphics.dispose();
                require(!chart.getToolTipText(hover).contains("demo") && log.values.isEmpty());
            });
            log.values.setProperty("ear.goal." + LocalDate.now(), "3");
            LocalDate monday = PracticeLog.week(LocalDate.of(2026, 11, 29));
            log.values.setProperty("week." + monday, "300000");
            SwingUtilities.invokeAndWait(() -> {
                var opened = new java.util.ArrayList<EarTrainingSuite.Mode>();
                RoutinePanel routine = new RoutinePanel(log, () -> {}, opened::add);
                JButton headerClock = new JButton();
                routine.bindHeader(headerClock);
                require(!headerClock.isVisible());
                JTable table = (JTable) ((JScrollPane) routine.getComponent(1)).getViewport().getView();
                table.setValueAt("Open strings", 0, 0);
                table.setValueAt(5, 0, 1);
                table.setValueAt(0, 0, 2);
                button(routine, "Add Block").doClick(0);
                table.setValueAt("Scales", 1, 0);
                table.setValueAt(EarTrainingSuite.Mode.DEGREE, 1, 3);
                button(routine, "Start Routine").doClick(0);
                require(opened.isEmpty());
                require(headerClock.isVisible() && headerClock.getText().contains("05:00"));
                button(routine, "Skip").doClick(0);
                require(opened.equals(java.util.List.of(EarTrainingSuite.Mode.DEGREE)));
                require(!button(routine, "Start Routine").isEnabled());
                button(routine, "Skip").doClick(0);
                require(button(routine, "Start Routine").isEnabled());
                require(!headerClock.isVisible());
            });
            PracticeLog reloaded = new PracticeLog(file);
            require(EarTrainingSuite.Mode.DEGREE.name().equals(reloaded.values.getProperty("routine.1.exercise")));
            reloaded.remember(null, "metro.tempo", 132);
            require(new PracticeLog(file).setting("metro.tempo", 80, 30, 300) == 132);
            require("3".equals(reloaded.values.getProperty("ear.goal." + LocalDate.now())));
            require("Scales".equals(reloaded.values.getProperty("routine.1.name")));
            require(reloaded.millis(monday) == 300000 && monday.equals(LocalDate.of(2026, 11, 23)));
            SwingUtilities.invokeAndWait(() -> {
                AtomicLong time = new AtomicLong();
                Main.PracticeTimer practice = new Main.PracticeTimer(time::get);
                practice.start();
                time.addAndGet(1_000);
                practice.switchPiece("Scales");
                time.addAndGet(2_000);
                practice.togglePause();
                time.addAndGet(90_000);
                practice.switchPiece("Etude");
                practice.togglePause();
                time.addAndGet(3_000);
                practice.switchPiece(" scales ");
                time.addAndGet(4_000);
                var measured = practice.snapshot();
                practice.end();
                require(measured.activeMillis() == 10_000 && measured.pieces().equals(
                        java.util.Map.of("Unassigned", 1_000L, "Scales", 6_000L, "Etude", 3_000L)));
                var sunday = monday.plusDays(6).atTime(23, 59).atZone(java.time.ZoneId.systemDefault()).toInstant();
                var session = new PracticeLog.Session(measured.id(), sunday, measured.activeMillis(), measured.pieces(), "");
                require(reloaded.saveSession(null, session));
                require(reloaded.millis(monday) == 310_000 && reloaded.millis(monday.plusWeeks(1)) == 0);
                require(reloaded.saveSession(null, new PracticeLog.Session(session.id(), sunday,
                        session.activeMillis(), session.pieces(), "Slow bow changes")));
                require(reloaded.millis(monday) == 310_000);
            });
            PracticeLog afterReview = new PracticeLog(file);
            require(afterReview.sessions().size() == 1
                    && afterReview.sessions().get(0).reflection().equals("Slow bow changes"));
            var original = afterReview.sessions().get(0);
            require(original.recording() == null);
            recording = afterReview.recordingPath(original.id());
            var wav = new PracticeMicrophone.Wav(recording);
            wav.write(new byte[88200], 88200);
            require(wav.finish());
            try (var audio = javax.sound.sampled.AudioSystem.getAudioInputStream(recording.toFile())) {
                require(audio.getFrameLength() == 44100);
                require(audio.getFormat().matches(PracticeMicrophone.FORMAT));
            }
            require(afterReview.saveSession(null, new PracticeLog.Session(original.id(), original.endedAt(),
                    original.activeMillis(), original.pieces(), original.reflection(), original.id() + ".wav")));
            var withAudio = new PracticeLog(file);
            require(withAudio.sessions().size() == 1
                    && withAudio.sessions().get(0).recording().equals(recording.getFileName().toString()));
        } finally {
            if (recording != null) {
                Files.deleteIfExists(recording);
                Files.deleteIfExists(recording.getParent());
            }
            Files.deleteIfExists(file);
            Files.deleteIfExists(data);
        }
        SwingUtilities.invokeAndWait(() -> {
            AtomicLong clock = new AtomicLong();
            AtomicInteger chimes = new AtomicInteger();
            PomodoroPanel pomodoro = new PomodoroPanel(() -> {}, clock::get, chimes::incrementAndGet);
            button(pomodoro, "Start").doClick(0);
            button(pomodoro, "Pause").doClick(0);
            clock.addAndGet(TimeUnit.MINUTES.toNanos(25));
            button(pomodoro, "Resume").doClick(0);
            require(chimes.get() == 0);
            clock.addAndGet(TimeUnit.MINUTES.toNanos(25));
            button(pomodoro, "Pause").doClick(0);
            require(chimes.get() == 1);
            button(pomodoro, "Resume").doClick(0);
            clock.addAndGet(TimeUnit.MINUTES.toNanos(5));
            button(pomodoro, "Pause").doClick(0);
            require(chimes.get() == 2 && button(pomodoro, "Start").isEnabled());
            button(pomodoro, "Start").doClick(0);
            button(pomodoro, "Skip").doClick(0);
            button(pomodoro, "Reset").doClick(0);
            require(chimes.get() == 2 && button(pomodoro, "Start").isEnabled());
        });
        MetronomePanel metronome = new MetronomePanel(() -> {});
        SwingUtilities.invokeAndWait(() -> button(metronome, "Start").doClick(0));
        Thread.sleep(900);
        SwingUtilities.invokeAndWait(() -> {
            button(metronome, "Stop").doClick(0);
            require(button(metronome, "Start").isEnabled());
        });
        System.out.println("Practice tools smoke checks passed.");
    }

    private static void checkConcurrentMemo() throws Exception {
        Path folder = Files.createTempDirectory(Path.of("."), "koda-memo-smoke-");
        Path index = folder.resolve("practice.properties");
        var log = new PracticeLog(index);
        var sessionId = java.util.UUID.randomUUID();
        var memoId = java.util.UUID.randomUUID();
        Path recording = log.recordingPath(sessionId);
        Path memo = log.memoPath(memoId);
        var opens = new AtomicInteger();
        var closes = new AtomicInteger();
        var reads = new AtomicInteger();
        var input = (javax.sound.sampled.TargetDataLine) java.lang.reflect.Proxy.newProxyInstance(
                PracticeToolsSmoke.class.getClassLoader(), new Class<?>[]{javax.sound.sampled.TargetDataLine.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "open" -> { opens.incrementAndGet(); yield null; }
                    case "close" -> { closes.incrementAndGet(); yield null; }
                    case "available" -> 4096;
                    case "read" -> { reads.incrementAndGet(); yield args[2]; }
                    default -> null;
                });
        var microphone = new PracticeMicrophone(() -> input);
        try {
            var mainStarted = new java.util.concurrent.CompletableFuture<Void>();
            var memoStarted = new java.util.concurrent.CompletableFuture<Void>();
            var memoFinished = new java.util.concurrent.CompletableFuture<Long>();
            var mainFinished = new java.util.concurrent.CompletableFuture<Boolean>();
            java.util.function.Consumer<String> error = message -> {
                var failure = new AssertionError(message);
                mainStarted.completeExceptionally(failure);
                memoStarted.completeExceptionally(failure);
                memoFinished.completeExceptionally(failure);
                mainFinished.completeExceptionally(failure);
            };
            microphone.startRecording(recording, () -> mainStarted.complete(null), error);
            mainStarted.get(3, java.util.concurrent.TimeUnit.SECONDS);
            microphone.startMemo(memo, () -> memoStarted.complete(null), error);
            memoStarted.get(3, java.util.concurrent.TimeUnit.SECONDS);
            awaitMicrophoneFrames(reads);
            microphone.finishMemo(memoFinished::complete, error);
            long millis = memoFinished.get(3, java.util.concurrent.TimeUnit.SECONDS);
            require(millis > 0 && opens.get() == 1 && closes.get() == 0 && !Files.exists(recording));
            awaitMicrophoneFrames(reads);
            microphone.finish(mainFinished::complete, error);
            require(mainFinished.get(3, java.util.concurrent.TimeUnit.SECONDS) && closes.get() == 1);
            try (var audio = javax.sound.sampled.AudioSystem.getAudioInputStream(memo.toFile())) {
                require(PracticeMicrophone.FORMAT.matches(audio.getFormat()));
            }
            require(Files.size(recording) > Files.size(memo));
            var saved = new PracticeLog.Memo(memoId, java.time.Instant.now(), millis, sessionId);
            require(log.saveMemo(null, saved));
            var reloaded = new PracticeLog(index);
            require(reloaded.memos().equals(java.util.List.of(saved)) && reloaded.sessions().isEmpty());
        } finally {
            var stopped = new java.util.concurrent.CountDownLatch(2);
            microphone.finishMemo(ignored -> stopped.countDown(), ignored -> {});
            microphone.finish(ignored -> stopped.countDown(), ignored -> {});
            stopped.await(3, java.util.concurrent.TimeUnit.SECONDS);
            Files.deleteIfExists(memo);
            Files.deleteIfExists(recording);
            Files.deleteIfExists(memo.getParent());
            Files.deleteIfExists(recording.getParent());
            Files.deleteIfExists(index);
            Files.deleteIfExists(folder);
        }
    }

    private static void awaitMicrophoneFrames(AtomicInteger reads) throws InterruptedException {
        int target = reads.get() + 4;
        long deadline = System.nanoTime() + 2_000_000_000L;
        while (reads.get() < target && System.nanoTime() < deadline) Thread.sleep(10);
        require(reads.get() >= target);
    }


    private static void checkRecordingSeek() throws Exception {
        byte[] pcm = new byte[20];
        for (int frame = 0; frame < 10; frame++) pcm[frame * 2] = (byte) frame;
        var format = new javax.sound.sampled.AudioFormat(10, 16, 1, true, false);
        try (var audio = new javax.sound.sampled.AudioInputStream(new java.io.ByteArrayInputStream(pcm), format, 10)) {
            require(RecordingPlayback.skipTo(audio, 600) == 600);
            require(audio.readNBytes(2)[0] == 6);
        }
        SwingUtilities.invokeAndWait(() -> {
            var seeks = new java.util.ArrayList<Long>();
            var timeline = new IntonationReview.Timeline(seeks::add);
            timeline.setSize(509, 50);
            timeline.setResult(new IntonationReview.Analysis(
                    java.util.List.of(new IntonationReview.Frame(60, 42, false)), 60, 60, 0));
            timeline.dispatchEvent(new java.awt.event.MouseEvent(timeline, java.awt.event.MouseEvent.MOUSE_PRESSED,
                    0, 0, 4, 15, 1, false, java.awt.event.MouseEvent.BUTTON1));
            timeline.dispatchEvent(new java.awt.event.MouseEvent(timeline, java.awt.event.MouseEvent.MOUSE_DRAGGED,
                    0, java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 254, 15, 0, false, java.awt.event.MouseEvent.NOBUTTON));
            require(seeks.isEmpty());
            timeline.dispatchEvent(new java.awt.event.MouseEvent(timeline, java.awt.event.MouseEvent.MOUSE_RELEASED,
                    0, 0, 254, 15, 1, false, java.awt.event.MouseEvent.BUTTON1));
            require(seeks.equals(java.util.List.of(30_000L)));
            keyAction(timeline, "RIGHT");
            keyAction(timeline, "END");
            require(seeks.equals(java.util.List.of(30_000L, 35_000L, 60_000L)));
            timeline.setResult(new IntonationReview.Analysis(
                    java.util.List.of(new IntonationReview.Frame(1531, 42, false)), 1531, 1531, 0));
            timeline.setPlayhead(700_000);
            for (int i = 0; i < 12; i++) timeline.zoom(.5, timeline.anchor(), .5);
            require(timeline.timeAt(4) == 699_000 && timeline.timeAt(504) == 701_000);
            timeline.panTo(1_531_000);
            timeline.setPlayhead(500);
            require(timeline.timeAt(504) == 1_531_000 && seeks.size() == 3);
            timeline.setFollow(true);
            require(timeline.timeAt(4) == 0 && timeline.timeAt(504) == 2000);
        });
    }

    private static void checkPracticeProgress() {
        LocalDate today = LocalDate.of(2026, 12, 1);
        var previous = java.util.List.of(
                practiceOn(today.minusDays(5), 3_600_000),
                practiceOn(today.minusDays(4), 3_600_000),
                practiceOn(today.minusDays(3), 3_600_000),
                practiceOn(today.minusDays(1), 1),
                practiceOn(today.minusDays(1), 24),
                practiceOn(today, 0));
        var before = PracticeProgress.summarize(previous, today);
        require(before.current() == 1 && before.longest() == 3 && !before.practicedToday());
        require(PracticeProgress.Badge.FIRST.earned(before) && PracticeProgress.Badge.THREE.earned(before));
        require(PracticeProgress.Badge.HOUR.earned(before) && !PracticeProgress.Badge.TEN_HOURS.earned(before));
        require(PracticeProgress.summarize(previous, today.plusDays(1)).current() == 0);
        var backdated = new java.util.ArrayList<>(previous);
        backdated.add(practiceOn(today.minusDays(2), 1));
        var merged = PracticeProgress.summarize(backdated, today);
        require(merged.current() == 5 && merged.longest() == 5);
        backdated.add(practiceOn(today, 1));
        var after = PracticeProgress.summarize(backdated, today);
        require(after.current() == 6 && after.practicedToday());
        var time = java.time.LocalTime.of(18, 0);
        require(!PracticeProgress.reminderDue(today.atTime(time.minusMinutes(1)), time, null, true, false, before));
        require(PracticeProgress.reminderDue(today.atTime(time), time, today.minusDays(1), true, false, before));
        require(!PracticeProgress.reminderDue(today.atTime(time), time, today, true, false, before));
        require(!PracticeProgress.reminderDue(today.atTime(time), time, null, false, false, before));
        require(!PracticeProgress.reminderDue(today.atTime(time), time, null, true, true, before));
        require(!PracticeProgress.reminderDue(today.atTime(time), time, null, true, false, after));
    }

    private static PracticeLog.Session practiceOn(LocalDate date, long millis) {
        return new PracticeLog.Session(java.util.UUID.randomUUID(),
                date.atTime(12, 0).atZone(java.time.ZoneId.systemDefault()).toInstant(),
                millis, java.util.Map.of(), "");
    }

    private static void checkMelodicEntry() {
        AtomicInteger checks = new AtomicInteger();
        MelodicDictationPanel editor = new MelodicDictationPanel(new Main.MidiPlayer(), checks::incrementAndGet);
        javax.swing.JPanel body = (javax.swing.JPanel) editor.getComponent(0);
        Component score = ((java.awt.BorderLayout) body.getLayout()).getLayoutComponent(java.awt.BorderLayout.CENTER);
        score.setSize(810, 300);
        for (int tick = 0; tick < 32; tick += 4) {
            int x = 103 + (int) ((tick + .65) * (810 - 103 - 20) / 32);
            score.dispatchEvent(new java.awt.event.MouseEvent(score, java.awt.event.MouseEvent.MOUSE_MOVED,
                    0, 0, x, 114, 0, false));
            score.dispatchEvent(new java.awt.event.MouseEvent(score, java.awt.event.MouseEvent.MOUSE_PRESSED,
                    0, 0, x, 114, 1, false, java.awt.event.MouseEvent.BUTTON1));
        }
        require(button(editor, "Check Melody").isEnabled());
        button(editor, "Check Melody").doClick(0);
        require(checks.get() == 1 && !button(editor, "Check Melody").isEnabled());
    }

    private static JButton button(Container panel, String text) {
        for (Component child : panel.getComponents()) {
            if (child instanceof JButton button && text.equals(button.getText())) return button;
            if (child instanceof Container container) {
                JButton match = button(container, text);
                if (match != null) return match;
            }
        }
        return null;
    }

    private static void keyAction(javax.swing.JComponent staff, String key) {
        staff.getActionMap().get(key).actionPerformed(new java.awt.event.ActionEvent(staff, 0, key));
    }

    private static void require(boolean condition) {
        if (!condition) throw new AssertionError("Unexpected practice tool state");
    }
}
