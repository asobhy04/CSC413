package edu.sfsu.csc413.chess.view;

/**
 * Something that reads narration lines aloud.
 *
 * <p>This is the seam for swapping voices. {@link MacSayNarrator} uses the
 * macOS text-to-speech voice today; a different speech engine only needs a new
 * class that implements this interface, and one line changed in
 * {@link CinematicView#CinematicView(BoardView)} to build it.
 *
 * <p>An implementation must never block the caller: {@link #speak} is called
 * from the Swing event thread, so it queues the line and returns at once.
 */
public interface Narrator {

    /** A narrator that says nothing, for machines with no voice available. */
    Narrator SILENT = (line, urgent) -> { };

    /**
     * Reads {@code line} aloud, in the background.
     *
     * @param urgent true for a moment that matters (a capture, check, the
     *               result): it cuts off whatever is being said. A line that
     *               is not urgent is dropped if the narrator is already talking.
     */
    void speak(String line, boolean urgent);

    /** Stops talking and releases whatever the narrator holds. */
    default void close() {
    }
}
