package edu.sfsu.csc413.chess.model;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Board stores which piece is on which square. An empty square is just null.
 *
 * <p>M8: it also stores the two things FEN keeps beside the pieces, because
 * the pieces can't be asked for them any other way: the castling rights
 * ("KQkq" style) and the en passant square (the square a pawn just skipped).
 * No move rules in here; {@link #apply} and {@link #undo} only keep these two
 * up to date.
 */
public class Board {

    /** Indexed [file][rank], both 0-based — the same order as Position. */
    private final Piece[][] squares =
            new Piece[Position.BOARD_SIZE][Position.BOARD_SIZE];

    /** Castling rights in FEN form, e.g. "KQkq", "Kq", or "" for none. */
    private String castlingRights = "";

    /** The square a pawn skipped on the last move, or null. */
    private Position enPassantSquare;

    /**
     * The rights and en passant square from before each applied move, newest
     * on top. undo pops one, so apply/undo must be called in matching pairs,
     * last applied first undone, which is how Game and MoveGenerator use them.
     */
    private final Deque<SavedState> saved = new ArrayDeque<>();

    private record SavedState(String castlingRights, Position enPassantSquare) {
    }

    /** makes an empty board, with no castling rights and no en passant square */
    public Board() {
    }

    /** Castling rights in FEN form ("KQkq", "Kq", ...), or "-" if none are left. */
    public String castlingRights() {
        return castlingRights.isEmpty() ? "-" : castlingRights;
    }

    /** True if this right ('K', 'Q', 'k' or 'q') has not been lost yet. */
    public boolean hasCastlingRight(char right) {
        return castlingRights.indexOf(right) >= 0;
    }

    /**
     * Sets the castling rights from a FEN field like "KQkq" or "-".
     *
     * @throws IllegalArgumentException for any letter other than K, Q, k, q
     */
    public void setCastlingRights(String rights) {
        if (rights.equals("-")) {
            castlingRights = "";
            return;
        }
        StringBuilder kept = new StringBuilder();
        for (char right : "KQkq".toCharArray()) {
            if (rights.indexOf(right) >= 0) {
                kept.append(right);
            }
        }
        if (kept.length() != rights.length()) {
            throw new IllegalArgumentException("Bad castling rights: " + rights);
        }
        castlingRights = kept.toString();
    }

    /** The square a pawn skipped on the last move, or null if there isn't one. */
    public Position enPassantSquare() {
        return enPassantSquare;
    }

    /** Sets the en passant square; null means none. */
    public void setEnPassantSquare(Position square) {
        enPassantSquare = square;
    }

    /** returns the piece on that square, or null if nothing is there */
    public Piece pieceAt(Position position) {
        return squares[position.file()][position.rank()];
    }

    public boolean isEmpty(Position position) {
        return pieceAt(position) == null;
    }

    /** puts a piece on a square (replaces whatever was there). null clears it. */
    public void place(Position position, Piece piece) {
        squares[position.file()][position.rank()] = piece;
    }

    /**
     * lifts the piece off "from" and sets it down on "to" (whatever was on "to"
     * is gone). doesn't check anything, Game decides if the move is allowed.
     * a promotion puts down the new piece instead of the pawn.
     *
     * <p>M8: also saves the castling rights and en passant square, then
     * updates them for this move.
     */
    public void apply(Move move) {
        saved.push(new SavedState(castlingRights, enPassantSquare));

        Piece arriving = move.isPromotion()
                ? createPromoted(move.promotesTo(), move.moved().color())
                : move.moved();
        place(move.from(), null);
        place(move.to(), arriving);

        // M8: en passant removes the pawn beside, not one on the landing square.
        if (move.enPassant()) {
            place(move.capturedSquare(), null);
        }

        // M8: a castle also jumps the rook over the king.
        if (move.isCastle()) {
            Piece rook = pieceAt(move.castlingRookFrom());
            place(move.castlingRookFrom(), null);
            place(move.castlingRookTo(), rook);
        }

        updateCastlingRights(move);
        updateEnPassantSquare(move);
    }

    /**
     * puts "moved" back on "from" and "captured" (null for a quiet move) back on "to".
     * M8: also puts back the castling rights and en passant square from before the move.
     */
    public void undo(Move move) {
        place(move.from(), move.moved());
        // M8: for en passant the landing square was empty, and the captured
        // pawn goes back beside it. For every other move these are the same.
        place(move.to(), null);
        place(move.capturedSquare(), move.captured());

        // M8: put the castled rook back in its corner.
        if (move.isCastle()) {
            Piece rook = pieceAt(move.castlingRookTo());
            place(move.castlingRookTo(), null);
            place(move.castlingRookFrom(), rook);
        }

        // null only if undo is called without a matching apply (some older
        // tests place pieces by hand); then there is nothing to restore.
        SavedState before = saved.poll();
        if (before != null) {
            castlingRights = before.castlingRights();
            enPassantSquare = before.enPassantSquare();
        }
    }

    /**
     * A king move loses both of that side's rights. A move from or to a
     * rook's starting corner loses that corner's right: either the rook left,
     * or it was captured there (or was already gone).
     */
    private void updateCastlingRights(Move move) {
        if (move.moved().type() == PieceType.KING) {
            removeRights(move.moved().color() == Color.WHITE ? "KQ" : "kq");
        }
        removeRights(cornerRight(move.from()));
        removeRights(cornerRight(move.to()));
    }

    /** The right tied to a rook's starting corner, or "" for any other square. */
    private static String cornerRight(Position square) {
        int last = Position.BOARD_SIZE - 1;
        boolean kingside = square.file() == last;
        if (!kingside && square.file() != 0) {
            return "";
        }
        if (square.rank() == 0) {
            return kingside ? "K" : "Q";   // h1 / a1
        }
        if (square.rank() == last) {
            return kingside ? "k" : "q";   // h8 / a8
        }
        return "";
    }

    private void removeRights(String rights) {
        if (castlingRights.isEmpty()) {
            return;
        }
        for (char right : rights.toCharArray()) {
            castlingRights = castlingRights.replace(String.valueOf(right), "");
        }
    }

    /** Only a pawn that just moved two squares leaves an en passant square. */
    private void updateEnPassantSquare(Move move) {
        enPassantSquare = null;
        int rankDistance = move.to().rank() - move.from().rank();
        if (move.moved().type() == PieceType.PAWN && Math.abs(rankDistance) == 2) {
            enPassantSquare = new Position(move.from().file(), move.from().rank() + rankDistance / 2);
        }
    }

    /**
     * the piece a pawn promotes into. I chose a private switch here instead of
     * calling PieceFactory.create, because that would make model depend on
     * factory (arrow pointing the wrong way). the cost: this duplicates four
     * cases from PieceFactory, and a new PieceType won't break the build here,
     * it falls into the throw instead.
     */
    private static Piece createPromoted(PieceType type, Color color) {
        return switch (type) {
            case QUEEN -> new Queen(color);
            case ROOK -> new Rook(color);
            case BISHOP -> new Bishop(color);
            case KNIGHT -> new Knight(color);
            default -> throw new IllegalArgumentException("Cannot promote to " + type);
        };
    }

    /** every square that has a piece of the given color */
    public List<Position> positionsOf(Color color) {
        List<Position> result = new ArrayList<>();
        for (int file = 0; file < Position.BOARD_SIZE; file++) {
            for (int rank = 0; rank < Position.BOARD_SIZE; rank++) {
                Piece piece = squares[file][rank];
                if (piece != null && piece.color() == color) {
                    result.add(new Position(file, rank));
                }
            }
        }
        return result;
    }

    /**
     * the square the king of this color is on, or null if there's no king.
     * a real game always has both kings but the tests set up boards without
     * them, so null is a normal answer here and not an error.
     */
    public Position kingPosition(Color color) {
        for (Position position : positionsOf(color)) {
            if (pieceAt(position).type() == PieceType.KING) {
                return position;
            }
        }
        return null;
    }

    /**
     * FEN placement field, e.g. "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR".
     * Goes from rank 8 down to rank 1, and empty squares in a row get
     * counted into one digit.
     */
    @Override
    public String toString() {
        StringBuilder fen = new StringBuilder();
        for (int rank = Position.BOARD_SIZE - 1; rank >= 0; rank--) {
            int emptyCount = 0;
            for (int file = 0; file < Position.BOARD_SIZE; file++) {
                Piece piece = squares[file][rank];
                if (piece == null) {
                    emptyCount++;
                } else {
                    if (emptyCount > 0) {
                        fen.append(emptyCount);
                        emptyCount = 0;
                    }
                    fen.append(piece.symbol());
                }
            }
            // don't forget empties at the end of the rank
            if (emptyCount > 0) {
                fen.append(emptyCount);
            }
            // no slash after rank 1
            if (rank > 0) {
                fen.append('/');
            }
        }
        return fen.toString();
    }
}
