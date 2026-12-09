package edu.sfsu.csc413.chess.model;

import java.util.List;

/**
 * The king: one square in any of the eight directions, plus castling.
 *
 * <p>M8: castling is generated here from what the board can show: the
 * castling right is still there, the king and rook are on their starting
 * squares, and the squares between them are empty. The rules about check
 * (not out of, through, or into check) need {@code isAttacked}, which lives
 * in {@code engine}, so {@code MoveGenerator} applies those.
 */
public class King extends Piece {

    /**
     * The eight surrounding squares, as {file, rank} deltas.
     */
    private static final int[][] OFFSETS = { { 0, 1 }, { 1, 1 }, { 1, 0 }, { 1, -1 }, { 0, -1 }, { -1, -1 }, { -1, 0 }, { -1, 1 } };

    /** The e-file, where both kings start. */
    private static final int START_FILE = 4;

    public King(Color color) {
        super(color, PieceType.KING);
    }

    @Override
    public List<Move> pseudoLegalMoves(Board board, Position from) {
        List<Move> moves = steppingMoves(board, from, OFFSETS);
        addCastles(board, from, moves);
        return moves;
    }

    /**
     * A king attacks only the eight squares around it. This override matters
     * since M8: the default asks pseudoLegalMoves, which now includes castling,
     * and a castle is a move but not an attack.
     */
    @Override
    public boolean attacks(Board board, Position from, Position target) {
        int files = Math.abs(target.file() - from.file());
        int ranks = Math.abs(target.rank() - from.rank());
        return Math.max(files, ranks) == 1;
    }

    private void addCastles(Board board, Position from, List<Move> moves) {
        int homeRank = color() == Color.WHITE ? 0 : Position.BOARD_SIZE - 1;
        if (from.file() != START_FILE || from.rank() != homeRank) {
            return;
        }
        char kingside = color() == Color.WHITE ? 'K' : 'k';
        char queenside = color() == Color.WHITE ? 'Q' : 'q';

        // Kingside: f and g empty, rook on h.
        if (board.hasCastlingRight(kingside)
                && emptyFiles(board, homeRank, 5, 6)
                && ownRookOn(board, new Position(7, homeRank))) {
            moves.add(Move.quiet(from, new Position(6, homeRank), this));
        }
        // Queenside: b, c and d empty, rook on a.
        if (board.hasCastlingRight(queenside)
                && emptyFiles(board, homeRank, 1, 3)
                && ownRookOn(board, new Position(0, homeRank))) {
            moves.add(Move.quiet(from, new Position(2, homeRank), this));
        }
    }

    private static boolean emptyFiles(Board board, int rank, int firstFile, int lastFile) {
        for (int file = firstFile; file <= lastFile; file++) {
            if (!board.isEmpty(new Position(file, rank))) {
                return false;
            }
        }
        return true;
    }

    private boolean ownRookOn(Board board, Position square) {
        Piece piece = board.pieceAt(square);
        return piece != null && piece.type() == PieceType.ROOK && piece.color() == color();
    }
}
