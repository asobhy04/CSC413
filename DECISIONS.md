# Decisions

Design choices for M8 (castling, en passant, FEN loading), written when
each one was made.

## 1. Castling rights

**Context.** To castle, the engine has to know if the king or that rook has
ever moved. `Board` was just a grid of pieces, so it could see a rook on h1
but not whether it had moved and come back. `Game.history()` had the moves,
but `Piece.pseudoLegalMoves(Board, Position)` and
`MoveGenerator.legalMoves(Board, Color)` never see a `Game`.

**Options.**
- Work it out from `Game.history()` every time. That means passing the
  history down to every piece, which changes every `pseudoLegalMoves`
  signature, and scanning the whole history on every move.
- Four booleans on `King` and `Rook` ("has moved"). But a rook captured on
  h1 has to take away a right too, and the pieces would need undo logic.
- Store the rights on `Board`, the same way FEN does (`KQkq`).

**Decision.** Stored on `Board` as a FEN-style string
(`Board.java:24`). A new game gets `KQkq` (`BoardFactory.java:29`), and
`Fen.load` sets it from field 3 (`Fen.java:38`). In `Board.apply`:
- a king move removes both of that side's rights;
- any move *from or to* a rook's corner (a1, h1, a8, h8) removes that
  corner's right (`cornerRight`, `Board.java:173`). That covers the rook
  moving away and an enemy capturing it on its corner with one rule.

The rights only say castling isn't ruled out yet. `King` still checks that
the squares between are empty and the rook is really there, and
`MoveGenerator` checks for attacks.

**How we'd know it's wrong.** Kiwipete depth 1 would be 46, not 48, if
castling never shows up. Depth 2 or 3 would be off if a captured rook
didn't remove its right. `FenTest.capturedRookLosesItsRight`,
`kingMoveLosesBothRights` and `rookMoveLosesOneRight` test each rule.

## 2. En passant

**Context.** En passant is only legal right after an enemy pawn moves two
squares, and only on that next move. Nothing in the engine remembered the
last move, and `Pawn` only gets the board.

**Options.**
- Look at the last move in `Game.history()`. Same problem as castling: the
  pawn can't see `Game`.
- Store the en passant square on `Board`, like FEN's field 4.

**Decision.** `Board` stores the en passant square (`Board.java:27`).
`updateEnPassantSquare` (`Board.java:198`) clears it after every move and
sets it to the skipped square when a pawn moves two. Because it's cleared
after every other move, "only on the very next move" happens on its own.
`Pawn` makes the capture when a diagonal square is empty, equals the en
passant square, and has an enemy pawn beside it. `Fen.load` sets it from
field 4 (`Fen.java:41`).

**How we'd know it's wrong.** Kiwipete depth 2 is 2,038 instead of 2,039
without en passant (the missing move is black's `b4a3` after `a2a4`).
Position 3 depths 3 and 4 catch an en passant capture that leaves the king
in check along the rank, because both pawns leave the rank at once.
`EnPassantTest.onlyNextMove` and `notIfItExposesTheKing` test those two
rules directly.

## 3. How castles and en passant are stored as a `Move`, and how undo works

**Context.** `Board.undo` used to put `moved` back on `from` and
`captured` back on `to`. That isn't enough anymore: a castle also moves a
rook, en passant captures a pawn that isn't on `to`, and the castling
rights and en passant square have to go back to what they were.

**Options.**
- Add a "move kind" field and the old rights and en passant square to
  `Move`, so every move carries everything it needs to undo itself.
- Work out what kind of move it is from the squares where possible, and
  keep the old rights and en passant square on a stack inside `Board`.

**Decision.** The second one.
- **Castle:** no new field. `Move.isCastle()` is true when a king moves
  two files, which only a castle can do. The rook's squares come from
  `castlingRookFrom()` and `castlingRookTo()`. `apply` jumps the rook
  (`Board.java:122`) and `undo` puts it back (`Board.java:144`).
- **En passant:** one new field, `enPassant`, on `Move`, because it looks
  exactly like a normal pawn capture if you only look at the squares.
  `capturedSquare()` gives the square beside `from`. `apply` removes the
  pawn there (`Board.java:118`), and `undo` puts it back there.
- **Rights and en passant square:** `apply` pushes the old values onto a
  stack (`Board.java:34`), and `undo` pops them. `Game.undoLastMove` didn't
  change at all; it still just calls `board.undo`.

The cost: `undo` only works if moves are undone in the reverse order they
were applied. `Game`, `MoveGenerator.legalMoves` and `Perft` all do that.

**How we'd know it's wrong.** `FenTest.perftLeavesGameUnchanged` checks
the board, side to move, history, rights and en passant square after
`Perft.count`. `FenTest.legalMovesLeaveStateAlone` checks that just
listing the legal moves doesn't lose a right. That would happen if undo
forgot to restore it, since `legalMoves` tries and undoes every move.
`CastlingTest.castleMovesRookAndUndoes` and `EnPassantTest.undoRestoresPawn`
check the rook and the captured pawn go back.

## 4. Where the castling check rules live

**Context.** A king can't castle out of check, through an attacked square,
or into one. Checking that needs `MoveGenerator.isAttacked`, which is in
`engine`, but castling moves are made in `King`, which is in `model`, and
`model` can't depend on `engine`.

**Options.**
- Move `isAttacked` into `model`, or pass it into `King`.
- Let `King` generate any castle where the right exists and the squares
  are empty, and have `MoveGenerator.legalMoves` drop the ones that break
  the check rules.

**Decision.** The second one (`MoveGenerator.java:49`). It skips a castle
if the king is in check or the square it crosses is attacked. Landing in
check is already caught by the normal filter, like any other move. `King`
also got its own `attacks` (`King.java:41`), so a king only attacks the 8
squares around it. Otherwise the default `Piece.attacks` would ask
`pseudoLegalMoves`, which now includes castling, and the king would
"attack" g1 and c1.

**How we'd know it's wrong.** Taking out the crossing check makes Kiwipete
depth 2 go from 2,039 to 2,043: four knight moves each give black an
illegal castle (see `m8-submission.md`, section 6). `CastlingTest`
covers out of check, through check and into check one at a time.
