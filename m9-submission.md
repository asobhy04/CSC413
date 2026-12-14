# M9 submission

## 1. Group

| Member | GitHub | Part |
|---|---|---|
| Ali Sobhy | asobhy04 | 
| Ivelisse Garcia | ivelisseg5 | TODO: Ivelisse's part |

## 2. What we built

**Base goal:** a new view, `cinematic`, that plays the game like an anime
fight scene. It's the normal Swing board, plus a soundtrack and a narrator
who reacts to what happens on the board. The rules, the board and the
controller are unchanged. The only existing file that changed is
`Main.java`, which got one new `case` (`Main.java:30`).

- **Music:** the intro track (`Delirious`) plays once, then the `_loop`
  track repeats with no gap until the game ends. It stops at checkmate,
  stalemate or quit, and when the window is closed.
- **Narrator:** reacts to the game start, captures (three lines picked at
  random), queen captures, check, castling, en passant, promotion, undo,
  illegal moves, checkmate (a different line for each winner), stalemate,
  and every 4th plain move. Black gets the same lines as White, with its
  own name. The music drops while the narrator talks.

**Stretch goal:** a real voice. The narrator uses a voice model from Fish
Audio's text-to-speech API. The lines are exported as WAV files and
committed, so anyone who clones the repo hears the same voice with no API
key. If a line can't be played, the macOS voice says it instead.

**How to run it:**

```
./mvnw -q compile && java -cp target/classes edu.sfsu.csc413.chess.Main cinematic
```

The terminal prints which voice it's using (`Narrator: recorded voice.`).
To regenerate the voice lines (needs `FISH_API_KEY` and `FISH_VOICE_ID`
set):

```
java -cp target/classes edu.sfsu.csc413.chess.view.ExportNarration
```

## 3. The check

`./mvnw test`: 149 tests, all pass. No existing test was changed or
deleted.

- `src/test/java/edu/sfsu/csc413/chess/view/CinematicViewTest.java`
  (14 tests) plays real games through the real `GameController`, with a
  fake narrator that writes lines down instead of speaking, and no music
  files so the tests are silent. It checks the exact line for each event:
  first move, every 4th plain move, captures for both sides, queen
  captured, check, castling and en passant for both sides, White wins
  (Scholar's mate), Black wins (Fool's mate), undo and an illegal move. It
  also checks that every line spoken is in `NarrationScript.allLines()`,
  so no line is missing from the exported set, and that no two lines map
  to the same file.
- `src/test/java/edu/sfsu/csc413/chess/view/FishAudioNarratorTest.java`
  (6 tests) checks the JSON sent to Fish Audio, the WAV header repair, and
  the volume boost. It makes no network calls.
- **Checked by hand:** all 24 exported voice files open in Java Sound, and
  after the boost every one peaks at exactly -1 dBFS (before, they peaked
  around -8.5 dBFS). The two music WAVs have exactly as many frames as the
  MP3s' real audio (6,617,088 and 5,782,833), so the encoder padding is
  gone and the loop seam has no gap.
- `git diff --stat submit-m6 HEAD` only shows new files under `view/` and
  `src/test/.../view/`, `Main.java`, this file, and the audio under
  `src/main/resources/audio/` (see section 4). No file in `model/`,
  `engine/` or `factory/` changed, and the new view files contain no
  `game.play`, `undoLastMove` or `runLoop`.

## 4. What doesn't work

- **No test for promotion or stalemate.** Both lines are in the script and
  exported, but no test plays a game that reaches them.
- **Fast play cuts lines off.** An important line (capture, check, result)
  interrupts the one being spoken, and a plain-move line is skipped if the
  narrator is still talking. That's on purpose so the narrator doesn't fall
  behind, but if you move quickly you only hear the last line.
- **The "game start" line plays on White's first move,** not when the
  window opens. The window opens with music only.
- **The Swing view has no Quit button,** so the music only stops at
  checkmate, stalemate, or when you close the window.
- **The audio is big.** The two music WAVs are about 50 MB, because Java
  can't play MP3 without a library and the project is JDK-only. The voice
  lines add about 7 MB. They're the only files outside `view/` that
  `git diff --stat` shows.
- **The fallback voice only works on a Mac.** If the recorded lines are
  missing on Windows or Linux, the narrator is silent (the music still
  plays).
- **Live Fish Audio mode**, only used when `FISH_API_KEY` is set: a line
  that isn't cached yet is generated when it's needed, so the first time
  it can be a second or two late.
- **The voice is a clone of a real voice actor's voice,** made by a
  community model on Fish Audio. It's fine for a class project, but it
  should not be published as our own.

---

## Ali Sobhy (asobhy04) & Ivelisse Garcia (ivelisseg5)
## Worked on one machine, Pair Programming

### 5. Tools

Claude Code in VS Code, model Claude Opus 5.5.

### 6. What it broke

**The assumption:** a view just draws the board. `BoardView` gives a view
the current `Game` (`render`) and some text (`showMessage`). It never says
*what just happened*. A narrator needs to know that a move was a capture,
a castle or an undo, not just what the board looks like now.

