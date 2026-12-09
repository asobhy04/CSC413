package edu.sfsu.csc413.chess.engine;

import edu.sfsu.csc413.chess.model.PieceType;
import edu.sfsu.csc413.chess.model.Position;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** M8: en passant, one rule per test. */
class EnPassantTest {

    private static void play(Game game, String notation) {
        game.play(game.findLegalMove(notation).orElseThrow());
    }

    private static boolean canPlay(Game game, String notation) {
        return game.findLegalMove(notation).isPresent();
    }

    @Test
    @DisplayName("captures a pawn that just moved two, and removes it")
    void capturesAndRemoves() {
        Game game = new Game();
        play(game, "e2e4");
        play(game, "a7a6");
        play(game, "e4e5");
        play(game, "d7d5");

        play(game, "e5d6");

        assertEquals(PieceType.PAWN, game.board().pieceAt(Position.parse("d6")).type());
        assertNull(game.board().pieceAt(Position.parse("d5")), "the black pawn is gone");
    }

    @Test
    @DisplayName("undo puts the captured pawn back beside, not on the landing square")
    void undoRestoresPawn() {
        Game game = Fen.load("rnbqkbnr/ppp1p1pp/8/3pPp2/8/8/PPPP1PPP/RNBQKBNR w KQkq d6 0 1");
        String before = game.board().toString();

        play(game, "e5d6");
        game.undoLastMove();

        assertEquals(before, game.board().toString());
        assertEquals(Position.parse("d6"), game.board().enPassantSquare());
    }

    @Test
    @DisplayName("only the pawn that just moved two can be taken")
    void onlyTheLastDoublePush() {
        // f5 also moved two earlier, but the en passant square is d6.
        Game game = Fen.load("rnbqkbnr/ppp1p1pp/8/3pPp2/8/8/PPPP1PPP/RNBQKBNR w KQkq d6 0 1");

        assertTrue(canPlay(game, "e5d6"));
        assertFalse(canPlay(game, "e5f6"));
    }

    @Test
    @DisplayName("only on the very next move")
    void onlyNextMove() {
        Game game = Fen.load("rnbqkbnr/ppp1pppp/8/3pP3/8/8/PPPP1PPP/RNBQKBNR w KQkq d6 0 1");

        play(game, "g1f3");
        play(game, "g8f6");

        assertFalse(canPlay(game, "e5d6"));
    }

    @Test
    @DisplayName("not allowed if both pawns leaving the rank exposes the king")
    void notIfItExposesTheKing() {
        // White king a5, black rook h5. Taking e5xd6 would empty the 5th rank.
        Game game = Fen.load("8/8/8/K2pP2r/8/8/8/7k w - d6 0 1");

        assertFalse(canPlay(game, "e5d6"));
    }

    @Test
    @DisplayName("black can take en passant too")
    void blackCaptures() {
        Game game = Fen.load("4k3/8/8/8/3pP3/8/8/4K3 b - e3 0 1");

        play(game, "d4e3");

        assertNull(game.board().pieceAt(Position.parse("e4")));
    }
}
