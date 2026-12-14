package edu.sfsu.csc413.chess.view;

import edu.sfsu.csc413.chess.engine.Game;
import edu.sfsu.csc413.chess.model.Color;
import edu.sfsu.csc413.chess.model.Move;
import edu.sfsu.csc413.chess.model.PieceType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Random;

/**
 * Decides what the narrator says, and when.
 *
 * <table>
 *   <caption>The events it reacts to</caption>
 *   <tr><th>Event</th><th>When</th><th>Line</th></tr>
 *   <tr><td>Game start</td><td>first move of the game</td><td>"The match begins. White is the strongest."</td></tr>
 *   <tr><td>Plain move</td><td>every 4th quiet move</td><td>"Black moves. It will not matter."</td></tr>
 *   <tr><td>Illegal move</td><td>a move is refused</td><td>"Not a legal move. White was only testing the rules."</td></tr>
 *   <tr><td>Capture</td><td>any piece but a queen is taken</td><td>one of {@link #CAPTURE_LINES}, at random, e.g. "White takes it. Clean. Effortless."</td></tr>
 *   <tr><td>Queen captured</td><td>a queen is taken</td><td>"The black queen is gone. Curse exorcised."</td></tr>
 *   <tr><td>Check</td><td>a king is in check</td><td>"Check on white. A cheap trick."</td></tr>
 *   <tr><td>Promotion</td><td>a pawn promotes</td><td>"A pawn awakens."</td></tr>
 *   <tr><td>Castle</td><td>a king castles</td><td>"Black hides its king. Fear is natural."</td></tr>
 *   <tr><td>En passant</td><td>an en passant capture</td><td>"White knows the forbidden technique."</td></tr>
 *   <tr><td>Undo</td><td>a move is taken back</td><td>"Coward."</td></tr>
 *   <tr><td>White wins / Black wins</td><td>checkmate</td><td>"Curse exorcised." / "Lobotomy Kaisen."</td></tr>
 *   <tr><td>Stalemate</td><td>draw</td><td>"Nobody wins. How disappointing."</td></tr>
 * </table>
 *
 * <p>Every line that names a side names whoever did it, so Black gets the
 * same lines as White. Only the game start (White always moves first) and the
 * two checkmate lines belong to one colour.
 *
 * <p>When one move is several events at once, the first that applies wins, in
 * this order: game start, checkmate, stalemate, check, promotion, castle,
 * en passant, queen captured, capture, plain move.
 *
 * <p>It works out what happened by reading the game only: the length of
 * {@link Game#history()} says whether a move was played or undone, the last
 * {@link Move} says what kind of move it was, and {@link Game#status()} says
 * whether it gave check, checkmate, or stalemate. It applies no chess rules
 * of its own and changes nothing.
 *
 * <p>Not thread-safe; {@link CinematicView} calls it from one thread at a time.
 */
final class NarrationScript {

    /** One line to say, and whether it may interrupt the narrator. */
    record Line(String text, boolean urgent) {
    }

    /** A plain move is narrated once every this many plain moves. */
    static final int PLAIN_MOVE_EVERY = 4;

    /** The capture lines; {@code %s} is the side that captured. One is picked at random. */
    static final List<String> CAPTURE_LINES = List.of(
            "%s takes it. Clean. Effortless.",
            "%s strikes. That piece was never strong enough to stand here.",
            "%s erases it. Not even a fight. Just a correction.");

    // The rest of the lines. A %s is filled with "White"/"Black" or, where
    // noted, "white"/"black".
    static final String START = "The match begins. White is the strongest.";
    static final String UNDO = "Coward.";
    static final String WHITE_WINS = "Curse exorcised.";
    static final String BLACK_WINS = "Lobotomy Kaisen.";
    static final String STALEMATE = "Nobody wins. How disappointing.";
    static final String PROMOTION = "A pawn awakens.";
    static final String ILLEGAL = "Not a legal move. %s was only testing the rules.";
    static final String CASTLE = "%s hides its king. Fear is natural.";
    static final String EN_PASSANT = "%s knows the forbidden technique.";
    static final String PLAIN = "%s moves. It will not matter.";
    /** Filled with "white"/"black": the side in check. */
    static final String CHECK = "Check on %s. A cheap trick.";
    /** Filled with "white"/"black": whose queen was taken. */
    static final String QUEEN_GONE = "The %s queen is gone. Curse exorcised.";