**How it was handled without changing `BoardView` or the controller:**
`NarrationScript.afterRender` (`NarrationScript.java:113`) remembers how
long `game.history()` was at the last render. If it got longer, the last
`Move` says what happened (`isCapture`, `isCastle`, `enPassant`,
`isPromotion`), and `game.status()` says check, checkmate or stalemate. If
it got shorter, it was an undo (`NarrationScript.java:121`). No chess
rules are worked out in the view.

**The second assumption it broke:** "Java can play audio files." It can't
play MP3, so the music had to become WAV. And the WAV files Fish Audio
sends are streamed, so the size fields in their headers are placeholders
(about 4 GB). Java refused to play them ("Audio data < 0").
`VoiceClip.fixWavSizes` (`VoiceClip.java:112`) writes the real sizes in.

**Which classes changed:**
- **Existing:** only `Main.java:30` (the `cinematic` case).
- **New, in `view/`:**
  - `CinematicView` wraps `SwingView` and passes every call through
    (decorator).
  - `SoundtrackPlayer` plays the music.
  - `NarrationScript` decides what to say.
  - `Narrator` is the interface every voice implements.
  - `QueuedNarrator` holds the shared one-line-at-a-time queue.
  - `MacSayNarrator`, `FishAudioNarrator` and `RecordedNarrator` are the
    three voices.
  - `VoiceClip` plays one WAV, repairs its header and boosts its volume.
  - `ExportNarration` writes the voice files.
- **New tests:** `CinematicViewTest` and `FishAudioNarratorTest`.

### 7. Requests

**Request 1**

> Goal: make this chess game play out as normally so dont change any base
> code. However use music and a voice narrator like in the show Jujitsu
> kaisen where there is a narator for the fight scenes, can you start by
> getting the music started, look into m9 there will be 2 audios one will
> be the start music and after that finishes uses the other named with
> _loop to loop the music untill the game ends / closes

**What came back:** `CinematicView`, a decorator around `SwingView`, and
`SoundtrackPlayer`. The player streams the intro and then the loop through
one audio line on a background thread, so there's no gap between them.
The MP3s were converted to WAV because Java can't play MP3. Music starts
in `start()` and stops in `close()`. `Main` got the `cinematic` case.


**Request 2**

> can we make the voice narration only: [table of events, when they
> happen, and the exact line for each]

**What came back:** the script was rewritten to say exactly the lines in
our table, and only those. The game-start line moved to the first move,
and a plain move is narrated every 4th time. Tests were added that check
each line word for word.

**Request 3**

> can we have 3 different voice lines in the same jjk style, for when a
> piece takes another piece and the game chooses it random, also make
> sure that the black side has voice lines the same as the white since I
> see the white only has voice lines for castling and enPassant for
> example

**What came back:** three capture lines, one picked at random
(`NarrationScript.java:60`). It also pointed out that Black already had
every line, because the side's name is filled in from whoever moved, and
added tests for Black castling and Black en passant to prove it.


### 8. Review

**1. `NarrationScript.java:113` (`afterRender`, working out what happened)**
- **What it does:** compares the history length with the last render to
  tell a new move from an undo. It then reads the last `Move` and
  `game.status()` to pick one line. The order is game start, checkmate,
  stalemate, check, promotion, castle, en passant, queen captured,
  capture, plain move.
- **How I checked it:** `CinematicViewTest` plays real games through the
  real controller and checks the exact line for each event, including
  both checkmates (`CinematicViewTest.java:174`, `:183`) and undo
  (`:191`). An illegal move changes nothing, so the history length
  doesn't change and no move line plays; the illegal-move line comes from
  `showMessage` instead.
- **Decision:** kept. It only reads `Game`, so it can't break the game.
  It does depend on the controller calling `render` after every change,
  which it does (`GameController.handle`).

**2. `VoiceClip.java:112` (`fixWavSizes`)**
- **What it does:** writes the real file size and audio size into a WAV
  header that has placeholder sizes.
- **How I checked it:** looked at the raw header of a file Fish Audio sent
  (`data` size `00 ff ff ff`). Then:
  - `repairsTheSizesInAStreamedWavSoJavaCanPlayIt`
    (`FishAudioNarratorTest.java:47`) builds a header like that and checks
    Java reads the right frame count;
  - `leavesAnythingThatIsNotAWavAlone` (`:60`) makes sure an error message
    is never "fixed";
  - all 24 real lines opened after the fix.
- **Decision:** kept. Asking Fish Audio for raw `pcm` instead would avoid
  the header, but then we'd have to build the header ourselves, which is
  more code.

**3. `QueuedNarrator.java:40` (`speak`, the line queue)**
- **What it does:** keeps only the newest waiting line. An urgent line
  cuts off the one being spoken. A plain-move line is dropped if the
  narrator is busy. `speak` never blocks, because it's called on the
  Swing event thread.
- **How I checked it:** read it against the AGENTS.md rule that no click
  handler may wait or block. The speaking happens on its own daemon
  thread (`QueuedNarrator.java:74`).
- **Decision:** kept, with a known gap. If an urgent line arrives in the
  instant after the worker takes a line but before playback starts, the
  cut-off misses, and the old line plays to the end before the new one.
  It's rare and harmless, so I left it.

---

