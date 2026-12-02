package com.practicewithkoda;

import java.awt.*;
import java.net.MalformedURLException;
import java.time.Instant;
import java.util.UUID;
import java.util.function.Supplier;
import javax.swing.*;

final class VoiceMemosPanel extends JPanel {
    private enum State { IDLE, STARTING, RECORDING, SAVING }
    private final PracticeLog log;
    private final PracticeMicrophone microphone;
    private final Supplier<UUID> session;
    private final JButton record = Main.button("Record");
    private final JButton save = Main.button("Stop & Save");
    private final JLabel status = new JLabel("Ready");
    private final DefaultListModel<PracticeLog.Memo> library = new DefaultListModel<>();
    private final JList<PracticeLog.Memo> list = new JList<>(library);
    private final JPanel transport = new JPanel(new BorderLayout());
    private long started;
    private final Timer elapsed = new Timer(200, e -> status.setText("Recording  " +
            RecordingPlayback.format((System.nanoTime() - started) / 1_000_000)));
    private RecordingPlayback playback;
    private State state = State.IDLE;
    private UUID memoId, linkedSession;
    private Instant created;
    private Runnable afterSave;
    private String error;

    VoiceMemosPanel(PracticeLog log, PracticeMicrophone microphone, Supplier<UUID> session) {
        super(new BorderLayout(0, 10));
        this.log = log;
        this.microphone = microphone;
        this.session = session;
        var top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        top.add(new JLabel("Voice Memos"));
        top.add(record);
        top.add(save);
        top.add(status);
        add(top, BorderLayout.NORTH);
        add(new JScrollPane(list), BorderLayout.CENTER);
        var bottom = new JPanel(new BorderLayout(0, 6));
        bottom.add(transport, BorderLayout.CENTER);
        bottom.add(new JLabel("Use headphones to keep memo playback out of the practice recording."),
                BorderLayout.SOUTH);
        add(bottom, BorderLayout.SOUTH);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) showSelection(); });
        record.addActionListener(e -> start());
        save.addActionListener(e -> finish());
        load(null);
        controls();
    }

    private void load(UUID selected) {
        library.clear();
        log.memos().forEach(library::addElement);
        for (int i = 0; i < library.size(); i++) {
            if (library.get(i).id().equals(selected)) {
                list.setSelectedIndex(i);
                return;
            }
        }
        if (!library.isEmpty()) list.setSelectedIndex(0);
    }

    void stopPlayback() { if (playback != null) playback.stop(); }

    private void showSelection() {
        stopPlayback();
        transport.removeAll();
        playback = list.getSelectedValue() == null ? null : player(log, list.getSelectedValue());
        transport.add(playback == null ? new JLabel("No memo selected") : playback, BorderLayout.CENTER);
        DesktopTheme.recolor(transport);
        transport.revalidate();
        transport.repaint();
    }

    private void start() {
        if (state != State.IDLE) return;
        stopPlayback();
        memoId = UUID.randomUUID();
        linkedSession = session.get();
        created = Instant.now();
        error = null;
        state = State.STARTING;
        status.setText("Opening microphone...");
        controls();
        microphone.startMemo(log.memoPath(memoId), () -> {
            if (state != State.STARTING) return;
            state = State.RECORDING;
            started = System.nanoTime();
            status.setText("Recording  00:00");
            elapsed.start();
            controls();
        }, this::captureFailed);
    }

    private void captureFailed(String message) {
        error = message;
        if (state != State.SAVING) done(message);
    }

    private void finish() {
        if (state != State.RECORDING && state != State.STARTING) return;
        state = State.SAVING;
        elapsed.stop();
        status.setText("Saving memo...");
        controls();
        microphone.finishMemo(millis -> {
            if (millis > 0) {
                if (log.saveMemo(this, new PracticeLog.Memo(memoId, created, millis, linkedSession))) {
                    load(memoId);
                    done("Memo saved");
                } else done("Memo file saved but not indexed: " + log.memoPath(memoId));
            } else done(error == null ? "No audio recorded" : error);
        }, this::captureFailed);
    }

    void finishForExit(Runnable callback) {
        stopPlayback();
        if (state == State.IDLE) callback.run();
        else {
            afterSave = callback;
            finish();
        }
    }

    private void done(String message) {
        elapsed.stop();
        state = State.IDLE;
        status.setText(message);
        controls();
        Runnable next = afterSave;
        afterSave = null;
        if (next != null) next.run();
    }

    boolean busy() { return state != State.IDLE; }

    private void controls() {
        record.setEnabled(state == State.IDLE);
        save.setEnabled(state == State.RECORDING);
        list.setEnabled(state == State.IDLE);
        transport.setVisible(state == State.IDLE);
        firePropertyChange("memoBusy", null, busy());
    }

    private static RecordingPlayback player(PracticeLog log, PracticeLog.Memo memo) {
        try {
            var playback = new RecordingPlayback(log.memoPath(memo.id()).toUri().toURL());
            playback.showScrubber(memo.millis());
            return playback;
        } catch (MalformedURLException ex) {
            throw new IllegalArgumentException("Invalid memo path", ex);
        }
    }

    static void showLinked(Component owner, PracticeLog log, UUID id) {
        var items = log.memos().stream().filter(memo -> id.equals(memo.sessionId())).toArray(PracticeLog.Memo[]::new);
        if (items.length == 0) return;
        var picker = new JComboBox<>(items);
        var panel = new JPanel(new BorderLayout(0, 8));
        panel.add(picker, BorderLayout.NORTH);
        var playbackBox = new JPanel(new BorderLayout());
        panel.add(playbackBox, BorderLayout.CENTER);
        RecordingPlayback[] current = {null};
        Runnable select = () -> {
            if (current[0] != null) current[0].stop();
            playbackBox.removeAll();
            current[0] = player(log, items[picker.getSelectedIndex()]);
            playbackBox.add(current[0], BorderLayout.CENTER);
            DesktopTheme.recolor(panel);
            playbackBox.revalidate();
            playbackBox.repaint();
        };
        picker.addActionListener(e -> select.run());
        select.run();
        try { JOptionPane.showMessageDialog(owner, panel, "Voice Memos", JOptionPane.PLAIN_MESSAGE); }
        finally { current[0].stop(); }
    }
}
