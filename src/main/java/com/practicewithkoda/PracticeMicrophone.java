package com.practicewithkoda;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.*;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import javax.sound.sampled.*;
import javax.swing.SwingUtilities;

/** The audio worker owns the input line and both consumers of its PCM. */
final class PracticeMicrophone {
    static final AudioFormat FORMAT = new AudioFormat(44100, 16, 1, true, false);
    private final java.util.concurrent.ScheduledExecutorService worker =
            Executors.newSingleThreadScheduledExecutor(task -> {
                Thread thread = new Thread(task, "koda-microphone");
                thread.setDaemon(true);
                return thread;
            });
    private final byte[] buffer = new byte[4096];
    private final Input input;
    private TargetDataLine line;
    private Consumer<byte[]> tuner;
    private Consumer<String> tunerError;
    private Consumer<String> recordingError;
    private Wav recording;
    private Wav memo;
    private Consumer<String> memoError;
    private boolean paused;

    @FunctionalInterface
    interface Input { TargetDataLine create() throws LineUnavailableException; }

    PracticeMicrophone() {
        this(() -> (TargetDataLine) AudioSystem.getLine(new DataLine.Info(TargetDataLine.class, FORMAT)));
    }

    PracticeMicrophone(Input input) {
        this.input = input;
        worker.scheduleWithFixedDelay(this::capture, 0, 10, TimeUnit.MILLISECONDS);
    }

    void listen(Consumer<byte[]> samples, Consumer<String> error) {
        worker.execute(() -> {
            try {
                open();
                tuner = samples;
                tunerError = error;
            } catch (LineUnavailableException | RuntimeException ex) {
                notifyError(error, "Microphone unavailable");
            }
        });
    }

    void stopListening() {
        worker.execute(() -> {
            tuner = null;
            tunerError = null;
            closeIfIdle();
        });
    }

    void startRecording(Path destination, Runnable started, Consumer<String> error) {
        worker.execute(() -> {
            try {
                open();
                recording = new Wav(destination);
                recordingError = error;
                paused = false;
                SwingUtilities.invokeLater(started);
            } catch (IOException | LineUnavailableException | RuntimeException ex) {
                failRecording();
                notifyError(error, "Could not start recording: " + ex.getMessage());
            }
        });
    }

    void setPaused(boolean value) {
        worker.execute(() -> {
            paused = value;
        });
    }

    void startMemo(Path destination, Runnable started, Consumer<String> error) {
        worker.execute(() -> {
            if (memo != null) {
                notifyError(error, "A memo is already recording.");
                return;
            }
            try {
                open();
                memo = new Wav(destination);
                memoError = error;
                SwingUtilities.invokeLater(started);
            } catch (IOException | LineUnavailableException | RuntimeException ex) {
                closeIfIdle();
                notifyError(error, "Could not start memo: " + ex.getMessage());
            }
        });
    }

    void finishMemo(java.util.function.LongConsumer done, Consumer<String> error) {
        worker.execute(() -> {
            long millis = 0;
            if (memo != null) {
                try {
                    if (memo.finish()) millis = memo.millis();
                } catch (IOException ex) {
                    memo.discard();
                    notifyError(error, "Could not save memo: " + ex.getMessage());
                } finally {
                    memo = null;
                    memoError = null;
                }
            }
            closeIfIdle();
            long result = millis;
            SwingUtilities.invokeLater(() -> done.accept(result));
        });
    }

    void finish(Consumer<Boolean> done, Consumer<String> error) {
        worker.execute(() -> {
            boolean saved = false;
            if (recording != null) {
                try {
                    saved = recording.finish();
                } catch (IOException ex) {
                    notifyError(error, "Could not save recording: " + ex.getMessage());
                    recording.discard();
                } finally {
                    recording = null;
                    recordingError = null;
                }
            }
            closeIfIdle();
            boolean result = saved;
            SwingUtilities.invokeLater(() -> done.accept(result));
        });
    }

