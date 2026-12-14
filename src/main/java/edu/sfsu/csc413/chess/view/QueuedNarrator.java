package edu.sfsu.csc413.chess.view;

import java.util.function.Consumer;

/**
 * The part every narrator shares: one background thread that says one line at
 * a time, so {@link #speak} never blocks the Swing event thread.
 *
 * <p>An urgent line cuts off the line being said (through {@link #cancel()});
 * a line that is not urgent is dropped while the narrator is busy. Only the
 * newest waiting line is kept, so the narrator never falls behind the game.
 *
 * <p>A subclass only says how to speak one line: {@link #say} blocks until the
 * line is finished or cancelled.
 */
abstract class QueuedNarrator implements Narrator {

    /** Told true when speech starts and false when it ends, e.g. to lower the music. */
    private final Consumer<Boolean> onSpeaking;
    private final String threadName;

    private final Object lock = new Object();
    private String pending;
    private boolean busy;
    private boolean closed;
    private Thread worker;

    QueuedNarrator(Consumer<Boolean> onSpeaking, String threadName) {
        this.onSpeaking = onSpeaking;
        this.threadName = threadName;
    }

    /** Says one line aloud and returns when it has finished or been cancelled. */
    protected abstract void say(String line) throws Exception;

    /** Cuts off the line {@link #say} is speaking right now. Called from another thread. */
    protected abstract void cancel();

    @Override
    public final void speak(String line, boolean urgent) {
        synchronized (lock) {
            if (closed) {
                return;
            }
            if (!urgent && (busy || pending != null)) {
                return;
            }
            if (urgent && busy) {
                cancel();
            }
            pending = line;
            if (worker == null) {
                // Started here, not in the constructor, so a subclass is fully built first.
                worker = new Thread(this::work, threadName);
                worker.setDaemon(true);
                worker.start();
            }
            lock.notifyAll();
        }
    }

    @Override
    public void close() {
        synchronized (lock) {
            closed = true;
            pending = null;
            if (busy) {
                cancel();
            }
            lock.notifyAll();
        }
    }

    private void work() {
        while (true) {
            String line;
            synchronized (lock) {
                while (pending == null && !closed) {
                    try {
                        lock.wait();
                    } catch (InterruptedException e) {
                        return;
                    }
                }
                if (closed) {
                    return;
                }
                line = pending;
                pending = null;
                busy = true;
            }
            onSpeaking.accept(true);
            try {
                say(line);
            } catch (InterruptedException e) {
                return;
            } catch (Exception e) {
                System.err.println(threadName + ": " + e.getMessage());
            } finally {
                synchronized (lock) {
                    busy = false;
                    if (pending == null) {
                        onSpeaking.accept(false);
                    }
                }
            }
        }
    }
}
