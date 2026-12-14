package edu.sfsu.csc413.chess.view;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineEvent;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;

/**
 * Plays one narration WAV at a time, and can cut it off. Used by the narrators
 * that play recorded lines ({@link FishAudioNarrator}, {@link RecordedNarrator}).
 *
 * <p>Before playing, it repairs the WAV header ({@link #fixWavSizes}) and turns
 * the voice up ({@link #louder}), so a line sits clearly above the music.
 */
final class VoiceClip {

    /** How loud the loudest moment of each line is made, in dB below full scale. */
    static final double TARGET_PEAK_DB = -1.0;

    private volatile Clip clip;

    /** Plays a WAV and returns when it ends or {@link #stop()} is called. */
    void play(byte[] wav) throws Exception {
        byte[] copy = wav.clone();
        fixWavSizes(copy);
        try (AudioInputStream in = AudioSystem.getAudioInputStream(new ByteArrayInputStream(copy))) {
            byte[] samples = in.readAllBytes();
            louder(samples, in.getFormat());
            Clip playing = AudioSystem.getClip();
            CountDownLatch done = new CountDownLatch(1);
            playing.addLineListener(event -> {
                if (event.getType() == LineEvent.Type.STOP) {
                    done.countDown();
                }
            });
            playing.open(in.getFormat(), samples, 0, samples.length);
            clip = playing;
            try {
                playing.start();
                done.await();
            } finally {
                clip = null;
                playing.close();
            }
        }
    }

    /** Cuts off the line playing now, if any. Safe from any thread. */
    void stop() {
        Clip playing = clip;
        if (playing != null) {
            playing.stop();
        }
    }

    /**
     * Turns 16-bit audio up, in place, until its loudest sample is at
     * {@link #TARGET_PEAK_DB}. Fish Audio's lines come back quiet (peaks
     * around -8 dB) and sit under the music; this makes them stand out
     * without clipping. Never turns a line down, and leaves any other sample
     * format alone.
     */
    static void louder(byte[] samples, AudioFormat format) {
        if (format.getEncoding() != AudioFormat.Encoding.PCM_SIGNED || format.getSampleSizeInBits() != 16) {
            return;
        }
        boolean big = format.isBigEndian();
        int peak = 0;
        for (int i = 0; i + 1 < samples.length; i += 2) {
            peak = Math.max(peak, Math.abs(sample(samples, i, big)));
        }
        if (peak == 0) {
            return;
        }
        double gain = Math.pow(10, TARGET_PEAK_DB / 20) * Short.MAX_VALUE / peak;
        if (gain <= 1) {
            return;
        }
        for (int i = 0; i + 1 < samples.length; i += 2) {
            int value = (int) Math.round(sample(samples, i, big) * gain);
            value = Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, value));
            if (big) {
                samples[i] = (byte) (value >> 8);
                samples[i + 1] = (byte) value;
            } else {
                samples[i] = (byte) value;
                samples[i + 1] = (byte) (value >> 8);
            }
        }
    }

    private static int sample(byte[] samples, int at, boolean bigEndian) {
        return bigEndian
                ? (short) ((samples[at] << 8) | (samples[at + 1] & 0xFF))
                : (short) ((samples[at + 1] << 8) | (samples[at] & 0xFF));
    }

    /**
     * Writes the real sizes into a WAV header, in place.
     *
     * <p>Fish Audio streams its WAV, so it writes the header before it knows
     * how long the audio is and fills both size fields with a placeholder
     * (about 4 GB). Java Sound refuses such a file ("Audio data < 0"). The
     * RIFF size becomes the file length minus 8, and the {@code data} chunk's
     * size becomes everything after its header. A file that is not a WAV is
     * left alone.
     */
    static void fixWavSizes(byte[] wav) {
        if (wav.length < 12 || !ascii(wav, 0, "RIFF") || !ascii(wav, 8, "WAVE")) {
            return;
        }
        putLittleEndianInt(wav, 4, wav.length - 8);
        int pos = 12;
        while (pos + 8 <= wav.length) {
            if (ascii(wav, pos, "data")) {
                putLittleEndianInt(wav, pos + 4, wav.length - pos - 8);
                return;
            }
            long size = (wav[pos + 4] & 0xFFL) | (wav[pos + 5] & 0xFFL) << 8
                    | (wav[pos + 6] & 0xFFL) << 16 | (wav[pos + 7] & 0xFFL) << 24;
            pos += 8 + (int) Math.min(size + (size & 1), wav.length);
        }
    }

    private static boolean ascii(byte[] bytes, int at, String text) {
        return at + 4 <= bytes.length
                && new String(bytes, at, 4, StandardCharsets.US_ASCII).equals(text);
    }

    private static void putLittleEndianInt(byte[] bytes, int at, int value) {
        bytes[at] = (byte) value;
        bytes[at + 1] = (byte) (value >> 8);
        bytes[at + 2] = (byte) (value >> 16);
        bytes[at + 3] = (byte) (value >> 24);
    }
}