    private void open() throws LineUnavailableException {
        if (line != null) return;
        TargetDataLine candidate = input.create();
        try {
            candidate.open(FORMAT, 8192);
            candidate.start();
            line = candidate;
        } catch (LineUnavailableException | RuntimeException ex) {
            candidate.close();
            throw ex;
        }
    }

    private void capture() {
        if (line == null) return;
        int size;
        try {
            if (line.available() < buffer.length) return;
            size = line.read(buffer, 0, buffer.length);
        } catch (RuntimeException ex) {
            notifyError(tunerError, "Microphone disconnected");
            notifyError(recordingError, "Microphone disconnected. Recording stopped.");
            notifyError(memoError, "Microphone disconnected. Memo stopped.");
            tuner = null;
            tunerError = null;
            failMemo();
            failRecording();
            return;
        }
        if (size <= 0) return;
        if (recording != null && !paused) {
            try {
                recording.write(buffer, size);
            } catch (IOException ex) {
                notifyError(recordingError, "Recording stopped: " + ex.getMessage());
                failRecording();
            }
        }
        if (memo != null) {
            try { memo.write(buffer, size); }
            catch (IOException ex) {
                notifyError(memoError, "Memo stopped: " + ex.getMessage());
                failMemo();
            }
        }
        if (tuner != null && size == buffer.length) tuner.accept(buffer);
    }

    private void failRecording() {
        if (recording != null) recording.discard();
        recording = null;
        recordingError = null;
        closeIfIdle();
    }

    private void closeIfIdle() {
        if (line != null && tuner == null && recording == null && memo == null) {
            line.close();
            line = null;
        }
    }

    private void failMemo() {
        if (memo != null) memo.discard();
        memo = null;
        memoError = null;
        closeIfIdle();
    }

    private static void notifyError(Consumer<String> callback, String message) {
        if (callback != null) SwingUtilities.invokeLater(() -> callback.accept(message));
    }

    static final class Wav {
        private final Path destination;
        private final Path temp;
        private final RandomAccessFile file;
        private long bytes;

        long millis() { return bytes == 0 ? 0 : Math.max(1, Math.round(bytes * 1000.0 / 88_200)); }

        Wav(Path destination) throws IOException {
            this.destination = destination;
            Files.createDirectories(destination.getParent());
            temp = Files.createTempFile(destination.getParent(), "recording-", ".tmp");
            try {
                file = new RandomAccessFile(temp.toFile(), "rw");
            } catch (IOException ex) {
                Files.deleteIfExists(temp);
                throw ex;
            }
            file.seek(44);
        }

        void write(byte[] pcm, int size) throws IOException {
            if (bytes + size > 0xffff_ffffL - 36) throw new IOException("Recording reached the WAV size limit");
            file.write(pcm, 0, size);
            bytes += size;
        }

        boolean finish() throws IOException {
            if (bytes == 0) {
                file.close();
                Files.deleteIfExists(temp);
                return false;
            }
            try (file) {
                file.seek(0);
                file.writeBytes("RIFF");
                littleEndian(bytes + 36, 4);
                file.writeBytes("WAVEfmt ");
                littleEndian(16, 4);
                littleEndian(1, 2);
                littleEndian(1, 2);
                littleEndian(44100, 4);
                littleEndian(88200, 4);
                littleEndian(2, 2);
                littleEndian(16, 2);
                file.writeBytes("data");
                littleEndian(bytes, 4);
            }
            Files.move(temp, destination);
            return true;
        }

        private void littleEndian(long value, int count) throws IOException {
            for (int i = 0; i < count; i++) file.write((int) (value >>> (8 * i)));
        }

        void discard() {
            try { file.close(); } catch (IOException ignored) {}
            try { Files.deleteIfExists(temp); } catch (IOException ignored) {}
        }
    }
}
