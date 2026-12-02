package com.practicewithkoda;

import java.awt.*;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import javax.sound.sampled.*;
import javax.swing.*;

final class IntonationReview extends JPanel {
    private static final int FRAME_BYTES = 4096;
    private static final double IN_TUNE = 15;
    private static final Color[] COLORS = {
        new Color(224, 231, 231), new Color(139, 154, 157), new Color(26, 126, 103),
        new Color(218, 155, 47), new Color(195, 79, 60)
    };
    record Frame(double seconds, double cents, boolean quiet) {}
    record Analysis(List<Frame> frames, double total, double pitched, double inTune) {}

    private final JLabel summary = new JLabel("Analyzing recording…");
    private final Timeline timeline;
    private final SwingWorker<Analysis, Void> worker;

    IntonationReview(java.net.URL recording, RecordingPlayback playback) {
        super(new BorderLayout(0, 4));
        timeline = new Timeline(playback::seek);
        playback.addPropertyChangeListener("positionMillis", e -> timeline.setPlayhead(playback.positionMillis()));
        add(summary, BorderLayout.NORTH);
        JPanel detail = new JPanel(new BorderLayout(0, 4));
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        JButton zoomIn = Main.button("Zoom In");
        JButton zoomOut = Main.button("Zoom Out");
        JButton fit = Main.button("Fit");
        JCheckBox follow = new JCheckBox("Follow", true);
        var overview = timeline.overview();
        timeline.viewChanged = () -> {
            zoomIn.setEnabled(timeline.span > Math.min(2000, timeline.length()));
            zoomOut.setEnabled(timeline.span < timeline.length());
            fit.setEnabled(timeline.span < timeline.length());
            follow.setSelected(timeline.follow);
            overview.repaint();
        };
        zoomIn.addActionListener(e -> timeline.zoom(.5, timeline.anchor(), .5));
        zoomOut.addActionListener(e -> timeline.zoom(2, timeline.anchor(), .5));
        fit.addActionListener(e -> timeline.setWindow(0, timeline.length()));
        follow.addActionListener(e -> timeline.setFollow(follow.isSelected()));
        for (var control : new JComponent[]{zoomIn, zoomOut, fit, follow}) tools.add(control);
        detail.add(tools, BorderLayout.NORTH);
        detail.add(timeline, BorderLayout.CENTER);
        detail.add(overview, BorderLayout.SOUTH);
        add(detail, BorderLayout.CENTER);
        timeline.viewChanged.run();
        add(new JLabel("Green ≤15¢   Amber 15–30¢   Red >30¢   Gray uncertain   Light gray quiet"), BorderLayout.SOUTH);
        summary.setToolTipText("Estimated pitched playing time. Scores compare clear single pitches with A4 = 440 Hz equal temperament.");
        worker = new SwingWorker<>() {
            @Override protected Analysis doInBackground() throws Exception {
                return analyze(recording);
            }

            @Override protected void done() {
                if (isCancelled()) return;
                try {
                    Analysis result = get();
                    timeline.setResult(result);
                    playback.setDuration(Math.round(result.total() * 1000));
                    summary.setText("Clear pitch " + duration(result.pitched()) + " / " + duration(result.total())
                            + "  ·  Intonation " + (result.pitched() > 0
                            ? "%.0f%% within ±15¢".formatted(100 * result.inTune() / result.pitched())
                            : "— no clear pitch"));
                    revalidate();
                    repaint();
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException ex) {
                    summary.setText("Recording analysis unavailable");
                }
            }
        };
        worker.execute();
    }

    void close() { worker.cancel(true); }

    static Analysis analyze(Path path) throws IOException, UnsupportedAudioFileException {
        return analyze(path.toUri().toURL());
    }

