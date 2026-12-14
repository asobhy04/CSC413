package edu.sfsu.csc413.chess.view;

import java.util.function.Consumer;

/**
 * Speaks with the macOS {@code say} command. Cancelling a line kills the
 * {@code say} process.
 *
 * <p>The voice and speed can be changed without recompiling:
 * {@code -Dnarrator.voice="Reed (English (UK))" -Dnarrator.rate=160}. Run
 * {@code say -v '?'} to list the voices on this Mac.
 */
public final class MacSayNarrator extends QueuedNarrator {

    private final String voice = System.getProperty("narrator.voice", "Daniel");
    private final String rate = System.getProperty("narrator.rate", "165");

    private volatile Process current;

    public MacSayNarrator(Consumer<Boolean> onSpeaking) {
        super(onSpeaking, "narrator");
    }

    /** True on a Mac, where {@code say} exists. */
    public static boolean isAvailable() {
        return System.getProperty("os.name", "").toLowerCase().contains("mac");
    }

    @Override
    protected void say(String line) throws Exception {
        Process process = new ProcessBuilder("say", "-v", voice, "-r", rate, line)
                .redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .start();
        current = process;
        try {
            process.waitFor();
        } finally {
            current = null;
        }
    }

    @Override
    protected void cancel() {
        Process process = current;
        if (process != null) {
            process.destroy();
        }
    }
}
