package edu.sfsu.csc413.chess.view;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Plays an intro track once, then a loop track over and over until
 * {@link #stop()} is called.
 *
 * <p>Both tracks are WAV files on the classpath and must share one audio
 * format. They are streamed, not loaded whole, through a single
 * {@link SourceDataLine} on a daemon thread. Because the same line is fed
 * without pause, the switch from intro to loop and each restart of the loop
 * are gapless. A daemon thread never keeps the program alive on its own.
 *
 * <p>{@link #setDucked} lowers the music while the narrator talks. The volume
 * slides to its new level over a fraction of a second rather than jumping.
 *
 * <p>Sound is a nice-to-have: if a file is missing or the machine has no
 * audio device, the player prints one warning and the game goes on in silence.
 */
public final class SoundtrackPlayer {

    private final String introResource;
    private final String loopResource;

    /** How far the music drops, in decibels, while the narrator talks. */
    private static final float DUCKED_GAIN_DB = -20f;
    /** How far the volume moves per buffer (about a tenth of a second). */
    private static final float DUCK_STEP_DB = 3f;
    private static final float RISE_STEP_DB = 1.5f;

    private volatile boolean stopped;
    private volatile float targetGain;
    private FloatControl gain;
    private volatile SourceDataLine line;
    private Thread thread;

    public SoundtrackPlayer(String introResource, String loopResource) {
        this.introResource = introResource;
        this.loopResource = loopResource;
    }

    /** Starts playing in the background and returns at once. Calling it twice does nothing. */
    public synchronized void start() {
        if (thread != null) {
            return;
        }
        thread = new Thread(this::play, "soundtrack");
        thread.setDaemon(true);
        thread.start();
    }

    /** Stops the music now. Safe to call more than once, and from any thread. */
    public void stop() {
        stopped = true;
        SourceDataLine current = line;
        if (current != null) {
            current.stop();
            current.flush();
        }
    }

    /** Lowers the music (true) or brings it back up (false). Safe from any thread. */
    public void setDucked(boolean ducked) {
        targetGain = ducked ? DUCKED_GAIN_DB : 0f;
    }

    private void play() {
        try {
            stream(introResource);
            while (!stopped) {
                stream(loopResource);
            }
            SourceDataLine current = line;
            if (current != null && !stopped) {
                current.drain();
            }
        } catch (IOException | UnsupportedAudioFileException | LineUnavailableException
                 | IllegalArgumentException e) {
            System.err.println("Music disabled: " + e.getMessage());
        } finally {
            SourceDataLine current = line;
            if (current != null) {
                current.close();
            }
        }
    }

    /** Moves the volume one step toward {@link #targetGain}. */
    private void slideGain() {
        if (gain == null) {
            return;
        }
        float now = gain.getValue();
        float target = Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), targetGain));
        float next = target < now ? Math.max(target, now - DUCK_STEP_DB) : Math.min(target, now + RISE_STEP_DB);
        if (next != now) {
            gain.setValue(next);
        }
    }

    /** Writes one whole track to the line, opening the line on first use. */
    private void stream(String resource)
            throws IOException, UnsupportedAudioFileException, LineUnavailableException {
        InputStream raw = SoundtrackPlayer.class.getResourceAsStream(resource);
        if (raw == null) {
            throw new IOException("no audio resource " + resource);
        }
        try (AudioInputStream audio = AudioSystem.getAudioInputStream(new BufferedInputStream(raw))) {
            AudioFormat format = audio.getFormat();
            if (line == null) {
                SourceDataLine opened = AudioSystem.getSourceDataLine(format);
                opened.open(format);
                opened.start();
                if (opened.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                    gain = (FloatControl) opened.getControl(FloatControl.Type.MASTER_GAIN);
                }
                line = opened;
            } else if (!line.getFormat().matches(format)) {
                throw new IOException(resource + " has a different format from the intro");
            }
            byte[] buffer = new byte[format.getFrameSize() * 4096];
            int read;
            while (!stopped && (read = audio.read(buffer)) > 0) {
                slideGain();
                line.write(buffer, 0, read);
            }
        }
    }
}
