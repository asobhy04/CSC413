package edu.sfsu.csc413.chess.view;

import edu.sfsu.csc413.chess.engine.Game;
import edu.sfsu.csc413.chess.engine.GameStatus;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Drives {@link CinematicView} through the real controller, with a narrator
 * that writes lines down instead of speaking them, and no music files (so
 * the tests stay silent).
 */
class CinematicViewTest {

    /** Remembers what it was asked to say. */
    private static final class RecordingNarrator implements Narrator {
        final List<String> lines = new ArrayList<>();
        final List<Boolean> urgent = new ArrayList<>();

        @Override
        public void speak(String line, boolean isUrgent) {
            assertTrue(NarrationScript.allLines().contains(line),
                    "not in allLines(), so it would not be generated ahead: " + line);
            lines.add(line);
            urgent.add(isUrgent);
        }

        String last() {
            return lines.get(lines.size() - 1);
        }
    }

    /** An event-driven view that does nothing, so the test sends the actions. */
    private static final class QuietView implements BoardView {
        final List<String> messages = new ArrayList<>();
        boolean closed;

        @Override
        public void render(Game game) {
        }

        @Override
        public void showMessage(String message) {
            messages.add(message);
        }

        @Override
        public void start(GameController controller) {
        }

        @Override
        public void close() {
            closed = true;
        }
    }

    private final Game game = new Game();
    private final QuietView inner = new QuietView();
    private final RecordingNarrator narrator = new RecordingNarrator();
    private final GameController controller = new GameController(game,
            new CinematicView(inner, new SoundtrackPlayer("/no-such-intro.wav", "/no-such-loop.wav"),
                    narrator, new Random(413)));

    /** The three capture lines, filled in for one side. */
    private static Set<String> captureLines(String side) {
        return NarrationScript.CAPTURE_LINES.stream()
                .map(line -> line.formatted(side))
                .collect(Collectors.toSet());
    }

    private void play(String... moves) {
        for (String move : moves) {
            controller.handle(new PlayerAction.Move(move));
        }
    }

    @Test
    void theWindowOpensWithMusicOnlyAndPassesEverythingThrough() {
        controller.start();
        assertTrue(narrator.lines.isEmpty());
        assertTrue(inner.messages.get(0).startsWith("Welcome to chess."));
    }

    @Test
    void theFirstMoveStartsTheMatch() {
        controller.start();
        play("e2e4");
        assertEquals(List.of("The match begins. White is the strongest."), narrator.lines);
    }

    @Test
    void onlyEveryFourthPlainMoveIsNarrated() {
        controller.start();
        play("e2e4", "e7e5", "g1f3", "b8c6");
        assertEquals(1, narrator.lines.size(), "three plain moves after the first: silence");
        play("f1c4");
        assertEquals("White moves. It will not matter.", narrator.last());
        assertFalse(narrator.urgent.get(1));
    }

    @Test
    void captures() {
        controller.start();
        play("e2e4", "d7d5", "e4d5");
        assertTrue(captureLines("White").contains(narrator.last()), narrator.last());
        play("d8d5");
        assertTrue(captureLines("Black").contains(narrator.last()), narrator.last());
        play("b1c3", "a7a6", "c3d5");
        assertEquals("The black queen is gone. Curse exorcised.", narrator.last());
    }

    @Test
    void checkNamesTheSideInCheck() {
        controller.start();
        play("e2e4", "f7f6", "d1h5");
        assertEquals("Check on black. A cheap trick.", narrator.last());
    }

    @Test
    void allThreeCaptureLinesComeUp() {
        Set<String> heard = new HashSet<>();
        Game trade = new Game();
        GameController quiet = new GameController(trade, new QuietView());
        quiet.handle(new PlayerAction.Move("e2e4"));
        quiet.handle(new PlayerAction.Move("d7d5"));
        quiet.handle(new PlayerAction.Move("e4d5"));
        for (int i = 0; i < 50; i++) {
            NarrationScript script = new NarrationScript(new Random(i));
            script.afterRender(new Game());           // first render: nothing yet
            script.afterRender(trade).ifPresent(line -> heard.add(line.text()));
        }
        assertEquals(captureLines("White"), heard);
    }

    @Test
    void blackCastles() {
        controller.start();
        play("e2e4", "e7e5", "g1f3", "g8f6", "f1c4", "f8c5", "d2d3", "e8g8");
        assertEquals("Black hides its king. Fear is natural.", narrator.last());
    }

    @Test
    void blackEnPassant() {
        controller.start();
        play("a2a3", "d7d5", "a3a4", "d5d4", "e2e4", "d4e3");
        assertEquals("Black knows the forbidden technique.", narrator.last());
    }

    @Test
    void castling() {
        controller.start();
        play("e2e4", "e7e5", "g1f3", "b8c6", "f1c4", "g8f6", "e1g1");
        assertEquals("White hides its king. Fear is natural.", narrator.last());
    }

    @Test
    void enPassant() {
        controller.start();
        play("e2e4", "a7a6", "e4e5", "d7d5", "e5d6");
        assertEquals("White knows the forbidden technique.", narrator.last());
    }

    @Test
    void blackWins() {
        controller.start();
        play("f2f3", "e7e5", "g2g4", "d8h4");
        assertEquals(GameStatus.CHECKMATE, game.status());
        assertEquals("Lobotomy Kaisen.", narrator.last());
        assertTrue(inner.closed);
    }

    @Test
    void whiteWins() {
        controller.start();
        play("e2e4", "e7e5", "f1c4", "b8c6", "d1h5", "g8f6", "h5f7");
        assertEquals(GameStatus.CHECKMATE, game.status());
        assertEquals("Curse exorcised.", narrator.last());
    }

    @Test
    void undoAndIllegalMoves() {
        controller.start();
        play("e2e5");
        assertEquals("Not a legal move. White was only testing the rules.", narrator.last());
        play("e2e4");
        controller.handle(new PlayerAction.Undo());
        assertEquals("Coward.", narrator.last());
        assertTrue(game.history().isEmpty());
    }

    @Test
    void everyLineHasItsOwnRecordingFileName() {
        List<String> lines = NarrationScript.allLines();
        Set<String> names = lines.stream().map(RecordedNarrator::fileName).collect(Collectors.toSet());
        assertEquals(lines.size(), names.size(), "two lines would share one file");
        assertEquals("white-takes-it-clean-effortless.wav",
                RecordedNarrator.fileName("White takes it. Clean. Effortless."));
    }
}
