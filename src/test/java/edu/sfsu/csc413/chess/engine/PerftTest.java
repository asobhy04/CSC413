package edu.sfsu.csc413.chess.engine;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Perft counts from the M8 handout. Each one is published and agreed by
 * every serious engine, so a wrong count means a bug in the rules.
 *
 * <p>Before castling and en passant exist, the start position should pass
 * (no game castles or captures en passant within four moves) and Kiwipete
 * should fail.
 */
class PerftTest {

    @ParameterizedTest(name = "{0} depth {2} = {3}")
    @CsvSource(delimiter = '|', textBlock = """
            start      | rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1             | 1 | 20
            start      | rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1             | 2 | 400
            start      | rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1             | 3 | 8902
            start      | rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1             | 4 | 197281
            kiwipete   | r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1 | 1 | 48
            kiwipete   | r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1 | 2 | 2039
            kiwipete   | r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1 | 3 | 97862
            position3  | 8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1                            | 1 | 14
            position3  | 8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1                            | 2 | 191
            position3  | 8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1                            | 3 | 2812
            position3  | 8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1                            | 4 | 43238
            """)
    void perftMatchesPublishedCount(String name, String fen, int depth, long expected) {
        assertEquals(expected, Perft.count(Fen.load(fen), depth), name + " at depth " + depth);
    }
}