    static Analysis analyze(java.net.URL source) throws IOException, UnsupportedAudioFileException {
        List<Frame> frames = new ArrayList<>();
        double total = 0;
        double pitched = 0;
        double inTune = 0;
        try (AudioInputStream audio = AudioSystem.getAudioInputStream(source)) {
            if (!audio.getFormat().matches(PracticeMicrophone.FORMAT)) throw new IOException("Unsupported recording format");
            byte[] data = new byte[FRAME_BYTES];
            int read;
            while (!Thread.currentThread().isInterrupted() && (read = audio.readNBytes(data, 0, data.length)) > 0) {
                Frame frame = measure(data, read);
                frames.add(frame);
                total += frame.seconds();
                if (Double.isFinite(frame.cents())) {
                    pitched += frame.seconds();
                    if (Math.abs(frame.cents()) <= IN_TUNE) inTune += frame.seconds();
                }
            }
        }
        return new Analysis(List.copyOf(frames), total, pitched, inTune);
    }

    static Frame measure(byte[] data, int size) {
        double seconds = size / 88200.0;
        double[] samples = new double[size / 8];
        double power = 0;
        for (int i = 0; i < samples.length; i++) {
            for (int j = 0; j < 4; j++) {
                int offset = i * 8 + j * 2;
                samples[i] += (short) ((data[offset + 1] << 8) | (data[offset] & 255)) / 131072.0;
            }
            power += samples[i] * samples[i];
        }
        if (samples.length == 0 || Math.sqrt(power / samples.length) < 0.008) {
            return new Frame(seconds, Double.NaN, true);
        }
        int maxLag = Math.min(140, samples.length / 2);
        double[] difference = new double[maxLag + 1];
        double running = 0;
        // YIN-style normalized difference. A deep local minimum indicates a period.
        for (int lag = 1; lag <= maxLag; lag++) {
            double sum = 0;
            for (int i = 0; i < samples.length - maxLag; i++) {
                double delta = samples[i] - samples[i + lag];
                sum += delta * delta;
            }
            running += sum;
            difference[lag] = running == 0 ? 1 : sum * lag / running;
        }
        for (int lag = 6; lag < maxLag; lag++) {
            if (difference[lag] > .15) continue;
            while (lag < maxLag - 1 && difference[lag + 1] < difference[lag]) lag++;
            double a = difference[lag - 1], b = difference[lag], c = difference[lag + 1];
            double curvature = a - 2 * b + c;
            double period = lag + (curvature > 0 ? 0.5 * (a - c) / curvature : 0);
            double frequency = 11025 / period;
            if (frequency < 80 || frequency > 1800) break;
            double midi = 69 + 12 * Math.log(frequency / 440) / Math.log(2);
            return new Frame(seconds, 100 * (midi - Math.rint(midi)), false);
        }
        return new Frame(seconds, Double.NaN, false);
    }

    private static int category(Frame frame) {
        if (frame.quiet()) return 0;
        if (!Double.isFinite(frame.cents())) return 1;
        double cents = Math.abs(frame.cents());
        return cents <= IN_TUNE ? 2 : cents <= 30 ? 3 : 4;
    }

    private static String duration(double seconds) {
        long rounded = Math.round(seconds);
        return "%d:%02d".formatted(rounded / 60, rounded % 60);
    }

    static final class Timeline extends JComponent {
        private static final int BAR_TOP = 4;
        private static final int BAR_BOTTOM = 31;
        private static final int INSET = 4;
        private final java.util.function.LongConsumer seek;
        private Analysis result;
        private java.awt.image.BufferedImage heatmap;
        private long playhead;
        private long scrub = -1;
        private long start, span;
        private boolean follow = true;
        private Runnable viewChanged = () -> {};

