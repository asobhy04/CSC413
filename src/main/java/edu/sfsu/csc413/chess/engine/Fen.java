package edu.sfsu.csc413.chess.engine;

import edu.sfsu.csc413.chess.factory.BoardFactory;
import edu.sfsu.csc413.chess.model.Board;
import edu.sfsu.csc413.chess.model.Color;
import edu.sfsu.csc413.chess.model.Position;

/**
 * Builds a {@link Game} from a FEN string.
 *
 * <p>FEN has six fields: pieces, side to move, castling rights, en passant
 * square, halfmove clock, move number. {@link BoardFactory#fromFen} already
 * reads the pieces; this class adds the side to move.
 *
 * <p>M8: the castling rights (field 3) and en passant square (field 4) are
 * stored on the {@link Board}. The last two fields, the halfmove clock and
 * move number, are ignored.
 */
public final class Fen {

    private Fen() {
    }

    /**
     * A game at the position the FEN describes.
     *
     * @throws IllegalArgumentException if the FEN is missing or malformed
     */
    public static Game load(String fen) {
        if (fen == null || fen.isBlank()) {
            throw new IllegalArgumentException("FEN is empty");
        }
        String[] fields = fen.trim().split("\\s+");

        Board board = BoardFactory.fromFen(fields[0]);
        Color sideToMove = fields.length > 1 ? sideToMove(fields[1]) : Color.WHITE;
        if (fields.length > 2) {
            board.setCastlingRights(fields[2]);
        }
        if (fields.length > 3 && !fields[3].equals("-")) {
            board.setEnPassantSquare(Position.parse(fields[3]));
        }

        return new Game(board, sideToMove);
    }

    private static Color sideToMove(String field) {
        if (field.equals("w")) {
            return Color.WHITE;
        }
        if (field.equals("b")) {
            return Color.BLACK;
        }
        throw new IllegalArgumentException("Side to move must be w or b: " + field);
    }
}
