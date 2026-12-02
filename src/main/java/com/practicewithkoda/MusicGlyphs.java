package com.practicewithkoda;

import java.awt.*;
import java.awt.geom.Line2D;

/** Bravura uses four staff spaces per em. Glyph bounds also anchor stems. */
final class MusicGlyphs {
    private static final Font FONT = load();
    private MusicGlyphs() {}

    private static Font load() {
        try (var resource = MusicGlyphs.class.getResourceAsStream("/Bravura.otf")) {
            return resource == null ? null : Font.createFont(Font.TRUETYPE_FONT, resource);
        } catch (java.io.IOException | FontFormatException ex) {
            return null;
        }
    }

    static boolean available() { return FONT != null; }

    static Cursor previewCursor() {
        if (GraphicsEnvironment.isHeadless()) return Cursor.getDefaultCursor();
        Toolkit toolkit = Toolkit.getDefaultToolkit();
        Dimension size = toolkit.getBestCursorSize(16, 16);
        if (size.width <= 0 || size.height <= 0) return Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR);
        var image = new java.awt.image.BufferedImage(size.width, size.height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        return toolkit.createCustomCursor(image, new Point(), "Staff note preview");
    }

    static void glyph(Graphics2D g, char code, String fallback, int x, int y, int space) {
        Font old = g.getFont();
        g.setFont(FONT == null ? new Font("Segoe UI Symbol", Font.PLAIN, space * 3) : FONT.deriveFont(space * 4f));
        g.drawString(FONT == null ? fallback : String.valueOf(code), x, y);
        g.setFont(old);
    }

    static void clef(Graphics2D g, int x, int top, int space, boolean treble) {
        glyph(g, treble ? '\uE050' : '\uE062', treble ? "\uD834\uDD1E" : "\uD834\uDD22",
                x, top + space * (treble ? 3 : 1), space);
    }

    static void fourFour(Graphics2D g, int x, int top, int space) {
        glyph(g, '\uE084', "4", x, top + space, space);
        glyph(g, '\uE084', "4", x, top + space * 3, space);
    }

    static void accidental(Graphics2D g, int x, int y, int space, int alteration) {
        if (alteration == 2) glyph(g, '\uE263', "x", x, y, space);
        else glyph(g, alteration < 0 ? '\uE260' : alteration > 0 ? '\uE262' : '\uE261',
                alteration < 0 ? "♭" : alteration > 0 ? "♯" : "♮", x, y, space);
    }

    static int[] signatureOffsets(int fifths) {
        return fifths < 0 ? new int[]{24, 6, 30, 12, 36, 18, 42} : new int[]{0, 18, -6, 12, 30, 6, 24};
    }

    static double head(Graphics2D g, int x, int y, int space, int ticks) {
        if (FONT == null) {
            if (ticks >= 8) g.drawOval(x - space / 2, y - space / 3, space, space * 2 / 3);
            else g.fillOval(x - space / 2, y - space / 3, space, space * 2 / 3);
            return space / 2.0;
        }
        char code = ticks >= 16 ? '\uE0A2' : ticks >= 8 ? '\uE0A3' : '\uE0A4';
        var vector = FONT.deriveFont(space * 4f).createGlyphVector(g.getFontRenderContext(), new char[]{code});
        var bounds = vector.getVisualBounds();
        g.drawGlyphVector(vector, (float) (x - bounds.getCenterX()), y);
        return bounds.getWidth() / 2;
    }

    record BeamNote(int tick, int ticks, int x, int y, boolean rest) {}

    static boolean sharesBeam(BeamNote first, BeamNote second) {
        return !first.rest && !second.rest && first.ticks <= 2 && second.ticks <= 2
                && first.tick + first.ticks == second.tick
                && first.tick / 4 == (second.tick + second.ticks - 1) / 4;
    }

    static void beamGroups(Graphics2D g, java.util.List<BeamNote> notes, int space) {
        beamGroups(g, notes, space, Integer.MIN_VALUE);
    }

    static void beamGroups(Graphics2D g, java.util.List<BeamNote> notes, int space, int middleLine) {
        for (int i = 0; i + 1 < notes.size(); i++) {
            int end = i;
            while (end + 1 < notes.size() && sharesBeam(notes.get(end), notes.get(end + 1))) end++;
            if (end == i) continue;
            var group = notes.subList(i, end + 1);
            int top = group.stream().mapToInt(BeamNote::y).min().orElseThrow();
            int bottom = group.stream().mapToInt(BeamNote::y).max().orElseThrow();
            boolean down = middleLine != Integer.MIN_VALUE && (top + bottom) / 2 < middleLine;
            int beamY = down ? bottom + space * 3 : top - space * 3;
            int secondary = beamY + (down ? -6 : 6);
            Stroke previous = g.getStroke();
            g.setStroke(new BasicStroke(1.6f));
            double[] stems = new double[end - i + 1];
            for (int j = i; j <= end; j++) {
                BeamNote n = notes.get(j);
                double half = head(g, n.x, n.y, space, n.ticks);
                double stem = n.x + (down ? -half + 2.5 : half - 2.5);
                stems[j - i] = stem;
                g.draw(new Line2D.Double(stem, n.y, stem, beamY + (down ? 1 : 0)));
            }
            beam(g, stems[0], stems[end - i], beamY);
            for (int j = i; j <= end; j++) {
                if (notes.get(j).ticks != 1) continue;
                int k = j - i;
                if (j < end && notes.get(j + 1).ticks == 1) beam(g, stems[k], stems[k + 1], secondary);
                else if (j == i || notes.get(j - 1).ticks != 1) {
                    int neighbor = j < end ? k + 1 : k - 1;
                    beam(g, stems[k], stems[k] + (stems[neighbor] - stems[k]) * .35, secondary);
                }
            }
            g.setStroke(previous);
            i = end;
        }
    }

    static boolean beamed(java.util.List<BeamNote> notes, int i) {
        return (i > 0 && sharesBeam(notes.get(i - 1), notes.get(i)))
                || (i + 1 < notes.size() && sharesBeam(notes.get(i), notes.get(i + 1)));
    }

    private static void beam(Graphics2D g, double x1, double x2, int y) {
        g.fill(new java.awt.geom.Rectangle2D.Double(Math.min(x1, x2), y, Math.abs(x2 - x1) + 1, 4));
    }

    static void note(Graphics2D g, int x, int y, int space, int ticks, boolean rest, boolean up) {
        if (rest) {
            char code = ticks >= 16 ? '\uE4E3' : ticks >= 8 ? '\uE4E4' : ticks == 4 ? '\uE4E5' : ticks == 2 ? '\uE4E6' : '\uE4E7';
            glyph(g, code, "𝄽", x - space / 2, y, space);
            return;
        }
        double half = head(g, x, y, space, ticks);
        if (ticks >= 16) return;
        double stem = x + (up ? half - 2.2 : -half + 2.2);
        int end = y + (up ? -1 : 1) * space * 3;
        g.draw(new Line2D.Double(stem, y, stem, end));
        if (ticks <= 2) {
            char code = ticks == 2 ? (up ? '\uE240' : '\uE241') : (up ? '\uE242' : '\uE243');
            if (available()) glyph(g, code, "", (int) Math.round(stem), end, space);
            else {
                int stemX = (int) Math.round(stem);
                int direction = up ? 1 : -1;
                g.drawLine(stemX, end, stemX + 7, end + direction * 8);
                if (ticks == 1) g.drawLine(stemX, end + direction * 6, stemX + 7, end + direction * 14);
            }
        }
    }
}
