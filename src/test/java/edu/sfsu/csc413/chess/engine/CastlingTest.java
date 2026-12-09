package edu.sfsu.csc413.chess.engine;

import edu.sfsu.csc413.chess.model.Board;
import edu.sfsu.csc413.chess.model.PieceType;
import edu.sfsu.csc413.chess.model.Position;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** M8: castling, one rule per test. */
class CastlingTest {

    private static boolean canPlay(Game game, String notation) {
        return game.findLegalMove(notation).isPresent();
    }

    @Test
    @DisplayName("both castles are offered when the way is clear")
    void bothCastlesOffered() {
        Game game = Fen.load("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1");

        assertTrue(canPlay(game, "e1g1"));
        assertTrue(canPlay(game, "e1c1"));
    }

    @Test
    @DisplayName("castling moves the rook, and undo puts both pieces and the rights back")
    void castleMovesRookAndUndoes() {
        Game game = Fen.load("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1");
        String before = game.board().toString();

        game.play(game.findLegalMove("e1g1").orElseThrow());
        Board board = game.board();
        assertEquals(PieceType.KING, board.pieceAt(Position.parse("g1")).type());
        assertEquals(PieceType.ROOK, board.pieceAt(Position.parse("f1")).type());
        assertTrue(board.isEmpty(Position.parse("h1")));
        assertEquals("kq", board.castlingRights());

        game.undoLastMove();
        assertEquals(before, game.board().toString());
        assertEquals("KQkq", game.board().castlingRights());
    }

    @Test
    @DisplayName("queenside castle puts the rook on d1")
    void queensideRook() {
        Game game = Fen.load("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1");

        game.play(game.findLegalMove("e1c1").orElseThrow());

        assertEquals(PieceType.ROOK, game.board().pieceAt(Position.parse("d1")).type());
        assertTrue(game.board().isEmpty(Position.parse("a1")));
    }

    @Test
    @DisplayName("no castle without the right")
    void needsTheRight() {
        Game game = Fen.load("r3k2r/8/8/8/8/8/8/R3K2R w Qkq - 0 1");

        assertFalse(canPlay(game, "e1g1"));
        assertTrue(canPlay(game, "e1c1"));
    }

    @Test
    @DisplayName("no castle through a piece")
    void needsEmptySquares() {
        // A knight on b1 blocks queenside even though the king never crosses b1.
        Game game = Fen.load("r3k2r/8/8/8/8/8/8/RN2K2R w KQkq - 0 1");

        assertFalse(canPlay(game, "e1c1"));
        assertTrue(canPlay(game, "e1g1"));
    }

    @Test
    @DisplayName("no castle out of check")
    void notOutOfCheck() {
        Game game = Fen.load("4r1k1/8/8/8/8/8/8/R3K2R w KQ - 0 1");

        assertFalse(canPlay(game, "e1g1"));
        assertFalse(canPlay(game, "e1c1"));
    }

    @Test
    @DisplayName("no castle through an attacked square")
    void notThroughCheck() {
        // Black rook on f8 attacks f1, the square the king crosses kingside.
        Game game = Fen.load("5rk1/8/8/8/8/8/8/R3K2R w KQ - 0 1");

        assertFalse(canPlay(game, "e1g1"));
        assertTrue(canPlay(game, "e1c1"));
    }

    @Test
    @DisplayName("no castle into check")
    void notIntoCheck() {
        // Black rook on g8 attacks g1, where the king would land.
        Game game = Fen.load("6rk/8/8/8/8/8/8/R3K2R w KQ - 0 1");

        assertFalse(canPlay(game, "e1g1"));
    }

    @Test
    @DisplayName("queenside is fine when only b1 is attacked: the king never crosses it")
    void bFileAttackDoesNotMatter() {
        Game game = Fen.load("1r4k1/8/8/8/8/8/8/R3K2R w KQ - 0 1");

        assertTrue(canPlay(game, "e1c1"));
    }

    @Test
    @DisplayName("black castles too")
    void blackCastles() {
        Game game = Fen.load("r3k2r/8/8/8/8/8/8/R3K2R b KQkq - 0 1");

        assertTrue(canPlay(game, "e8g8"));
        assertTrue(canPlay(game, "e8c8"));
    }
}
