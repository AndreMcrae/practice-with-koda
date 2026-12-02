package com.practicewithkoda;

import java.awt.FlowLayout;
import java.net.URL;
import java.io.EOFException;
import java.io.IOException;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import javax.sound.sampled.*;
import javax.swing.*;

/** Streams the recording in small chunks so memory use stays flat. */
final class RecordingPlayback extends JPanel {
    private static final Executor AUDIO = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "koda-recording-playback");
        thread.setDaemon(true);
        return thread;
    });
    private final URL source;
    private final JButton play = new JButton("Play Recording");
    private final JButton stop = new JButton("Stop");
    private final JLabel time = new JLabel("00:00 / --:--");
    private Player player;
    private long position;
    private long length;
    private boolean cuedPaused;
    private final Timer refresh = new Timer(80, e -> updateTime());

    RecordingPlayback(URL source) {
        super(new java.awt.BorderLayout(0, 4));
        this.source = source;
        JPanel transport = new JPanel(new FlowLayout(FlowLayout.LEFT));
        transport.add(play);
        transport.add(stop);
        transport.add(time);
        add(transport, java.awt.BorderLayout.NORTH);
        stop.setEnabled(false);
        play.addActionListener(e -> toggle());
        stop.addActionListener(e -> stop());
    }

    void showScrubber(long millis) {
        setDuration(millis);
        JSlider scrubber = new JSlider(0, 10_000);
        scrubber.setValue(0);
        scrubber.getAccessibleContext().setAccessibleName("Memo playback position");
        boolean[] updating = {false};
        addPropertyChangeListener("positionMillis", e -> {
            if (scrubber.getValueIsAdjusting() || updating[0]) return;
            updating[0] = true;
            scrubber.setValue((int) Math.round(positionMillis() * 10_000.0 / Math.max(1, length)));
            updating[0] = false;
        });
        scrubber.addChangeListener(e -> {
            if (updating[0] || scrubber.getValueIsAdjusting()) return;
            updating[0] = true;
            seek(Math.round(scrubber.getValue() * length / 10_000.0));
            updating[0] = false;
        });
        add(scrubber, java.awt.BorderLayout.SOUTH);
    }

    private void toggle() {
        if (player == null) {
            start(length > 0 && position >= length ? 0 : position);
        } else {
            player.paused = !player.paused;
            play.setText(player.paused ? "Resume Recording" : "Pause Recording");
        }
    }

    void setDuration(long millis) {
        length = Math.max(0, millis);
        updateTime();
    }

    long positionMillis() { return position; }

    void seek(long millis) {
        long target = Math.max(0, length > 0 ? Math.min(millis, length) : millis);
        boolean paused = player == null ? cuedPaused : player.paused;
        cancelPlayer();
        cuedPaused = paused && target < length;
        setPosition(target);
        if (!paused && (length == 0 || target < length)) start(target);
        else {
            play.setText(paused && target < length ? "Resume Recording" : "Play Recording");
            stop.setEnabled(target != 0);
        }
    }

    private void start(long offset) {
        cuedPaused = false;
        setPosition(offset);
        player = new Player(offset);
        AUDIO.execute(player);
        stop.setEnabled(true);
        play.setText("Pause Recording");
        refresh.start();
    }

    void stop() {
        cancelPlayer();
        cuedPaused = false;
        stop.setEnabled(false);
        play.setText("Play Recording");
        setPosition(0);
    }

    private void cancelPlayer() {
        if (player != null) player.cancelled = true;
        player = null;
        refresh.stop();
    }

    private void updateTime() {
        if (player != null && player.duration > 0) {
            length = player.duration;
            setPosition(player.position);
        } else setPosition(position);
    }

    private void setPosition(long millis) {
        long previous = position;
        position = millis;
        time.setText(format(millis) + " / " + (length > 0 ? format(length) : "--:--"));
        firePropertyChange("positionMillis", previous, position);
    }

    static String format(long millis) {
        long seconds = millis / 1000;
        return "%02d:%02d".formatted(seconds / 60, seconds % 60);
    }

    static long skipTo(AudioInputStream input, long millis) throws IOException {
        var format = input.getFormat();
        long frames = Math.max(0, Math.round(millis * (double) format.getFrameRate() / 1000));
        if (input.getFrameLength() >= 0) frames = Math.min(frames, input.getFrameLength());
        long remaining = frames * format.getFrameSize();
        byte[] discard = null;
        // Keep all reads and skips frame-aligned, including on JAR-backed audio streams.
        while (remaining > 0) {
            if (Thread.currentThread().isInterrupted()) throw new java.io.InterruptedIOException();
            long skipped = input.skip(remaining);
            if (skipped == 0) {
                if (discard == null) discard = new byte[2048 * format.getFrameSize()];
                int read = input.read(discard, 0, (int) Math.min(remaining, discard.length));
                if (read <= 0) throw new EOFException("Seek is past the recording");
                skipped = read;
            }
            remaining -= skipped;
        }
        return Math.round(frames * 1000.0 / format.getFrameRate());
    }

    private final class Player implements Runnable {
        volatile boolean paused;
        volatile boolean cancelled;
        volatile long position;
        volatile long duration;
        final long offset;

        Player(long offset) {
            this.offset = offset;
            position = offset;
        }

        @Override public void run() {
            String error = null;
            if (cancelled) return;
            try (AudioInputStream input = AudioSystem.getAudioInputStream(source);
                 SourceDataLine line = AudioSystem.getSourceDataLine(input.getFormat())) {
                AudioFormat format = input.getFormat();
                duration = Math.round(input.getFrameLength() * 1000.0 / format.getFrameRate());
                if (cancelled) return;
                long start = skipTo(input, offset);
                if (cancelled) return;
                line.open(format, 8192);
                byte[] bytes = new byte[2048];
                int size = 0;
                long writtenFrames = 0;
                boolean playing = false;
                while (!cancelled) {
                    if (playing == paused) {
                        playing = !paused;
                        if (playing) line.start(); else line.stop();
                    }
                    position = start + line.getMicrosecondPosition() / 1000;
                    if (playing) {
                        if (size == 0) size = input.read(bytes);
                        if (size < 0 && line.getLongFramePosition() >= writtenFrames) break;
                        if (size > 0 && line.available() >= size) {
                            writtenFrames += line.write(bytes, 0, size) / format.getFrameSize();
                            size = 0;
                        }
                    }
                    Thread.sleep(10);
                }
                line.stop();
                line.flush();
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            } catch (Exception ex) {
                error = "Recording unavailable or audio output could not be started.";
            } finally {
                String failure = error;
                SwingUtilities.invokeLater(() -> {
                    if (player != this) return;
                    cancelPlayer();
                    play.setText("Play Recording");
                    stop.setEnabled(position > 0 || duration > 0);
                    if (duration > 0) length = duration;
                    setPosition(failure == null ? length : position);
                    if (failure != null) time.setText(failure);
                });
            }
        }
    }
}
