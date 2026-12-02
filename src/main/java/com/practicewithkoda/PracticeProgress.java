package com.practicewithkoda;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.TreeSet;

final class PracticeProgress {
    record Summary(int current, int longest, long millis, boolean practicedToday) {}

    enum Badge {
        FIRST("First Session"), THREE("3-Day Streak"), SEVEN("7-Day Streak"), THIRTY("30-Day Streak"),
        HOUR("1 Hour Practiced"), TEN_HOURS("10 Hours Practiced");

        final String label;
        Badge(String label) { this.label = label; }

        boolean earned(Summary summary) {
            return switch (this) {
                case FIRST -> summary.millis() > 0;
                case THREE -> summary.longest() >= 3;
                case SEVEN -> summary.longest() >= 7;
                case THIRTY -> summary.longest() >= 30;
                case HOUR -> summary.millis() >= 3_600_000L;
                case TEN_HOURS -> summary.millis() >= 36_000_000L;
            };
        }
    }

    private PracticeProgress() {}

    static Summary summarize(List<PracticeLog.Session> sessions, LocalDate today) {
        var days = new TreeSet<LocalDate>();
        long total = 0;
        for (var session : sessions) {
            if (session.activeMillis() <= 0) continue;
            LocalDate day = session.localDate();
            if (day.isAfter(today)) continue;
            days.add(day);
            total += session.activeMillis();
        }
        int run = 0, longest = 0;
        LocalDate previous = null;
        for (LocalDate day : days) {
            run = day.minusDays(1).equals(previous) ? run + 1 : 1;
            longest = Math.max(longest, run);
            previous = day;
        }
        int current = previous != null && !previous.isBefore(today.minusDays(1)) ? run : 0;
        return new Summary(current, longest, total, days.contains(today));
    }

    static boolean reminderDue(LocalDateTime now, LocalTime scheduled, LocalDate lastShown,
                               boolean enabled, boolean sessionRunning, Summary summary) {
        return enabled && !sessionRunning && !summary.practicedToday() && !now.toLocalDate().equals(lastShown)
                && !now.toLocalTime().isBefore(scheduled);
    }
}
