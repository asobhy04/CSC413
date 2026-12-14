package edu.sfsu.csc413.chess.view;

import org.junit.jupiter.api.Test;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.ByteArrayInputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Checks the request Fish Audio is sent. Makes no network call. */
class FishAudioNarratorTest {

    @Test
    void escapesTextForJson() {
        assertEquals("\"a \\\"b\\\" \\\\ c\\n\"", FishAudioNarrator.json("a \"b\" \\ c\n"));
    }

    @Test
    void asksForWavInTheChosenVoice() {
        FishAudioNarrator narrator = new FishAudioNarrator("key", "voice123", "s3-pro",
                Path.of("unused"), Narrator.SILENT, speaking -> { });
        assertEquals("{\"text\":\"Coward.\",\"reference_id\":\"voice123\",\"format\":\"wav\",\"sample_rate\":44100}",
                narrator.requestBody("Coward."));
    }

    /**
     * A streamed WAV the way Fish Audio sends it: mono, 16-bit, 44.1 kHz,
     * with placeholder sizes in the header.
     */
    private static byte[] streamedWav(int dataBytes) {
        ByteBuffer wav = ByteBuffer.allocate(44 + dataBytes).order(ByteOrder.LITTLE_ENDIAN);
        wav.put("RIFF".getBytes(StandardCharsets.US_ASCII)).putInt(0xFFFFFF24)
                .put("WAVEfmt ".getBytes(StandardCharsets.US_ASCII)).putInt(16)
                .putShort((short) 1).putShort((short) 1).putInt(44100).putInt(88200)
                .putShort((short) 2).putShort((short) 16)
                .put("data".getBytes(StandardCharsets.US_ASCII)).putInt(0xFFFFFF00);
        return wav.array();
    }

    @Test
    void repairsTheSizesInAStreamedWavSoJavaCanPlayIt() throws Exception {
        byte[] wav = streamedWav(8820);   // a tenth of a second
        VoiceClip.fixWavSizes(wav);

        ByteBuffer header = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN);
        assertEquals(wav.length - 8, header.getInt(4));
        assertEquals(8820, header.getInt(40));
        try (AudioInputStream in = AudioSystem.getAudioInputStream(new ByteArrayInputStream(wav))) {
            assertEquals(4410, in.getFrameLength());
        }
    }

    @Test
    void leavesAnythingThatIsNotAWavAlone() {
        byte[] notWav = "{\"status\":401}".getBytes(StandardCharsets.UTF_8);
        byte[] copy = notWav.clone();
        VoiceClip.fixWavSizes(notWav);
        assertEquals(new String(copy, StandardCharsets.UTF_8), new String(notWav, StandardCharsets.UTF_8));
    }

    private static final AudioFormat MONO_16 = new AudioFormat(44100, 16, 1, true, false);

    private static short[] samples(byte[] bytes) {
        short[] out = new short[bytes.length / 2];
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(out);
        return out;
    }

    private static byte[] bytes(short... values) {
        ByteBuffer buffer = ByteBuffer.allocate(values.length * 2).order(ByteOrder.LITTLE_ENDIAN);
        buffer.asShortBuffer().put(values);
        return buffer.array();
    }

    @Test
    void aQuietLineIsTurnedUpToJustUnderFullScaleWithoutClipping() {
        byte[] audio = bytes((short) 1000, (short) -12000, (short) 6000);   // peak about -8.7 dB
        VoiceClip.louder(audio, MONO_16);
        short[] out = samples(audio);
        int target = (int) Math.round(Math.pow(10, -1.0 / 20) * Short.MAX_VALUE);
        assertEquals(-target, out[1], 1);
        assertEquals(Math.round(target / 12.0), out[0], 1);
        assertEquals(Math.round(target / 2.0), out[2], 1);
    }

    @Test
    void aLoudLineIsNeverTurnedDown() {
        byte[] audio = bytes((short) 32000, (short) -100);
        VoiceClip.louder(audio, MONO_16);
        assertEquals(32000, samples(audio)[0]);
        assertEquals(-100, samples(audio)[1]);
    }
}