        Timeline(java.util.function.LongConsumer seek) {
            this.seek = seek;
            setPreferredSize(new Dimension(520, 50));
            setToolTipText("Intonation timeline");
            setFocusable(true);
            var mouse = new java.awt.event.MouseAdapter() {
                @Override public void mousePressed(java.awt.event.MouseEvent event) {
                    if (result == null || !SwingUtilities.isLeftMouseButton(event)
                            || event.getY() < BAR_TOP || event.getY() > BAR_BOTTOM) return;
                    requestFocusInWindow();
                    preview(event.getX());
                }
                @Override public void mouseDragged(java.awt.event.MouseEvent event) {
                    if (scrub >= 0) preview(event.getX());
                }
                @Override public void mouseReleased(java.awt.event.MouseEvent event) {
                    if (scrub < 0 || !SwingUtilities.isLeftMouseButton(event)) return;
                    scrub = -1;
                    seekTo(timeAt(event.getX()));
                }
            };
            addMouseListener(mouse);
            addMouseMotionListener(mouse);
            addMouseWheelListener(e -> {
                if (!e.isControlDown() || result == null) return;
                zoom(Math.pow(2, e.getPreciseWheelRotation()), timeAt(e.getX()), fraction(e.getX()));
                e.consume();
            });
            bind("LEFT", () -> seekTo(playhead - step()));
            bind("RIGHT", () -> seekTo(playhead + step()));
            bind("HOME", () -> seekTo(0));
            bind("END", () -> seekTo(length()));
        }

        void setResult(Analysis result) {
            this.result = result;
            heatmap = null;
            setWindow(0, length());
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            repaint();
        }

        void setPlayhead(long millis) {
            playhead = millis;
            if (follow && span > 0 && (millis < start || millis > start + span))
                setWindow(millis - span / 2, span);
            repaint();
            viewChanged.run();
        }

        private long step() { return Math.min(5000, Math.max(100, span / 10)); }

        long anchor() { return playhead >= start && playhead <= start + span ? playhead : start + span / 2; }

        void zoom(double factor, long around, double fraction) {
            if (length() == 0) return;
            long next = Math.max(Math.min(2000, length()), Math.min(length(), Math.round(span * factor)));
            setWindow(around - Math.round(next * fraction), next);
        }

        void setFollow(boolean value) {
            follow = value;
            if (value && (playhead < start || playhead > start + span))
                setWindow(playhead - span / 2, span);
            else viewChanged.run();
        }

        void panTo(long center) {
            follow = false;
            setWindow(center - span / 2, span);
        }

        void setWindow(long offset, long width) {
            span = Math.max(0, Math.min(length(), width));
            start = Math.max(0, Math.min(length() - span, offset));
            heatmap = null;
            viewChanged.run();
            repaint();
        }

        private void bind(String key, Runnable action) {
            getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(key), key);
            getActionMap().put(key, new AbstractAction() {
                @Override public void actionPerformed(java.awt.event.ActionEvent e) { action.run(); }
            });
        }

        private long length() { return result == null ? 0 : Math.round(result.total() * 1000); }
        private int barWidth() { return Math.max(1, getWidth() - 2 * INSET); }

        private double fraction(int x) {
            return Math.max(0, Math.min(1, (x - INSET) / (double) Math.max(1, barWidth() - 1)));
        }

        long timeAt(int x) {
            return start + Math.round(span * fraction(x));
        }

        private void preview(int x) {
            scrub = timeAt(x);
            repaint();
        }

        private void seekTo(long millis) {
            if (result == null) return;
            setPlayhead(Math.max(0, Math.min(length(), millis)));
            seek.accept(playhead);
        }

        @Override public String getToolTipText(java.awt.event.MouseEvent event) {
            if (result == null || result.frames().isEmpty()) return null;
            long millis = timeAt(event.getX());
            int i = Math.min(result.frames().size() - 1, (int) (millis * 88.2 / FRAME_BYTES));
            Frame frame = result.frames().get(i);
            String value = frame.quiet() ? "quiet" : Double.isFinite(frame.cents())
                    ? "%+.0f cents".formatted(frame.cents()) : "uncertain pitch";
            return timestamp(millis) + "  ·  " + value;
        }

        private String timestamp(long at) {
            return RecordingPlayback.format(at) + (span <= 30_000 ? "." + at % 1000 / 100 : "");
        }

