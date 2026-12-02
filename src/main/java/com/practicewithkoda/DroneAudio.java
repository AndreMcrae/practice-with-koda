package com.practicewithkoda;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import javax.sound.sampled.*;

final class DroneAudio {
    private static final String[] RECORDINGS = {"c", "cs", "d", "eb", "e", "f", null, "g", "ab", "a", null, "b"};

    private DroneAudio() {}

    static boolean isRecorded(int pitch) { return RECORDINGS[pitch] != null; }

    static AudioInputStream stream(int pitch) throws IOException, UnsupportedAudioFileException {
        if (isRecorded(pitch)) {
            var resource = DroneAudio.class.getResource("/drones/" + RECORDINGS[pitch] + ".wav");
            if (resource == null) throw new IOException("Bundled drone recording is missing.");
            return AudioSystem.getAudioInputStream(resource);
        }
        int rate = 32000;
        int frames = rate * 6;
        double frequency = 220 * Math.pow(2, (pitch - 9) / 12.0);
        double cycles = Math.round(frequency * frames / rate);
        byte[] pcm = new byte[frames * 2];
        for (int i = 0; i < frames; i++) {
            double phase = 2 * Math.PI * cycles * i / frames;
            short sample = (short) (6100 * Math.sin(phase) + 1800 * Math.sin(2 * phase)
                    + 650 * Math.sin(3 * phase));
            pcm[2 * i] = (byte) sample;
            pcm[2 * i + 1] = (byte) (sample >> 8);
        }
        return new AudioInputStream(new ByteArrayInputStream(pcm), new AudioFormat(rate, 16, 1, true, false), frames);
    }
}
