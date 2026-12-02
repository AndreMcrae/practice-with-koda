package com.practicewithkoda;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Offline, transposable soprano excerpts from the public-domain Bach chorales. */
final class MelodyLibrary {
    record Excerpt(String source, boolean minor, int difficulty, List<MelodicDictationPanel.Note> notes) {}
    private static final List<Excerpt> LIBRARY = List.of(
            excerpt("BWV 290, mm. 1-2", false, 0, "2:4 4:4 4:4 2:4 | 0:4 1:4 2:4 0:4"),
            excerpt("BWV 281, mm. 1-2", false, 0, "2:4 1:4 2:4 3:4 | 4:8 2:4 5:4"),
            excerpt("BWV 274, mm. 2-3", false, 1, "0:4 -2:4 -3:4 -2:2 -1:2 | 0:4 -1:4 -2:4 0:4"),
            excerpt("BWV 290, mm. 6-7", false, 1, "3:4 2:4 1:4 4:4 | 2:2 3:2 4:4 3:4 2:2 1:2"),
            excerpt("BWV 274, mm. 7-8", false, 2, "1:4 1:4 1:2 0:1 -1:1 -2:2 -1:2 | 0:4 -2:4 -1:4 -1:4"),
            excerpt("BWV 273, mm. 1-2", true, 0, "0:4 2:4 1:4 0:4 | 2:4 3:4 4:4 4:4"),
            excerpt("BWV 273, mm. 5-6", true, 0, "2:4 4:4 3:4 1:4 | 2:4 3:4 4:4 4:4"),
            excerpt("BWV 280, mm. 12-13", true, 1, "-1:2 -2:2 -3:4 -4:4 3:4 | 3:4 3:4 4:4 3:4"),
            excerpt("BWV 280, mm. 7-8", true, 1, "3:4 3:4 4:2 3:2 2:4 | 3:2 2:2 1:4 0:4 1:4"),
            excerpt("BWV 273, mm. 7-8", true, 2, "4:4 4:4 3:4 3:4 | 2:4 2:2t 1:1 0:1 -1:4 -1:4"),
            excerpt("BWV 273, mm. 8-9", true, 2, "2:4 2:2t 1:1 0:1 -1:4 -1:4 | 2:2 3:2 4:4 3:4 4:4"));

    private MelodyLibrary() {}

    static Excerpt choose(boolean minor, int difficulty, Excerpt previous, Random random) {
        List<Excerpt> pool = LIBRARY.stream().filter(e -> e.minor() == minor && e.difficulty() == difficulty).toList();
        List<Excerpt> alternatives = pool.stream().filter(e -> e != previous).toList();
        if (!alternatives.isEmpty()) pool = alternatives;
        return pool.get(random.nextInt(pool.size()));
    }

    private static Excerpt excerpt(String source, boolean minor, int difficulty, String written) {
        var notes = new ArrayList<MelodicDictationPanel.Note>();
        for (String token : written.split(" ")) {
            if (token.equals("|")) continue;
            String[] parts = token.split(":");
            boolean tied = parts[1].endsWith("t");
            notes.add(new MelodicDictationPanel.Note(Integer.parseInt(parts[0]),
                    Integer.parseInt(parts[1].replace("t", "")), tied));
        }
        return new Excerpt(source, minor, difficulty, List.copyOf(notes));
    }
}
