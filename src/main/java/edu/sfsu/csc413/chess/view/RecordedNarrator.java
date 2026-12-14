package edu.sfsu.csc413.chess.view;

import java.io.InputStream;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Plays narration lines recorded ahead of time and shipped with the game, in
 * {@code src/main/resources/audio/narration/}. Anyone who clones the project
 * hears the same voice, with no API key and no network.
 *
 * <p>Each line is a WAV named after its words by {@link #fileName}, e.g.
 * {@code coward.wav}. {@link ExportNarration} writes the whole set from Fish
 * Audio. A line with no file is said by the fallback narrator instead.
 */
public final class RecordedNarrator extends QueuedNarrator {

    /** Where the recorded lines live on the classpath. */
    static final String FOLDER = "/audio/narration/";

    private final Narrator fallback;
    private final VoiceClip voice = new VoiceClip();

    public RecordedNarrator(Narrator fallback, Consumer<Boolean> onSpeaking) {
        super(onSpeaking, "recorded narrator");
        this.fallback = fallback;
    }

    /** True when the recorded lines were shipped with this build. */
    public static boolean isAvailable() {
        return RecordedNarrator.class.getResource(FOLDER + fileName(NarrationScript.START)) != null;
    }

    /**
     * The file a line is recorded in: its words in lower case, joined by
     * dashes. "White takes it. Clean. Effortless." becomes
     * {@code white-takes-it-clean-effortless.wav}.
     */
    static String fileName(String line) {
        String slug = line.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        return slug + ".wav";
    }

    @Override
    protected void say(String line) throws Exception {
        try (InputStream in = RecordedNarrator.class.getResourceAsStream(FOLDER + fileName(line))) {
            if (in == null) {
                fallback.speak(line, true);
                return;
            }
            voice.play(in.readAllBytes());
        }
    }

    @Override
    protected void cancel() {
        voice.stop();
    }

    @Override
    public void close() {
        super.close();
        fallback.close();
    }
}
