package edu.sfsu.csc413.chess.engine;

import edu.sfsu.csc413.chess.model.Board;
import edu.sfsu.csc413.chess.model.Color;
import edu.sfsu.csc413.chess.model.Position;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * M8: loading the castling and en passant fields, and keeping them right
 * through apply and undo. No castling or en passant moves exist yet; these
 * tests only check that the state is stored and restored.
 */
class FenTest {

    private static final String KIWIPETE =
            "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1";

    private static void play(Game game, String notation) {
        game.play(game.findLegalMove(notation).orElseThrow());
    }

    @Test
    @DisplayName("reads all four fields that matter")
    void readsCastlingAndEnPassant() {
        Game game = Fen.load("rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b Kq e3 0 1");

        assertEquals(Color.BLACK, game.sideToMove());
        assertEquals("Kq", game.board().castlingRights());
        assertEquals(Position.parse("e3"), game.board().enPassantSquare());
    }

    @Test
    @DisplayName("a dash means no rights and no en passant square")
    void readsDashes() {
        Board board = Fen.load("8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1").board();

        assertEquals("-", board.castlingRights());
        assertNull(board.enPassantSquare());
    }

    @Test
    @DisplayName("a new game starts with every castling right")
    void newGameHasAllRights() {
        assertEquals("KQkq", new Game().board().castlingRights());
    }

    @Test
    @DisplayName("rejects a castling field with a letter that isn't K, Q, k or q")
    void rejectsBadCastlingField() {
        assertThrows(IllegalArgumentException.class,
                () -> Fen.load("8/8/8/8/8/8/8/4K3 w KX - 0 1"));
    }

    @Test
    @DisplayName("a double pawn push sets the en passant square, the next move clears it")
    void doublePushSetsEnPassant() {
        Game game = new Game();

        play(game, "e2e4");
        assertEquals(Position.parse("e3"), game.board().enPassantSquare());

        play(game, "g8f6");
        assertNull(game.board().enPassantSquare());
    }

    @Test
    @DisplayName("moving the king loses both rights; undo brings them back")
    void kingMoveLosesBothRights() {
        Game game = Fen.load(KIWIPETE);

        play(game, "e1f1");
        assertEquals("kq", game.board().castlingRights());

        game.undoLastMove();
        assertEquals("KQkq", game.board().castlingRights());
    }

    @Test
    @DisplayName("moving a rook loses only that side's right")
    void rookMoveLosesOneRight() {
        Game game = Fen.load(KIWIPETE);

        play(game, "h1g1");

        assertEquals("Qkq", game.board().castlingRights());
    }

    @Test
    @DisplayName("a rook captured on its corner loses that right too")
    void capturedRookLosesItsRight() {
        // Kiwipete after a few moves would get here; set it up directly:
        // white bishop on g7 can take the black rook on h8.
        Game game = Fen.load("r3k2r/6B1/8/8/8/8/8/R3K2R w KQkq - 0 1");

        play(game, "g7h8");

        assertEquals("KQq", game.board().castlingRights());
    }

    @Test
    @DisplayName("asking for the legal moves doesn't change the state")
    void legalMovesLeaveStateAlone() {
        Game game = Fen.load("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq d6 0 1");

        game.legalMoves();

        assertEquals("KQkq", game.board().castlingRights());
        assertEquals(Position.parse("d6"), game.board().enPassantSquare());
    }

    @Test
    @DisplayName("perft leaves the board, turn, history, rights and en passant square as they were")
    void perftLeavesGameUnchanged() {
        Game game = Fen.load(KIWIPETE);
        String placement = game.board().toString();

        Perft.count(game, 2);

        assertEquals(placement, game.board().toString());
        assertEquals(Color.WHITE, game.sideToMove());
        assertEquals(0, game.history().size());
        assertEquals("KQkq", game.board().castlingRights());
        assertNull(game.board().enPassantSquare());
    }
}
