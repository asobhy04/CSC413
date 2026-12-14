package edu.sfsu.csc413.chess.view;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Writes every narration line, in the Fish Audio voice, into
 * {@code src/main/resources/audio/narration/}, so it can be committed and
 * {@link RecordedNarrator} can play it for anyone who clones the project.
 *
 * <p>Run it from the project folder, with {@code FISH_API_KEY} and
 * {@code FISH_VOICE_ID} set:
 * <pre>
 * ./mvnw -q compile &amp;&amp; java -cp target/classes edu.sfsu.csc413.chess.view.ExportNarration
 * </pre>
 * Lines already generated come from the local cache and cost nothing. Files
 * for lines the script no longer says are removed. Run it again after
 * changing a line in {@link NarrationScript} or switching voices.
 */
public final class ExportNarration {

    private static final Path TARGET = Path.of("src", "main", "resources", "audio", "narration");

    public static void main(String[] args) throws IOException, InterruptedException {
        FishAudioNarrator fish = FishAudioNarrator.fromEnvironment(Narrator.SILENT, speaking -> { })
                .orElse(null);
        if (fish == null) {
            System.err.println("Set FISH_API_KEY and FISH_VOICE_ID first.");
            System.exit(1);
            return;
        }
        if (!Files.isDirectory(Path.of("src", "main", "java"))) {
            System.err.println("Run this from the project folder (the one with pom.xml).");
            System.exit(1);
            return;
        }

        List<String> lines = NarrationScript.allLines();
        System.out.println("Writing " + lines.size() + " lines to " + TARGET + ":");
        fish.exportTo(TARGET, lines);
        removeStale(lines);
        System.out.println("Done. Commit " + TARGET + " so others hear this voice.");
    }

    /** Deletes recordings of lines the script no longer has. */
    private static void removeStale(List<String> lines) throws IOException {
        Set<String> wanted = lines.stream().map(RecordedNarrator::fileName).collect(Collectors.toSet());
        try (DirectoryStream<Path> files = Files.newDirectoryStream(TARGET, "*.wav")) {
            for (Path file : files) {
                if (!wanted.contains(file.getFileName().toString())) {
                    Files.delete(file);
                    System.out.println("  removed " + file.getFileName());
                }
            }
        }
    }

    private ExportNarration() {
    }
}
