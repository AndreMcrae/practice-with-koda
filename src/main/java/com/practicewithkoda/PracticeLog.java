package com.practicewithkoda;

import java.awt.*;
import java.io.IOException;
import java.nio.file.*;
import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.Properties;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Comparator;
import java.util.UUID;
import javax.swing.*;

final class PracticeLog {
    record Session(UUID id, Instant endedAt, long activeMillis, Map<String, Long> pieces, String reflection,
                   String recording) {
        Session(UUID id, Instant endedAt, long activeMillis, Map<String, Long> pieces, String reflection) {
            this(id, endedAt, activeMillis, pieces, reflection, null);
        }
        Session {
            pieces = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(pieces));
        }

        LocalDate localDate() {
            return endedAt.atZone(ZoneId.systemDefault()).toLocalDate();
        }
    }

    private final Path file;
    final Properties values = new Properties();

    PracticeLog(Path file) throws IOException {
        this.file = file;
        if (Files.exists(file)) {
            try (var stream = Files.newInputStream(file)) {
                values.load(stream);
            }
        }
    }

    Path recordingPath(UUID id) {
        return file.toAbsolutePath().getParent().resolve("recordings").resolve(id + ".wav");
    }

    Path memoPath(UUID id) { return file.toAbsolutePath().getParent().resolve("memos").resolve(id + ".wav"); }

    record Memo(UUID id, Instant created, long millis, UUID sessionId) {
        @Override public String toString() {
            var local = created.atZone(ZoneId.systemDefault());
            return local.format(java.time.format.DateTimeFormatter.ofPattern("MMM d, uuuu  h:mm a"))
                    + "  |  " + RecordingPlayback.format(millis) + (sessionId == null ? "" : "  |  Practice session");
        }
    }

    boolean saveMemo(Component parent, Memo memo) {
        String prefix = "memo." + memo.id() + ".";
        values.setProperty(prefix + "created", memo.created().toString());
        values.setProperty(prefix + "millis", Long.toString(memo.millis()));
        if (memo.sessionId() != null) values.setProperty(prefix + "session", memo.sessionId().toString());
        if (save(parent, false)) return true;
        values.keySet().removeIf(key -> key.toString().startsWith(prefix));
        return false;
    }

    List<Memo> memos() {
        return values.stringPropertyNames().stream().filter(key -> key.startsWith("memo.") && key.endsWith(".created"))
                .map(key -> {
                    String prefix = key.substring(0, key.length() - "created".length());
                    try {
                        String session = values.getProperty(prefix + "session");
                        return new Memo(UUID.fromString(prefix.substring(5, prefix.length() - 1)),
                                Instant.parse(values.getProperty(key)), Long.parseLong(values.getProperty(prefix + "millis")),
                                session == null ? null : UUID.fromString(session));
                    } catch (RuntimeException ex) { return null; }
                }).filter(java.util.Objects::nonNull).sorted(Comparator.comparing(Memo::created).reversed()).toList();
    }

    boolean save(Component parent) {
        return save(parent, true);
    }

    int setting(String key, int fallback, int min, int max) {
        try {
            int value = Integer.parseInt(values.getProperty(key, ""));
            return value >= min && value <= max ? value : fallback;
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    void remember(Component parent, String key, Object value) {
        values.setProperty(key, value.toString());
        if (!save(parent, false) && parent instanceof JComponent component)
            component.setToolTipText("Could not save settings to " + file);
    }

    boolean save(Component parent, boolean reportErrors) {
        try {
            Files.createDirectories(file.getParent());
            Path temp = Files.createTempFile(file.getParent(), "practice-", ".tmp");
            try {
                try (var stream = Files.newOutputStream(temp)) {
                    values.store(stream, "Practice with Koda");
                }
                try {
                    Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException ex) {
                    Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temp);
            }
            return true;
        } catch (IOException ex) {
            if (reportErrors) JOptionPane.showMessageDialog(parent, ex.getMessage(), "Could not save practice data", JOptionPane.ERROR_MESSAGE);
            return false;
        }
    }

    static LocalDate week(LocalDate day) {
        return day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    boolean saveSession(Component parent, Session session) {
        Properties before = (Properties) values.clone();
        String prefix = "session." + session.id() + ".";
        values.keySet().removeIf(key -> key.toString().startsWith(prefix));
        values.setProperty(prefix + "ended", session.endedAt().toString());
        values.setProperty(prefix + "millis", Long.toString(session.activeMillis()));
        values.setProperty(prefix + "reflection", session.reflection());
        if (session.recording() != null) values.setProperty(prefix + "recording", session.recording());
        int index = 0;
        for (var piece : session.pieces().entrySet()) {
            String key = prefix + "piece." + index++ + ".";
            values.setProperty(key + "name", piece.getKey());
            values.setProperty(key + "millis", piece.getValue().toString());
        }
        if (save(parent)) return true;
        values.clear();
        values.putAll(before);
        return false;
    }

    List<Session> sessions() {
        return values.stringPropertyNames().stream()
                .filter(key -> key.startsWith("session.") && key.endsWith(".ended"))
                .map(this::readSession)
                .sorted(Comparator.comparing(Session::endedAt).reversed().thenComparing(Session::id))
                .toList();
    }

    private Session readSession(String endedKey) {
        String prefix = endedKey.substring(0, endedKey.length() - "ended".length());
        Map<String, Long> pieces = new LinkedHashMap<>();
        for (int i = 0; ; i++) {
            String key = prefix + "piece." + i + ".";
            String name = values.getProperty(key + "name");
            if (name == null) break;
            pieces.put(name, Long.parseLong(values.getProperty(key + "millis")));
        }
        return new Session(UUID.fromString(prefix.substring(8, prefix.length() - 1)),
                Instant.parse(values.getProperty(endedKey)),
                Long.parseLong(values.getProperty(prefix + "millis")), pieces,
                values.getProperty(prefix + "reflection", ""), values.getProperty(prefix + "recording"));
    }

    long millis(LocalDate monday) {
        long baseline = 0;
        try {
            baseline = Math.max(0, Long.parseLong(values.getProperty("week." + monday, "0")));
        } catch (NumberFormatException ex) {
            // A malformed legacy total should not hide the saved sessions.
        }
        return baseline + sessions().stream()
                .filter(session -> week(session.localDate()).equals(monday))
                .mapToLong(Session::activeMillis).sum();
    }

    JComponent chart() {
        return chart(() -> false);
    }

    JComponent chart(java.util.function.BooleanSupplier showDemo) {
        return chart(showDemo, showDemo);
    }

    JComponent chart(java.util.function.BooleanSupplier showDemo, java.util.function.BooleanSupplier dailyView) {
        return new JPanel() {
            private static final int WEEKS = 10;
            private static final int LEFT = 66;
            private static final int RIGHT = 26;
            private static final int TOP = 76;
            private static final int BOTTOM = 30;
            private final Color ink = new Color(32, 49, 48);
            private final Color teal = new Color(18, 107, 101);
            private final Color muted = new Color(77, 101, 98);

            {
                setOpaque(false);
                setToolTipText("Weekly practice time");
                getAccessibleContext().setAccessibleName("Practice time over the last ten weeks");
            }

            @Override public Dimension getPreferredSize() { return new Dimension(680, 220); }

            @Override public String getToolTipText(java.awt.event.MouseEvent event) {
                int span = getWidth() - LEFT - RIGHT;
                if (span <= 0 || event.getX() < LEFT - 8 || event.getX() > getWidth() - RIGHT + 8
                        || event.getY() < TOP - 8 || event.getY() > getHeight() - BOTTOM + 8) return null;
                boolean demo = showDemo.getAsBoolean();
                boolean daily = dailyView.getAsBoolean();
                int points = daily ? 7 : WEEKS;
                int index = Math.max(0, Math.min(points - 1,
                        (int) Math.round((event.getX() - LEFT) * (points - 1.0) / span)));
                if (daily) return LocalDate.now().minusDays(points - 1L - index)
                        .format(java.time.format.DateTimeFormatter.ofPattern("EEE, MMM d"))
                        + "  ·  " + duration(total(index, points, true, demo));
                LocalDate monday = week(LocalDate.now()).minusWeeks(WEEKS - 1L - index);
                return monday.format(java.time.format.DateTimeFormatter.ofPattern("MMM d"))
                        + " – " + monday.plusDays(6).format(java.time.format.DateTimeFormatter.ofPattern("MMM d"))
                        + "  ·  " + duration(total(index, points, false, demo));
            }

            private long total(int index, int points, boolean daily, boolean demo) {
                LocalDate date = LocalDate.now();
                if (demo) {
                    LocalDate bucket = daily ? date.minusDays(points - 1L - index)
                            : week(date).minusWeeks(points - 1L - index);
                    return DemoSessions.list(date).stream()
                            .filter(session -> (daily ? session.localDate() : week(session.localDate())).equals(bucket))
                            .mapToLong(Session::activeMillis).sum();
                }
                if (!daily) return millis(week(date).minusWeeks(points - 1L - index));
                LocalDate day = date.minusDays(points - 1L - index);
                return sessions().stream().filter(session -> session.localDate().equals(day))
                        .mapToLong(Session::activeMillis).sum();
            }

            private String duration(long millis) {
                long seconds = millis / 1000;
                long minutes = seconds / 60;
                if (millis > 0 && minutes == 0) return seconds == 0 ? "<1 sec" : seconds + " sec";
                if (minutes < 60) return minutes + " min";
                return minutes / 60 + " h " + minutes % 60 + " min";
            }

            @Override protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                LocalDate current = week(LocalDate.now());
                boolean demo = showDemo.getAsBoolean();
                boolean daily = dailyView.getAsBoolean();
                int points = daily ? 7 : WEEKS;
                long[] totals = new long[points];
                double maxMinutes = 2;
                for (int i = 0; i < points; i++) {
                    totals[i] = total(i, points, daily, demo);
                    maxMinutes = Math.max(maxMinutes, totals[i] / 60_000.0);
                }
                g.setFont(new Font("Segoe UI", Font.BOLD, 18));
                g.setColor(DesktopTheme.ink(ink));
                g.drawString("Practice trend", 16, 25);
                g.setFont(new Font("Segoe UI", Font.PLAIN, 13));
                g.setColor(DesktopTheme.ink(muted));
                g.drawString(daily ? "Last 7 days  ·  " + duration(java.util.Arrays.stream(totals).sum())
                        : "This week  ·  " + duration(totals[points - 1]), 16, 47);

                int right = getWidth() - RIGHT;
                int baseline = getHeight() - BOTTOM;
                if (right <= LEFT || baseline <= TOP) {
                    g.dispose();
                    return;
                }
                double step = maxMinutes > 120 ? 30 : maxMinutes > 30 ? 5 : 1;
                double half = Math.ceil(maxMinutes / (2 * step)) * step;
                for (int i = 0; i <= 2; i++) {
                    int y = baseline - i * (baseline - TOP) / 2;
                    g.setColor(DesktopTheme.isDark() ? new Color(69, 91, 91) : new Color(201, 218, 214));
                    g.drawLine(LEFT, y, right, y);
                    double minutes = i * half;
                    String label = minutes < 60 ? "%.0f min".formatted(minutes) : "%.1f h".formatted(minutes / 60);
                    g.setColor(DesktopTheme.ink(muted));
                    g.drawString(label, LEFT - 8 - g.getFontMetrics().stringWidth(label), y + 4);
                }
                int[] xs = new int[points];
                int[] ys = new int[points];
                var line = new java.awt.geom.Path2D.Double();
                for (int i = 0; i < points; i++) {
                    xs[i] = LEFT + i * (right - LEFT) / (points - 1);
                    ys[i] = baseline - (int) Math.round((baseline - TOP) * totals[i] / (2 * half * 60_000));
                    g.setColor(DesktopTheme.isDark() ? new Color(58, 77, 78) : new Color(218, 230, 227));
                    g.drawLine(xs[i], TOP, xs[i], baseline);
                    if (i == 0) line.moveTo(xs[i], ys[i]); else line.lineTo(xs[i], ys[i]);
                    LocalDate monday = current.minusWeeks(points - 1L - i);
                    if (daily || i == 0 || monday.minusWeeks(1).getMonth() != monday.getMonth()) {
                        String month = daily ? LocalDate.now().minusDays(points - 1L - i)
                                .format(java.time.format.DateTimeFormatter.ofPattern("EEE"))
                                : monday.format(java.time.format.DateTimeFormatter.ofPattern("MMM"));
                        g.setColor(DesktopTheme.ink(muted));
                        int labelX = Math.min(right - g.getFontMetrics().stringWidth(month), xs[i]);
                        g.drawString(month, labelX, baseline + 20);
                    }
                }
                var area = (java.awt.geom.Path2D) line.clone();
                area.lineTo(right, baseline);
                area.lineTo(LEFT, baseline);
                area.closePath();
                g.setPaint(new GradientPaint(0, TOP, new Color(18, 107, 101, 68),
                        0, baseline, new Color(18, 107, 101, 15)));
                g.fill(area);
                g.setColor(DesktopTheme.isDark() ? new Color(111, 220, 199) : teal);
                g.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(line);
                for (int i = 0; i < points - 1; i++) {
                    g.setColor(DesktopTheme.surface(Color.WHITE));
                    g.fillOval(xs[i] - 4, ys[i] - 4, 8, 8);
                    g.setColor(DesktopTheme.isDark() ? new Color(111, 220, 199) : teal);
                    g.drawOval(xs[i] - 4, ys[i] - 4, 8, 8);
                }
                int lastY = ys[points - 1];
                g.setColor(new Color(18, 107, 101, 42));
                g.fillOval(right - 10, lastY - 10, 20, 20);
                g.setColor(DesktopTheme.isDark() ? new Color(111, 220, 199) : teal);
                g.fillOval(right - 5, lastY - 5, 10, 10);
                String latest = duration(totals[points - 1]);
                g.setFont(g.getFont().deriveFont(Font.BOLD));
                g.drawString(latest, right - g.getFontMetrics().stringWidth(latest), lastY - 13);
                g.dispose();
            }
        };
    }
}
