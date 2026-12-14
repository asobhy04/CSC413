package edu.sfsu.csc413.chess.view;

import edu.sfsu.csc413.chess.engine.Game;
import edu.sfsu.csc413.chess.model.PieceType;

import java.util.Optional;
import java.util.Random;

/**
 * Wraps another view and turns the game into a narrated fight scene: a
 * soundtrack, and a narrator who explains each moment as it happens.
 *
 * <p>This is a decorator. Every {@link BoardView} call goes straight through
 * to the wrapped view, so the board, input, and rules behave exactly as they
 * do without it. Around those calls it adds sound only:
 *
 * <ul>
 *   <li>{@link #start}: the music starts (intro once, then the loop);
 *   <li>{@link #render} and {@link #showMessage}: {@link NarrationScript}
 *       picks a line for what just happened (see its table), and the {@link Narrator} says it
 *       while the music is lowered;
 *   <li>{@link #close}, called after checkmate, stalemate, or quit: the music
 *       stops, and the narrator finishes announcing the result.
 * </ul>
 *
 * <p>Closing the window ends the program, which ends the sound too.
 */
public final class CinematicView implements BoardView {

    private final BoardView inner;
    private final SoundtrackPlayer music;
    private final Narrator narrator;
    private final NarrationScript script;
    /** The game as last drawn, so a message can name the side to move. */
    private Game game;

    public CinematicView(BoardView inner) {
        this.inner = inner;
        this.music = new SoundtrackPlayer("/audio/intro.wav", "/audio/loop.wav");
        this.narrator = chooseNarrator(music);
        this.script = new NarrationScript(new Random());
    }

    CinematicView(BoardView inner, SoundtrackPlayer music, Narrator narrator, Random random) {
        this.inner = inner;
        this.music = music;
        this.narrator = narrator;
        this.script = new NarrationScript(random);
    }

    /**
     * Picks the voice, first match wins:
     * <ol>
     *   <li>Fish Audio, live, when {@code FISH_API_KEY} and {@code FISH_VOICE_ID} are set;
     *   <li>the recorded lines shipped in {@code resources/audio/narration/};
     *   <li>the macOS voice;
     *   <li>silence.
     * </ol>
     * The macOS voice also stands in for any line the first two cannot play.
     * To try another voice engine, build a different {@link Narrator} here.
     */
    private static Narrator chooseNarrator(SoundtrackPlayer music) {
        Narrator mac = MacSayNarrator.isAvailable() ? new MacSayNarrator(music::setDucked) : Narrator.SILENT;
        Optional<FishAudioNarrator> fish = FishAudioNarrator.fromEnvironment(mac, music::setDucked);
        if (fish.isPresent()) {
            System.out.println("Narrator: Fish Audio voice (live).");
            fish.get().prepare(NarrationScript.allLines());
            return fish.get();
        }
        if (RecordedNarrator.isAvailable()) {
            System.out.println("Narrator: recorded voice.");
            return new RecordedNarrator(mac, music::setDucked);
        }
        System.out.println("Narrator: macOS voice.");
        return mac;
    }

    @Override
    public void render(Game game) {
        inner.render(game);
        synchronized (script) {
            this.game = game;
            script.afterRender(game).ifPresent(this::say);
        }
    }

    @Override
    public void showMessage(String message) {
        inner.showMessage(message);
        synchronized (script) {
            script.afterMessage(message, game).ifPresent(this::say);
        }
    }

    /** Starts the music, then hands over to the wrapped view. */
    @Override
    public void start(GameController controller) {
        music.start();
        inner.start(controller);
    }

    @Override
    public PlayerAction nextAction(Game game) {
        return inner.nextAction(game);
    }

    @Override
    public PieceType promotionChoice(Game game) {
        return inner.promotionChoice(game);
    }

    /** The game is over: stop the music and let the wrapped view close. */
    @Override
    public void close() {
        music.stop();
        inner.close();
    }

    private void say(NarrationScript.Line line) {
        narrator.speak(line.text(), line.urgent());
    }
}
