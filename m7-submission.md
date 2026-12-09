# M7 Submission

## 1. Group

Ivelisse Garcia (GitHub: `ivelisseg5`)

## 2. Tools

- **Agent:** Claude Code in VS Code, run inside my repo, so it read `CLAUDE.md`, which points to `AGENTS.md`.
- **Model:** Claude Opus 5.5
- I also used a separate Claude Code chat to help me understand the handout,
  draft `AGENTS.md`, and draft this file. 

## 3. Other view

The word is **`ansi`**: `java -cp target/classes edu.sfsu.csc413.chess.Main ansi`

`AnsiView` is a terminal board in ANSI colour with a box grid around it. It
flips to whoever's turn it is, so Black sees rank 1 at the top
(`AnsiView.java:113`). It also highlights the last move and makes the king's
square red when it's in check. It works like `ConsoleView`: `start` just calls
`runLoop()` (`AnsiView.java:86-88`), and `nextAction` reads a line and passes it
to `PlayerAction.parse` (`AnsiView.java:91-96`). It only uses the JDK.

## 4. Runs

| Branch | Request | What changed from the last run |
|---|---|---|
| `m7-run-1` | Copied word for word below. | First run. I branched off `main` at `64fc37b`, after committing `AGENTS.md` and `CLAUDE.md`. |

My request for `m7-run-1`, word for word:

> Add two new views that implement BoardView, following AGENTS.md.
>
> A Swing view, started with swing: an 8×8 board where every piece is easy to see on both square colours. The player clicks a piece, then a destination square. Show whose turn it is, check, checkmate, stalemate, and illegal-move messages. Add an Undo button. Promotion must not crash; always choosing a queen is fine.
> A terminal view in ANSI colour, started with ansi, drawn from the side to move, playable to the end of a game. Update Main to choose views with a switch. Run ./mvnw test when you're done, and tell me what you could not test

The run made commit `b795338` ("M7 run 1: SwingView and AnsiView"). It added
`SwingView`, `AnsiView`, `SwingViewTest`, `AnsiViewTest`, and the `switch` in
`Main`. I kept it and merged it into `main`. After that I added the grid to
`AnsiView` myself (`2db8875`, see §8).

**What I checked:**

- `./mvnw test`: 92 green, which is the original 83 plus 9 new view tests. I
  didn't change or delete any of the old tests.
- `git diff --stat submit-m6 HEAD` only shows new files in `view/` and the view
  tests, plus `Main.java`, `AGENTS.md`, `CLAUDE.md`, and `docs/milestones/m7.md`.
- I searched both new views for `game.play`, `undoLastMove`, `.apply(`, and
  `.place(`. Nothing came up. `SwingView` also doesn't have `runLoop` anywhere.