        JComponent overview() {
            return new JComponent() {
                private java.awt.image.BufferedImage strip;
                private Analysis drawn;
                {
                    setPreferredSize(new Dimension(520, 18));
                    setToolTipText("Drag to move the visible time window");
                    var mouse = new java.awt.event.MouseAdapter() {
                        private void pan(java.awt.event.MouseEvent e) {
                            if (length() > 0 && span < length())
                                panTo(Math.round((double) e.getX() * length() / Math.max(1, getWidth() - 1)));
                        }
                        @Override public void mousePressed(java.awt.event.MouseEvent e) {
                            if (SwingUtilities.isLeftMouseButton(e)) pan(e);
                        }
                        @Override public void mouseDragged(java.awt.event.MouseEvent e) {
                            if ((e.getModifiersEx() & java.awt.event.InputEvent.BUTTON1_DOWN_MASK) != 0) pan(e);
                        }
                    };
                    addMouseListener(mouse);
                    addMouseMotionListener(mouse);
                }

                @Override protected void paintComponent(Graphics g) {
                    int width = getWidth();
                    if (width <= 0 || length() == 0 || result.frames().isEmpty()) return;
                    if (strip == null || strip.getWidth() != width || drawn != result) {
                        strip = renderHeatmap(width, 0, length());
                        drawn = result;
                    }
                    g.drawImage(strip, 0, 3, width, 11, null);
                    int left = (int) (width * start / (double) length());
                    int right = (int) Math.ceil(width * (start + span) / (double) length());
                    g.setColor(new Color(20, 32, 35, 135));
                    g.fillRect(0, 3, left, 11);
                    g.fillRect(right, 3, width - right, 11);
                    g.setColor(DesktopTheme.ink(new Color(18, 32, 34)));
                    g.drawRect(left, 1, Math.max(1, right - left - 1), 14);
                }
            };
        }

        @Override protected void paintComponent(Graphics g) {
            if (result == null || result.frames().isEmpty()) return;
            int width = barWidth();
            if (heatmap == null || heatmap.getWidth() != width) heatmap = renderHeatmap(width, start, span);
            g.drawImage(heatmap, INSET, BAR_TOP, width, BAR_BOTTOM - BAR_TOP + 1, null);
            long at = scrub >= 0 ? scrub : playhead;
            if (at >= start && at <= start + span) {
                int x = INSET + (int) Math.round((width - 1) * (double) (at - start) / Math.max(1, span));
                g.setColor(Color.WHITE);
                g.fillRect(x - 2, BAR_TOP - 2, 5, BAR_BOTTOM - BAR_TOP + 5);
                g.setColor(new Color(17, 32, 34));
                g.fillRect(x - 1, BAR_TOP - 2, 3, BAR_BOTTOM - BAR_TOP + 5);
            }
            g.setColor(DesktopTheme.ink(new Color(47, 65, 68)));
            g.drawString(timestamp(start), INSET, 47);
            String end = timestamp(start + span);
            g.drawString(end, getWidth() - INSET - g.getFontMetrics().stringWidth(end), 47);
            String current = timestamp(at);
            int labelWidth = g.getFontMetrics().stringWidth(current);
            g.drawString(current, (getWidth() - labelWidth) / 2, 47);
            if (hasFocus()) g.drawRect(INSET - 3, BAR_TOP - 3, width + 4, BAR_BOTTOM - BAR_TOP + 6);
        }

        private java.awt.image.BufferedImage renderHeatmap(int width, long offset, long visible) {
            var image = new java.awt.image.BufferedImage(width, 1, java.awt.image.BufferedImage.TYPE_INT_RGB);
            int count = result.frames().size();
            int[] bins = new int[COLORS.length];
            for (int x = 0; x < width; x++) {
                java.util.Arrays.fill(bins, 0);
                int from = Math.min(count - 1, (int) ((offset + x * (double) visible / width) * 88.2 / FRAME_BYTES));
                int to = Math.min(count, (int) Math.ceil((offset + (x + 1) * (double) visible / width) * 88.2 / FRAME_BYTES));
                for (int i = from; i < Math.max(from + 1, to); i++) bins[category(result.frames().get(i))]++;
                int best = 0;
                for (int i = 1; i < bins.length; i++) if (bins[i] >= bins[best]) best = i;
                image.setRGB(x, 0, COLORS[best].getRGB());
            }
            return image;
        }
    }
}
