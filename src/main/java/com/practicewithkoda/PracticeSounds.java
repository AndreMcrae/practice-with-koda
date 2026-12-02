package com.practicewithkoda;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineUnavailableException;

final class PracticeSounds {
    private PracticeSounds() {}

    static Clip open(int frequency, int milliseconds, double volume) {
        int rate = 44100;
        int frames = rate * milliseconds / 1000;
        byte[] samples = new byte[frames * 2];
        for (int i = 0; i < frames; i++) {
            // Fade in and out to avoid an abrupt edge at either end of the tone.
            double envelope = Math.min(1, i / 88.0) * Math.pow(1.0 - (double) i / frames, 2);
            int sample = (int) (32767 * volume * envelope * Math.sin(2 * Math.PI * frequency * i / rate));
            samples[2 * i] = (byte) sample;
            samples[2 * i + 1] = (byte) (sample >> 8);
        }
        Clip clip = null;
        try {
            clip = AudioSystem.getClip();
            clip.open(new AudioFormat(rate, 16, 1, true, false), samples, 0, samples.length);
            return clip;
        } catch (LineUnavailableException | IllegalArgumentException | SecurityException ex) {
            if (clip != null) clip.close();
            return null;
        }
    }

    static void play(Clip clip) {
        if (clip == null) return;
        clip.stop();
        clip.setFramePosition(0);
        clip.start();
    }
}
