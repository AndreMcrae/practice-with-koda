package com.practicewithkoda;

import java.awt.Image;
import java.awt.AlphaComposite;
import java.awt.RenderingHints;
import java.awt.image.BaseMultiResolutionImage;
import java.awt.image.BufferedImage;
import java.io.IOException;
import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import javax.swing.JLabel;

final class KodaPortrait {
    private static final BufferedImage OWL = load();
    private static final BufferedImage VIOLIN = trim(read("/koda-violin.png"));
    private static final BufferedImage LISTENING = trim(read("/koda-listening.png"));
    private static final BufferedImage TIMER = trim(read("/koda-timer.png"));

    private KodaPortrait() {}

    private static BufferedImage load() {
        try (var source = KodaPortrait.class.getResourceAsStream("/koda.png")) {
            if (source == null) return null;
            BufferedImage image = ImageIO.read(source);
            if (image == null) return null;
            // Frame the character at display time while keeping the bundled original intact.
            return image.getWidth() == 1424 && image.getHeight() == 750
                    ? image.getSubimage(276, 12, 814, 718) : image;
        } catch (IOException ex) {
            return null;
        }
    }

    static JLabel label(int height) {
        Image image = image(height);
        if (image == null) return new JLabel("Koda");
        return new JLabel(new ImageIcon(image, "Koda, a teal owl in an orange cap and jacket"));
    }

    static JLabel home() {
        return home(180);
    }

    static JLabel home(int height) {
        return pose(VIOLIN, height, "Koda holding a violin");
    }

    static javax.swing.JComponent fittedHome(int height) {
        var label = home(height);
        if (!(label.getIcon() instanceof ImageIcon icon)) return label;
        return new javax.swing.JComponent() {
            @Override public java.awt.Dimension getPreferredSize() {
                return new java.awt.Dimension(icon.getIconWidth(), icon.getIconHeight());
            }

            @Override protected void paintComponent(java.awt.Graphics graphics) {
                double fit = Math.min((double) getWidth() / icon.getIconWidth(),
                        (double) getHeight() / icon.getIconHeight());
                int w = (int) (icon.getIconWidth() * fit);
                int h = (int) (icon.getIconHeight() * fit);
                var g = (java.awt.Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.drawImage(icon.getImage(), (getWidth() - w) / 2, (getHeight() - h) / 2, w, h, null);
                g.dispose();
            }
        };
    }

    static JLabel listening(int height) { return pose(LISTENING, height, "Koda listening"); }
    static JLabel timer(int height) { return pose(TIMER, height, "Koda holding a timer"); }

    private static JLabel pose(BufferedImage portrait, int height, String description) {
        if (portrait == null) return label(height);
        return new JLabel(new ImageIcon(scale(portrait, height), description));
    }

    private static BufferedImage read(String path) {
        try (var source = KodaPortrait.class.getResourceAsStream(path)) {
            return source == null ? null : ImageIO.read(source);
        } catch (IOException ex) {
            return null;
        }
    }

    static Image image(int height) {
        return OWL == null ? null : scale(OWL, height);
    }

    private static Image scale(BufferedImage source, int height) {
        int width = Math.round(height * (float) source.getWidth() / source.getHeight());
        double[] densities = {1, 1.25, 1.5, 2, 3};
        Image[] variants = new Image[densities.length];
        // Each variant is sampled from the original, not an enlarged 1x thumbnail.
        for (int i = 0; i < variants.length; i++)
            variants[i] = resample(source, (int) Math.ceil(width * densities[i]), (int) Math.ceil(height * densities[i]));
        return new BaseMultiResolutionImage(variants);
    }

    private static BufferedImage resample(BufferedImage source, int width, int height) {
        BufferedImage current = source;
        do {
            int nextWidth = Math.max(width, current.getWidth() / 2);
            int nextHeight = Math.max(height, current.getHeight() / 2);
            var next = new BufferedImage(nextWidth, nextHeight, BufferedImage.TYPE_INT_ARGB_PRE);
            var graphics = next.createGraphics();
            graphics.setComposite(AlphaComposite.Src);
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.drawImage(current, 0, 0, nextWidth, nextHeight, null);
            graphics.dispose();
            current = next;
        } while (current.getWidth() != width || current.getHeight() != height);
        return current;
    }

    private static BufferedImage trim(BufferedImage image) {
        if (image == null || !image.getColorModel().hasAlpha()) return image;
        int width = image.getWidth(), height = image.getHeight();
        int left = width, right = -1, top = height, bottom = -1;
        int[] row = new int[width];
        for (int y = 0; y < height; y++) {
            image.getRGB(0, y, width, 1, row, 0, width);
            for (int x = 0; x < width; x++) {
                if ((row[x] >>> 24) < 48) continue;
                left = Math.min(left, x);
                right = Math.max(right, x);
                top = Math.min(top, y);
                bottom = Math.max(bottom, y);
            }
        }
        if (right < left) return image;
        int pad = Math.max(4, (bottom - top) / 48);
        left = Math.max(0, left - pad);
        top = Math.max(0, top - pad);
        right = Math.min(width - 1, right + pad);
        bottom = Math.min(height - 1, bottom + pad);
        return image.getSubimage(left, top, right - left + 1, bottom - top + 1);
    }
}
