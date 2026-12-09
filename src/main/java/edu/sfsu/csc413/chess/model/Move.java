package edu.sfsu.csc413.chess.model;

/**
 * A single move: which piece went where, and what happened as a result.
 *
 * <p>A move records enough information to be <em>undone</em>. That is why
 * {@code captured} is stored here rather than being recomputed later — once the
 * move has been applied, the board no longer knows what used to stand on the
 * destination square. In Week 10 this record becomes the payload of the Command
 * pattern, and {@code captured} is exactly what makes {@code undo()} possible.
 *
 * <p>Fields other than {@code from}, {@code to}, and {@code moved} are optional:
 * {@code captured} and {@code promotesTo} are {@code null} when they do not
 * apply. Use the static factory methods below rather than the canonical
 * constructor; they read better at the call site and document intent.
 *
 * @param from        the square the piece left
 * @param to          the square the piece arrived on
 * @param moved       the piece that moved
 * @param captured    the piece removed by this move, or null for a quiet move
 * @param promotesTo  the type a pawn became, or null if this is not a promotion
 * @param enPassant   M8: true if this is an en passant capture, where the
 *                    captured pawn is beside {@code from}, not on {@code to}
 */
public record Move(Position from, Position to, Piece moved, Piece captured, PieceType promotesTo,
                   boolean enPassant) {

    /** Every move that isn't en passant, as before M8. */
    public Move(Position from, Position to, Piece moved, Piece captured, PieceType promotesTo) {
        this(from, to, moved, captured, promotesTo, false);
    }

    /**
     * M8: a pawn capturing a pawn that just moved two squares. It lands on
     * the skipped square, and {@code captured} is removed from beside it.
     */
    public static Move enPassant(Position from, Position to, Piece moved, Piece captured) {
        return new Move(from, to, moved, captured, null, true);
    }

    /**
     * Where the captured piece stood. The same as {@code to}, except for en
     * passant, where it is the square beside {@code from} on the same rank.
     */
    public Position capturedSquare() {
        return enPassant ? new Position(to.file(), from.rank()) : to;
    }

    /**
     * A move to an empty square.
     */
    public static Move quiet(Position from, Position to, Piece moved) {
        return new Move(from, to, moved, null, null);
    }

    /**
     * A move that removes an enemy piece from the destination square.
     */
    public static Move capture(Position from, Position to, Piece moved, Piece captured) {
        return new Move(from, to, moved, captured, null);
    }

    /**
     * A pawn reaching the far rank and becoming {@code promotesTo}.
     */
    public static Move promotion(Position from, Position to, Piece moved, Piece captured, PieceType promotesTo) {
        return new Move(from, to, moved, captured, promotesTo);
    }

    public boolean isCapture() {
        return captured != null;
    }

    public boolean isPromotion() {
        return promotesTo != null;
    }

    /**
     * M8: a castle is the only move where a king goes two files sideways, so
     * that is how one is recognised. The rook's part of the move is worked
     * out from this (see {@link #castlingRookFrom()} and
     * {@link #castlingRookTo()}), not stored.
     */
    public boolean isCastle() {
        return moved.type() == PieceType.KING && Math.abs(to.file() - from.file()) == 2;
    }

    /** For a castle: the rook's corner (h-file kingside, a-file queenside). */
    public Position castlingRookFrom() {
        int file = to.file() > from.file() ? Position.BOARD_SIZE - 1 : 0;
        return new Position(file, from.rank());
    }

    /** For a castle: the square the king crosses, which is where the rook lands. */
    public Position castlingRookTo() {
        return new Position((from.file() + to.file()) / 2, from.rank());
    }

    /**
     * This move in the long algebraic notation the console UI reads and writes,
     * e.g. {@code "e2e4"} or {@code "e7e8q"} for a promotion.
     */
    @Override
    public String toString() {
        String result = from.toString() + to.toString();
        // add the promotion letter at the end, lowercase (e7e8q not e7e8Q)
        if (isPromotion()) {
            result += Character.toLowerCase(promotesTo.symbol());
        }
        return result;
    }
}
