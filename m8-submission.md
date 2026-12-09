# M8 submission

## 1. Group

Ali Sobhy (asobhy04), with Ivelisse Garcia (ivelisseg5).

## 2. Tools

Claude, model Claude Opus 5.5.

## 3. The gap

### Before I changed anything

**What my engine doesn't remember**

For castling, the engine needs to know if the king or the rook has moved
yet. My `Board` is just a grid of pieces (`Board.java:13`). It can tell
there's a rook on h1, but not if that rook has moved before and came back.

For en passant, the engine needs to know if the last move was a pawn moving
two squares, and which square it jumped over. Nothing saves that.

`Game.history()` has all the moves, so the info is technically there. The
problem is that the code that makes the moves can't see it.
`pseudoLegalMoves` only gets a board and a square (`Piece.java:39`), and
`MoveGenerator.legalMoves` only gets a board and a color. Neither one gets
the `Game`.

I actually wrote comments about this back in M2. `King.java:9` says castling
"depends on history" and `Pawn.java:17` says en passant isn't done because
`Game` has the history.

Also, `Fen.load` skips the castling and en passant parts of the FEN string,
so a loaded position loses them too.

**My idea for fixing it**

FEN stores castling rights and the en passant square as part of the
position, not as a list of old moves. So I can put them on `Board`. That
way `pseudoLegalMoves(Board, Position)` doesn't need a new parameter, and
most of the piece classes don't change.

**Classes I think will change**

| Class | What changes | Why |
|---|---|---|
| `Board` | saves castling rights and the en passant square, and `apply`/`undo` update them | it's the only thing the pieces can see |
| `Move` | saves what kind of move it is, and the state from before the move | so undo can put back the rook, the captured pawn, and the old rights |
| `King` | makes castling moves, and needs its own `attacks` | `Piece.attacks` (`Piece.java:42`) uses `pseudoLegalMoves`, so without this the king would "attack" g1 just by castling |
| `Pawn` | makes en passant moves | |
| `MoveGenerator` | stops castling out of check or through an attacked square | `isAttacked` is in `engine`, the pieces can't use it |
| `Fen` | reads the castling and en passant fields | |

**Classes I think won't change:** `Rook`, `Bishop`, `Knight`, `Queen`,
`Game`, `GameController`, and all the views. Castling is written as the
king's move (`e1g1`) and en passant as the pawn's move (`e5d6`), and
`Move.toString()` already prints from-square + to-square, so typing them
should just work.

**Predictions I can check**