- I played Fool's Mate (`f2f3`, `e7e5`, `g2g4`, `d8h4`) in the Swing window with
  the console open, along with one illegal move and one Undo. It ended on
  "Checkmate — Black wins" ([screenshot](https://github.com/asobhy04/CSC413/issues/3#issue-6439697691)).

## 5. `AGENTS.md`

**Rule I added:** `AGENTS.md:36-38`. *"`close()` must keep the window open so
the result can be read. It may disable board input, but it must not call
`dispose()` or `System.exit`."*

**Why:** I added this before my first run, after reading my own controller.
In `GameController.handle` (`GameController.java:90-93`), when the game ends the
controller calls `announceResult()` and then right after that `view.close()`.
For the console that doesn't matter, but for a window the obvious thing to put
in `close()` is `frame.dispose()`. That would close the window right when
"Checkmate" shows up, so you'd never actually see who won. The handout doesn't
mention this; it's just how my controller works, so I wanted to warn the agent.

**Did it work:** yes. `SwingView.close()` (`SwingView.java:132-138`) sets
`closed = true`, clears the selection, and refreshes. After that,
`squareClicked` returns right away (`SwingView.java:212`), and the Undo button
gets disabled (`SwingView.java:182`). The window stays open and shows
"Checkmate — Black wins".

I also added `AGENTS.md:30-34` for a similar reason. My `start()` calls
`view.render(game)` before `view.start(this)` (`GameController.java:45-49`), so
if a view only builds its window in `start`, `render` gets called before the
window exists.

## 6. Review

**1. Turning a mouse click into a square: `SwingView.java:283-285` and `:313-320`**

- *What it does:* `mousePressed` divides the click x/y by the square size with
  `Math.floorDiv`, and ignores anything outside 0–7 (like clicking on the
  coordinate labels). Then `squareAt(column, row)` returns
  `new Position(column, 7 - row)`, because screen rows go down while ranks go up.
- *How I checked it:* I put a breakpoint on `:319`, clicked e2, and got
  `column = 4`, `row = 6`, which turned into `Position[file=4, rank=1]` (see §9).
  There's also a test for the corners,
  `SwingViewTest.topLeftScreenCellIsA8AndBottomRightIsH1` (`SwingViewTest.java:45`).
- *Decision:* **kept.** It's correct. Because of `floorDiv` and the bounds check,
  clicking in the margin just does nothing instead of crashing with an
  `IllegalArgumentException` from `Position`.

**2. `render` getting called before `start`, and threads: `SwingView.java:84-112`, `:177-184`, `:292-298`**

- *What it does:* `render`, `showMessage`, `start`, and `close` all go through
  `onEventThread`. If you're not already on Swing's thread, it uses
  `invokeLater`. My controller calls `render` from `main` before `start`
  (`GameController.java:47-48`), so both of those get queued on the Swing thread
  in order. `refresh()` just returns while `frame == null`, and `start` calls
  `refresh()` again once the window is built.
- *How I checked it:* I followed the order through `GameController.start()` and
  opened the window a bunch of times. The board showed up every time, and nothing
  was printed on `AWT-EventQueue-0`. `start` returns without calling `runLoop`,
  and searching the file for `runLoop` finds nothing.
- *Decision:* **kept.** This was the exact problem I warned about in
  `AGENTS.md:30-34`, and the run handled it right.

**3. Figuring out which moves are legal: `SwingView.java:231-241` and `:263-274`**

- *What it does:* `legalTargets` and `isLegalDestination` just filter
  `game.legalMoves()` by `from` and `to`. The view doesn't work out any chess
  rules itself. If the second click is legal, it sends
  `new PlayerAction.Move(from + to)` to `controller.handle`. If not, the view
  shows "Not a legal move" itself (`:240`) and never sends it to the controller.
- *How I checked it:* I read both methods with the "legal moves only come from
  `game.legalMoves()`" rule in mind, and searched for `game.play` and
  `undoLastMove` (none). `SwingViewTest.anIllegalDestinationIsReportedAndNotSent`
  (`SwingViewTest.java:62`) tests the illegal case, and I also tried an illegal
  move myself in the window.
- *Decision:* **kept.** The one thing I thought about was that the view writes
  its own "Not a legal move" message instead of letting the controller do it.
  I kept it anyway because the check still comes from `game.legalMoves()`. It
  also means the view can clear `selected` without sending a move that's going
  to fail anyway.

**4. Promotion: `SwingView.java:232-236`**

- *What it does:* it always sends the 4-character move, like `e7e8`. In
  `GameController.playMove` (`GameController.java:101-106`), if a 4-character
  move doesn't match anything, the controller tries again with
  `view.promotionChoice(game)`. `SwingView` doesn't override that, so it gets
  the default, which is queen.
- *How I checked it:* I followed the call into `GameController.playMove` and
  looked at the default `promotionChoice` in `BoardView`.
- *Decision:* **kept.** The handout says always picking a queen is fine, and
  this way there's no dialog to deal with.

## 7. Comparison

| Question | Mine (`SwingView`) | Ivelisse's `BorderedView` |
|---|---|---|
| Where the half-finished move lives | In a field, `private Position selected` (`SwingView.java:77`). It's set in `select` (`:246-255`) and cleared after a move, an illegal click, clicking the same square again, Undo (`:155`), or `close` (`:135`). | There isn't one. It's a terminal view, so you type the whole move at once, and `nextAction` sends it straight to `PlayerAction.parse` (`BorderedView.java:107-113`). Its only fields are `out` and `in` (`:44-45`). |
| How it finds legal moves | `game.legalMoves()` filtered by `m.from()` (`legalTargets`, `:263-269`) and by `from` + `to` (`isLegalDestination`, `:271-274`). The same list is used to draw the dots (`:356`). | It doesn't look them up. It never calls `legalMoves()`; it just sends whatever you typed to the controller (`:112`), and `GameController.playMove` rejects it if `game.findLegalMove` can't match it (`GameController.java:101-106`). |
| What it does on promotion | Sends the 4-character move, and the controller asks `promotionChoice`, which defaults to queen (`:232-236`). No dialog. | You can type the piece yourself (like `e7e8n`), since `PlayerAction.parse` keeps the whole string. If you only type 4 characters it uses the default `promotionChoice`, which is queen. She doesn't override it. |
| Easier to change | More code, but each part is its own small method (`squareAt`, `squareClicked`, `legalTargets`, `statusText`), so a change usually only touches one of them. | Shorter and simpler. All the drawing is in one `render` method (`:59-90`), with the board loop at `:68-85` and the piece glyph at `:80`. Layout changes are quick, but everything is in that one method. The status line also just prints the raw enum, like `CHECK` (`:89`). |

**Which one I kept and why:** I kept mine, mostly because it fits better with
the rest of my code. It works the same way as my controller and console views:
everything goes through `controller.handle(...)`, just like
`GameController.runLoop()` does for `ConsoleView`. A click sends the same
4-character move a console player would type (`SwingView.java:232-236`), so the
controller treats a click exactly like typing `e2e4`. That includes the
promotion fallback in `GameController.java:101-106`, so I didn't have to add
anything to the controller or `BoardView`.

It's also easier for me to implement, maintain, and keep track of:

- **Implement:** each job is its own small method. `squareAt` converts screen
  coordinates (`:283-285`), `squareClicked` handles a click (`:211-244`),
  `legalTargets` and `isLegalDestination` find legal moves (`:263-274`), and
  `statusText` writes the status (`:187-195`). If I want to change something, I
  usually only need to edit one of these.
- **Maintain:** the only state the view keeps is `selected` (`SwingView.java:77`)
  and `closed` for after the game ends. Everything else is read from `Game`
  every time it repaints, so there's no separate copy of the board that could
  get out of sync with the model.
- **Track:** state only changes in a few places: `squareClicked`, the Undo
  listener (`:154-157`), and `close` (`:132-138`). That's why one breakpoint at
  `:319` was enough to follow a whole move in §9. The package-private methods
  `attach`, `squareClicked`, and `selectedSquare` also let `SwingViewTest` test
  clicking without opening a window.

Her `BorderedView` is a terminal view where the controller drives (`start` calls
`controller.runLoop()`, `BorderedView.java:102-104`). So it doesn't have any
click state or legal-move lookup to compare with mine. It also couldn't replace
my Swing view, since a Swing view isn't allowed to call `runLoop`. It's really
closer to my `AnsiView`, which is set up the same way (`AnsiView.java:86-96`).

I didn't keep her whole view, but I did use her grid idea. The box around the
board was the thing I liked most compared to what my run made, so I wrote my own
version of it in `AnsiView` (see §8). It makes the board easier to read even
without colours.

## 8. Applied

**What I took:** the box-drawing grid around the board, from Ivelisse Garcia's
(`ivelisseg5`) `BorderedView`. Her grid strings are at `BorderedView.java:37-42`
(`TOP`, `MIDDLE`, `BOTTOM`, `INDENT`). She prints the top edge at `:66` and the
line under each rank at `:84`.

**Where it is in my code:** commit `2db8875`. I put it in my terminal view,
`AnsiView`, not the Swing one. The strings are at `AnsiView.java:48-55` (`TOP`,
`MIDDLE`, `BOTTOM`, `INDENT`). The `│` on the left of each rank is at
`:127-128`, the `│` after each square is at `:152`, and the line under each rank
is at `:156-157`. I also had to move the file letters so they're centred over
the wider squares (`:164-171`), and I updated my `AnsiViewTest.theBoardIsDrawnFromTheSideToMove`
(`AnsiViewTest.java:45`) to expect the grid.

**Why:** my run's `AnsiView` only really looks right in a terminal that supports
24-bit colour. With the grid, you can still tell the squares apart even when the
colours don't show. I wrote it myself from the idea, not by copying her code,
and I credit her in the comment at `AnsiView.java:18-19`.

## 9. Debugger evidence

I didn't run into an actual bug, so I put breakpoints in the click handler and
followed one move (`e2e4`) through the Swing view using the VS Code Java
debugger, with the `Main swing` launch config.

**Breakpoints**

- `SwingView.java:319`, inside `mousePressed`. This is where the mouse position
  turns into a board square: `squareClicked(squareAt(column, row))`.
- `SwingView.java:232`, inside `squareClicked`. This is where the second click
  turns into the move string: `String notation = selected.toString() + square;`.

**What I predicted:** the board is drawn from White's side, so the top row on
screen is rank 8. Screen rows count down but ranks count up, and `squareAt` at
`SwingView.java:283-285` returns `new Position(column, 7 - row)`. So I expected:

| Click | `column` | `row` | `squareAt(column, row)` |
|---|---|---|---|
| e2 | 4 | 6 | `Position[file=4, rank=1]` |
| e4 | 4 | 4 | `Position[file=4, rank=3]` |

I also expected `selected` to hold e2 after the first click, and `notation` to be
`"e2e4"` on the second click, which then gets sent to the controller as
`new PlayerAction.Move("e2e4")` at `SwingView.java:236`.

**What I actually saw**

1. **Clicked e2, paused at line 319.** In the Variables pane, `column = 4` and
   `row = 6`. The Call Stack showed `BoardPanel$1.mousePressed` running on
   `AWT-EventQueue-0`, so the click is handled on Swing's thread, not `main`.

   Screenshot: [paused at SwingView.java:319 after clicking e2](https://github.com/asobhy04/CSC413/issues/1#issue-6439601408)

2. **Stepped into `squareClicked`.** `square` was `Position[file=4, rank=1]` (e2)
   and `selected` was `null`, so it went into the first-click branch
   (`SwingView.java:219-225`) and called `select(...)`. After that, `selected`
   was `Position[file=4, rank=1]`, and the window highlighted e2 with dots on e3
   and e4.

   Screenshot: [stepping into squareClicked, selected = e2](https://github.com/asobhy04/CSC413/issues/2#issue-6439627915)

**Result:** both values I watched matched what I predicted. So the row-to-rank
flip in `squareAt` is right, and the click handler just sets `selected` and
returns, with no waiting or looping. The actual move is played by
`GameController.handle`, not the view.
