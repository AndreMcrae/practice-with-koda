package com.practicewithkoda;

import java.io.IOException;
import javax.sound.sampled.*;

interface ReferenceAudio extends AutoCloseable {
    void start();
    @Override void close();

    static ReferenceAudio drone(int pitch) throws IOException, UnsupportedAudioFileException, LineUnavailableException {
        Clip clip = AudioSystem.getClip();
        try (var stream = DroneAudio.stream(pitch)) {
            clip.open(stream);
        } catch (IOException | UnsupportedAudioFileException | LineUnavailableException | RuntimeException ex) {
            clip.close();
            throw ex;
        }
        return new ReferenceAudio() {
            @Override public void start() { clip.loop(Clip.LOOP_CONTINUOUSLY); }
            @Override public void close() { clip.close(); }
        };
    }
}