1. Kiwipete depth 1 should go from 46 to 48 once castling works (the 2
   missing moves are white's two castles).
2. Position 3 depths 1 and 2 should still pass after en passant, because
   the en passant moves there are illegal (they would leave the king in
   check along rank 4).
3. Just asking for the legal moves shouldn't change the castling rights.
   `legalMoves` tries every move and undoes it, so if undo is broken, the
   rights would disappear for no reason.

### After the work

**What actually changed** (`git diff --stat 704b849 HEAD`, from the red
test to en passant): all six classes from my table (`Board`, `Move`,
`King`, `Pawn`, `MoveGenerator`, `Fen`), plus `BoardFactory`, which I
didn't expect. Everything on my "won't change" list really didn't change:
no other piece class, no `Game`, no controller, no view.

**What I got wrong:** I thought `Move` would carry the castling rights and
en passant square from before the move, so undo could put them back. It
didn't end up that way. `Board` keeps a stack of the old values instead
(`Board.java:108` pushes, `Board.java:152` pops), and `Move` only got one
new field, the `enPassant` flag. A castle doesn't need a field at all,
because `isCastle()` (`Move.java:84`) just checks if a king moved two
files.

**What I missed:**
- `BoardFactory.standard()` had to give a new game `KQkq`. A plain
  `new Board()` has no rights, so without that you could never castle in a
  normal game, only in a position loaded from FEN.
- I didn't think about old tests that call `board.undo` without a matching
  `apply`. `undo` uses `poll` instead of `pop` so it doesn't crash on an
  empty stack.

**My three predictions:** all three held. Kiwipete depth 1 went from 46 to
48 right after castling. Position 3 depths 1 and 2 passed before and after
en passant. And asking for the legal moves doesn't change the rights,
which `FenTest.legalMovesLeaveStateAlone` now checks.

## 4. Requests

**Request 1**

> Write PerftTest in src/test/java/edu/sfsu/csc413/chess/engine/ with all
> 11 perft counts from the M8 handout. Also add Fen.load(String) and
> Perft.count(Game, int) in engine/ so it compiles. Don't change any rules
> or existing tests.

**What came back:** `PerftTest` with all 11 counts as one
`@ParameterizedTest` with a `@CsvSource`. `Fen.load` read only the pieces
and the side to move. `Perft.count` plays each legal move with `game.play`,
counts from there, and takes it back with `game.undoLastMove`, so the game
ends the way it started. No rules changed. 103 tests ran and 5 failed: the
start position passed at all four depths, Kiwipete failed at all three,
and position 3 failed at depths 3 and 4. The whole run took about 2
minutes, mostly start depth 4 and Kiwipete depth 3.

**Request 2** — FEN reads castling and en passant

> Make Fen.load read the castling rights and en passant fields and store
> them on Board. Board's apply and undo should keep them correct. Don't add
> castling or en passant moves yet. All existing tests must still pass, and
> don't change or delete any test.

**What came back:** `Board` now saves the castling rights (like `"KQkq"`)
and the en passant square. `apply` saves both before each move and then
updates them: a king move removes both of that side's rights, a move from
or to a rook's corner (a1, h1, a8, h8) removes that corner's right, and a
pawn moving two squares sets the en passant square. `undo` puts the saved
values back. `Fen.load` reads fields 3 and 4, and `BoardFactory.standard()`
starts a new game with `KQkq`. It also added `FenTest` (10 new tests). All
113 tests ran: 108 passed, and the same 5 perft counts still failed with the
same numbers, which makes sense because there are no castling or en passant
moves yet.

**Request 3** — castling

> Add castling. The king moves two squares toward a rook, and the rook jumps
> to the square the king crossed. It's only legal if that castling right is
> still on the board, every square between them is empty, and the king isn't
> in check, doesn't cross an attacked square, and doesn't land on one. Write
> it as the king's move (e1g1, e1c1, e8g8, e8c8). Undo must put the rook
> back. Kiwipete depth 1 should go from 46 to 48. All existing tests must
> still pass, and don't change or delete any test.

**What came back:** `King` now makes the castling moves when the right is
there, the king and rook are on their starting squares, and the squares
between them are empty. It also got its own `attacks`, so the king only
attacks the 8 squares around it and not the castle squares. `MoveGenerator`
skips a castle if the king is in check or crosses an attacked square
(landing in check was already caught by the normal filter). `Board.apply`
jumps the rook over the king and `undo` puts it back. `Move` got
`isCastle()`, which is true when a king moves two files, so no new field
was needed. It added `CastlingTest` (10 tests). Kiwipete depth 1 went to 48.
123 tests ran and 4 failed: Kiwipete depths 2 and 3, and position 3 depths
3 and 4. Kiwipete depth 2 was 2,038 instead of 2,039. Dividing showed
`a2a4` had 43 instead of 44, and the missing move was black's `b4a3`, an
en passant capture. So castling was right and en passant was still missing.

**Request 4** — en passant

> Add en passant. A pawn that just moved two squares can be captured by an
> enemy pawn beside it, as if it had moved one. The capturing pawn lands on
> the square the other pawn skipped (the en passant square already stored on
> Board), and the pawn that moved two is removed. It's only legal on the
> very next move. Write it as the capturing pawn's move (e.g. e5d6). Undo
> must put the captured pawn back. All 11 perft counts should pass. All
> existing tests must still pass, and don't change or delete any test.

**What came back:** `Move` got an `enPassant` flag, because en passant
looks just like a normal pawn capture if you only look at the squares. The
old 5-argument constructor still works, so nothing else had to change.
`Pawn` makes the en passant move when the diagonal square is empty, is the
board's en passant square, and has an enemy pawn beside it. `Board.apply`
removes the pawn beside the landing square and `undo` puts it back there.
It added `EnPassantTest` (6 tests), including one where taking en passant
would leave the king in check along the rank. All 129 tests passed,
including all 11 perft counts. It also played a game in the console where
white took `e5d6` en passant and later castled `e1g1`.

## 5. The first red

| Position | Depth | Mine | Published |
|---|---|---|---|
| Kiwipete | 1 | 46 | 48 |
| Kiwipete | 2 | 1,865 | 2,039 |
| Kiwipete | 3 | 86,585 | 97,862 |
| Position 3 | 3 | 2,810 | 2,812 |
| Position 3 | 4 | 43,087 | 43,238 |

Depth 1 is short by exactly 2, which are white's two castles. The deeper
depths are short by a lot more because the missing castles and en passant
moves add up at every move. Position 3 only failed from depth 3 on. Its en
passant captures at depth 2 are all illegal anyway, so missing them didn't
matter yet. The start position passed at all four depths, like it should.

## 6. A bug perft found

Perft never caught a real bug after a change. The one time a count was off
after castling (Kiwipete depth 2 was 2,038 instead of 2,039), dividing
showed `a2a4` had 43 instead of 44, and the missing move was black's
`b4a3`. That was en passant, which didn't exist yet, so it wasn't a bug.

So I broke a rule on purpose: I let the king castle through an attacked
square by taking out the `isAttacked` check in `MoveGenerator.java:49-51`.

- **Position and depth:** Kiwipete. Depth 1 stayed 48. Depth 2 went from
  2,039 to 2,043 (+4). Depth 3 went from 97,862 to 98,196 (+334).
- **Dividing at depth 2:** four first moves were each one too high:
  `e5c6` 42 (should be 41), `e5d7` 46 (45), `e5f7` 45 (44), `e5g6` 43 (42).
- **The position after dividing:** all four are the white knight leaving
  e5 and landing where it attacks a square the black king has to cross.
  After `e5d7` the knight attacks f8, so black's `e8g8` should be illegal.
  After `e5g6` it also attacks f8. After `e5c6` and `e5f7` it attacks d8,
  so `e8c8` should be illegal. With the check gone, black got one extra
  castle in each.
- **The cause:** the castle was only checked for landing in check, not for
  crossing an attacked square.
- **The fix:** I put the check back (`git checkout` on that file) and the
  counts went back to 2,039.

Depth 1 didn't notice the break at all. You need at least depth 2 for the
other side to have a move that attacks a crossing square.

## 7. Review

**1. `Board.java:108` and `Board.java:152` (the saved-state stack)**
- **What it does:** `apply` saves the castling rights and en passant square
  before every move, and `undo` takes the last one back off.
- **How I checked it:** `FenTest.kingMoveLosesBothRights` (rights come
  back after undo), `FenTest.legalMovesLeaveStateAlone`, and
  `FenTest.perftLeavesGameUnchanged`, which checks the board, side to move,
  history, rights and en passant square after `Perft.count`.
- **Decision:** kept. It only works if every `undo` matches the last
  `apply`, but `Game`, `MoveGenerator` and `Perft` all work that way.

**2. `King.java:41` (`attacks` override)**
- **What it does:** says a king only attacks the 8 squares around it.
- **How I checked it:** read `Piece.attacks`. By default it asks
  `pseudoLegalMoves`, which now includes castling. Without this the king
  would "attack" g1 and c1 just because it could castle there, and
  `isAttacked` would be wrong. Kiwipete still passes with it.
- **Decision:** kept. I wouldn't have thought of this one myself.

**3. `Move.java:26` (the `enPassant` flag)**
- **What it does:** marks a move as en passant, so `Board` knows to remove
  the pawn beside the landing square (`capturedSquare()`, `Move.java:45`)
  instead of on it.
- **How I checked it:** looked for any code calling `new Move(...)` with 5
  arguments. There was none outside `Move`, and the old 5-argument
  constructor still works anyway. `EnPassantTest.undoRestoresPawn` checks
  the pawn goes back to d5, not d6.
- **Decision:** kept. Castling doesn't need a flag because a king moving
  two files can only be a castle, but en passant looks the same as a
  normal pawn capture if you only look at the squares.

**4. `MoveGenerator.java:49` (castling out of or through check)**
- **What it does:** skips a castle if the king is in check right now or
  the square it crosses is attacked.
- **How I checked it:** `CastlingTest.notOutOfCheck` and `notThroughCheck`,
  and the experiment in section 6 (taking it out adds 4 at Kiwipete depth
  2).
- **Decision:** kept. It has to be here and not in `King`, because
  `isAttacked` lives in `engine` and `model` can't use it.

## 8. Comparison

My groupmate's plan put the castling rights and en passant square on
`Board`, like mine. The difference is undo. They planned for each `Move` to
carry a marker for what kind of move it is, plus the castling rights and en
passant square from before the move, so undo reads them straight off the
move. Mine keeps them on a stack inside `Board` instead, and `Move` only
got the `enPassant` flag.

- **Mine:** smaller change to `Move`, and the pieces don't need to know the
  rights when they make a move. But the stack is hidden inside `Board`, and
  undo only works if moves are undone in the opposite order they were
  played. If someone ever calls `undo` out of order, it quietly restores
  the wrong state.
- **Theirs:** every `Move` can undo itself on its own, in any order, and
  you can see exactly what it changed. The cost is that every move has to
  copy the board's rights when it's created, and two moves with the same
  squares but made in different positions aren't `equals` anymore.
- **Which I'd rather maintain:** theirs for undo. "Each move knows how to
  undo itself" is easier to trust than a hidden stack that depends on call
  order. But I'd keep my `isCastle()` that works it out from the squares,
  since there's nothing to get out of sync.
