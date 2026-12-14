package edu.sfsu.csc413.chess.view;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Speaks with a voice model from Fish Audio's text-to-speech API.
 *
 * <p>Each line is generated once, as a WAV file, and kept in a cache folder in
 * the user's home ({@code ~/.cache/csc413-chess/fish-audio}), so it costs one
 * request the first time and nothing after. {@link #prepare} generates every
 * line in the background when the game opens, so lines play with no delay.
 *
 * <p>Set up through the environment, so the key never goes into the code:
 * <ul>
 *   <li>{@code FISH_API_KEY}: the API key (required);
 *   <li>{@code FISH_VOICE_ID}: the voice model's id, its {@code reference_id} (required);
 *   <li>{@code FISH_MODEL}: the speech model, default {@code s3-pro}
 *       ({@code s3-pro-free} for the free tier).
 * </ul>
 *
 * <p>If a line cannot be generated (no network, a bad key, no credit), the
 * fallback narrator says it instead and a warning is printed.
 */
public final class FishAudioNarrator extends QueuedNarrator {

    private static final URI ENDPOINT = URI.create("https://api.fish.audio/v1/tts");

    private final String apiKey;
    private final String voiceId;
    private final String model;
    private final Path cacheDir;
    private final Narrator fallback;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private final VoiceClip voice = new VoiceClip();

    FishAudioNarrator(String apiKey, String voiceId, String model, Path cacheDir,
                      Narrator fallback, Consumer<Boolean> onSpeaking) {
        super(onSpeaking, "fish-audio narrator");
        this.apiKey = apiKey;
        this.voiceId = voiceId;
        this.model = model;
        this.cacheDir = cacheDir;
        this.fallback = fallback;
    }

    /**
     * A Fish Audio narrator set up from {@code FISH_API_KEY}, {@code FISH_VOICE_ID}
     * and {@code FISH_MODEL}, or empty if the key or voice is not set.
     */
    public static Optional<FishAudioNarrator> fromEnvironment(Narrator fallback,
                                                              Consumer<Boolean> onSpeaking) {
        String key = System.getenv("FISH_API_KEY");
        String voice = System.getenv("FISH_VOICE_ID");
        if (key == null || key.isBlank() || voice == null || voice.isBlank()) {
            return Optional.empty();
        }
        String model = Optional.ofNullable(System.getenv("FISH_MODEL"))
                .filter(m -> !m.isBlank()).orElse("s3-pro");
        Path cache = Path.of(System.getProperty("user.home"), ".cache", "csc413-chess", "fish-audio");
        return Optional.of(new FishAudioNarrator(key.strip(), voice.strip(), model.strip(), cache,
                fallback, onSpeaking));
    }

    /**
     * Generates any of these lines not yet in the cache, on a background
     * thread. Stops at the first failure, so a bad key costs one request.
     */
    public void prepare(List<String> lines) {
        Thread thread = new Thread(() -> {
            for (String line : lines) {
                try {
                    audioFor(line);
                } catch (IOException e) {
                    System.err.println("Fish Audio: " + e.getMessage());
                    return;
                } catch (InterruptedException e) {
                    return;
                }
            }
        }, "fish-audio prepare");
        thread.setDaemon(true);
        thread.start();
    }

    @Override
    protected void say(String line) throws Exception {
        Path audio;
        try {
            audio = audioFor(line);
        } catch (IOException e) {
            System.err.println("Fish Audio: " + e.getMessage() + " Using the fallback voice.");
            fallback.speak(line, true);
            return;
        }
        voice.play(Files.readAllBytes(audio));
    }

    @Override
    protected void cancel() {
        voice.stop();
    }

    @Override
    public void close() {
        super.close();
        fallback.close();
    }

    /**
     * Copies every line into {@code dir}, generating any that are missing,
     * named by {@link RecordedNarrator#fileName}. Commit that folder and
     * {@link RecordedNarrator} plays the lines for anyone, with no API key.
     */
    void exportTo(Path dir, List<String> lines) throws IOException, InterruptedException {
        Files.createDirectories(dir);
        for (String line : lines) {
            byte[] wav = Files.readAllBytes(audioFor(line));
            VoiceClip.fixWavSizes(wav);   // also repairs files cached before that fix existed
            Files.write(dir.resolve(RecordedNarrator.fileName(line)), wav);
            System.out.println("  " + RecordedNarrator.fileName(line) + "  \"" + line + "\"");
        }
    }

    /**
     * The cached WAV for this line, generating it first if needed. One request
     * at a time, so the background {@link #prepare} and a line wanted now never
     * pay for the same line twice.
     */
    private synchronized Path audioFor(String line) throws IOException, InterruptedException {
        Path file = cacheDir.resolve(cacheKey(line) + ".wav");
        if (Files.isRegularFile(file)) {
            return file;
        }
        HttpRequest request = HttpRequest.newBuilder(ENDPOINT)
                .timeout(Duration.ofSeconds(60))
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .header("model", model)
                .POST(HttpRequest.BodyPublishers.ofString(requestBody(line), StandardCharsets.UTF_8))
                .build();
        HttpResponse<byte[]> response = http.send(request, HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() != 200) {
            String detail = new String(response.body(), StandardCharsets.UTF_8).strip();
            throw new IOException("request failed (HTTP " + response.statusCode() + "): " + detail);
        }
        Files.createDirectories(cacheDir);
        Path partial = Files.createTempFile(cacheDir, "line", ".part");
        byte[] wav = response.body();
        VoiceClip.fixWavSizes(wav);
        Files.write(partial, wav);
        Files.move(partial, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        return file;
    }

    /** The JSON body Fish Audio expects: the text, the voice, and 16-bit WAV at 44.1 kHz. */
    String requestBody(String line) {
        return "{\"text\":" + json(line)
                + ",\"reference_id\":" + json(voiceId)
                + ",\"format\":\"wav\",\"sample_rate\":44100}";
    }

    /** A file name that changes whenever the line, the voice, or the model changes. */
    private String cacheKey(String line) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            byte[] hash = sha.digest((model + "\n" + voiceId + "\n" + line).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash, 0, 16);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** A JSON string literal. */
    static String json(String text) {
        StringBuilder out = new StringBuilder("\"");
        for (char c : text.toCharArray()) {
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        return out.append('"').toString();
    }
}
