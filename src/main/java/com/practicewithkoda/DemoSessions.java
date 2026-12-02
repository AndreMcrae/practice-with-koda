package com.practicewithkoda;

import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Read-only sample data shared by the chart and history. */
final class DemoSessions {
    private static final int[] DAILY = {22, 38, 16, 51, 32, 64, 44};
    private static final int[] WEEKLY = {145, 187, 120, 208, 224, 178, 252, 218, 289};
    private static final String[] PIECES = {"Scales and arpeggios", "Bach partita", "Sevcik bowing study"};
    private DemoSessions() {}

    static URL violinRecording() {
        return DemoSessions.class.getResource("/demo/violin-open-strings.wav");
    }

    static List<PracticeLog.Session> list(LocalDate today) {
        var samples = new ArrayList<PracticeLog.Session>();
        for (int i = 0; i < DAILY.length; i++) {
            LocalDate date = today.minusDays(DAILY.length - 1L - i);
            boolean audio = date.equals(today);
            samples.add(session(date, DAILY[i], audio ? "Violin open strings" : PIECES[i % PIECES.length], audio));
        }
        LocalDate first = PracticeLog.week(today).minusWeeks(9);
        LocalDate dailyStart = today.minusDays(6);
        for (int week = 0; week < WEEKLY.length; week++) {
            LocalDate monday = first.plusWeeks(week);
            int alreadyLogged = samples.stream().filter(s -> PracticeLog.week(s.localDate()).equals(monday))
                    .mapToInt(s -> (int) (s.activeMillis() / 60_000)).sum();
            int remaining = WEEKLY[week] - alreadyLogged;
            for (int day = 0; day < 7 && remaining > 0; day += 2) {
                LocalDate date = monday.plusDays(day);
                if (!date.isBefore(dailyStart)) break;
                int minutes = day == 6 || !date.plusDays(2).isBefore(dailyStart) ? remaining : Math.min(remaining, 68);
                samples.add(session(date, minutes, PIECES[(week + day) % PIECES.length], false));
                remaining -= minutes;
            }
        }
        return samples.stream().sorted(Comparator.comparing(PracticeLog.Session::endedAt).reversed()).toList();
    }

    private static PracticeLog.Session session(LocalDate date, int minutes, String piece, boolean audio) {
        UUID id = UUID.nameUUIDFromBytes(("koda-demo-" + date).getBytes(StandardCharsets.UTF_8));
        long millis = minutes * 60_000L;
        return new PracticeLog.Session(id, date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant(),
                millis, Map.of(piece, millis), audio
                ? "Recording: 18-second bowed open-string excerpt."
                : "", audio ? "violin-open-strings.wav" : null);
    }
}