    private final Random random;

    /** How many moves had been played at the last render, or -1 before the first. */
    private int seenMoves = -1;
    /** Plain moves since the last one that was narrated. */
    private int plainMoves;

    NarrationScript(Random random) {
        this.random = random;
    }

    /**
     * Every line this script can ever say, for both sides. A narrator that
     * generates audio ahead of time (see {@link FishAudioNarrator}) uses this.
     */
    static List<String> allLines() {
        List<String> lines = new ArrayList<>(List.of(START, UNDO, WHITE_WINS, BLACK_WINS, STALEMATE, PROMOTION));
        for (Color side : Color.values()) {
            for (String template : List.of(ILLEGAL, CASTLE, EN_PASSANT, PLAIN)) {
                lines.add(template.formatted(name(side)));
            }
            for (String template : CAPTURE_LINES) {
                lines.add(template.formatted(name(side)));
            }
            lines.add(CHECK.formatted(lower(side)));
            lines.add(QUEEN_GONE.formatted(lower(side)));
        }
        return List.copyOf(lines);
    }

    /** What to say after the board was redrawn, if anything. */
    Optional<Line> afterRender(Game game) {
        List<Move> history = game.history();
        int moves = history.size();
        int before = seenMoves;
        seenMoves = moves;
        if (before < 0 || moves == before) {
            return Optional.empty();
        }
        if (moves < before) {
            return say(UNDO);
        }
        if (moves == 1) {
            return say(START);
        }
        return describe(history.get(moves - 1), game);
    }

    /** What to say about a message the controller showed, if anything. */
    Optional<Line> afterMessage(String message, Game game) {
        if (game != null && message.startsWith("Not a legal move")) {
            return say(ILLEGAL.formatted(name(game.sideToMove())));
        }
        return Optional.empty();
    }

    private Optional<Line> describe(Move move, Game game) {
        Color mover = move.moved().color();
        return switch (game.status()) {
            case CHECKMATE -> say(mover == Color.WHITE ? WHITE_WINS : BLACK_WINS);
            case STALEMATE -> say(STALEMATE);
            case CHECK -> say(CHECK.formatted(lower(game.sideToMove())));
            case IN_PROGRESS -> {
                if (move.isPromotion()) {
                    yield say(PROMOTION);
                }
                if (move.isCastle()) {
                    yield say(CASTLE.formatted(name(mover)));
                }
                if (move.enPassant()) {
                    yield say(EN_PASSANT.formatted(name(mover)));
                }
                if (move.isCapture()) {
                    if (move.captured().type() == PieceType.QUEEN) {
                        yield say(QUEEN_GONE.formatted(lower(move.captured().color())));
                    }
                    yield say(CAPTURE_LINES.get(random.nextInt(CAPTURE_LINES.size())).formatted(name(mover)));
                }
                yield plainMove(mover);
            }
        };
    }

    private Optional<Line> plainMove(Color mover) {
        plainMoves++;
        if (plainMoves < PLAIN_MOVE_EVERY) {
            return Optional.empty();
        }
        plainMoves = 0;
        return Optional.of(new Line(PLAIN.formatted(name(mover)), false));
    }

    private static Optional<Line> say(String text) {
        return Optional.of(new Line(text, true));
    }

    /** "White" or "Black". */
    private static String name(Color color) {
        String lower = lower(color);
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    /** "white" or "black". */
    private static String lower(Color color) {
        return color.name().toLowerCase(Locale.ROOT);
    }
}
