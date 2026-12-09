package edu.sfsu.csc413.chess.engine;

import edu.sfsu.csc413.chess.model.Move;

import java.util.List;

/**
 * Counts every sequence of legal moves of a given length from a position.
 *
 * <p>The counts for well-known positions are published, so a wrong count
 * proves a bug in the move rules.
 *
 * <p>Each move is played through {@link Game#play} and taken back with
 * {@link Game#undoLastMove}, so the game ends exactly as it started.
 */
public final class Perft {

    private Perft() {
    }

    /** The number of legal move sequences exactly {@code depth} moves long. */
    public static long count(Game game, int depth) {
        if (depth < 0) {
            throw new IllegalArgumentException("Depth must not be negative: " + depth);
        }
        if (depth == 0) {
            return 1;
        }

        // A copy, because playing a move changes what legalMoves() returns.
        List<Move> moves = List.copyOf(game.legalMoves());
        if (depth == 1) {
            return moves.size();
        }

        long total = 0;
        for (Move move : moves) {
            game.play(move);
            total += count(game, depth - 1);
            game.undoLastMove();
        }
        return total;
    }
}
