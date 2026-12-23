package com.intruderalerts.client;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

/**
 * Resolves Minecraft usernames to profiles via the public Mojang API, so players can be
 * trusted even when they are offline or on a different server. No {@code net.minecraft.*}
 * dependencies — the same source compiles for both build eras and lives in {@code core}.
 */
public final class ProfileLookup {
    public record Profile(UUID uuid, String name) {}

    private static final Gson GSON = new Gson();
    private static final Pattern VALID_NAME = Pattern.compile("\\w{1,16}");
    private static final Pattern UNDASHED_UUID = Pattern.compile(
            "(\\p{XDigit}{8})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}{12})");

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    // Single daemon thread so lookups never block (or outlive) the game.
    private static final ExecutorService LOOKUPS = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "IntruderAlerts-ProfileLookup");
        t.setDaemon(true);
        return t;
    });

    private ProfileLookup() {}

    public static boolean isValidName(String name) {
        return VALID_NAME.matcher(name).matches();
    }

    /**
     * Looks up the profile for {@code name}. Completes with an empty Optional when no such
     * account exists, or exceptionally on a network/API failure. Completion happens on the
     * lookup thread — callers must hop back to the client thread before touching game state.
     */
    public static CompletableFuture<Optional<Profile>> byName(String name) {
        return CompletableFuture.supplyAsync(() -> fetch(name), LOOKUPS);
    }

    private static Optional<Profile> fetch(String name) {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://api.mojang.com/users/profiles/minecraft/" + name))
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();
        try {
            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 404 || response.statusCode() == 204) {
                return Optional.empty();
            }
            if (response.statusCode() != 200) {
                throw new IllegalStateException("Mojang API returned HTTP " + response.statusCode());
            }
            JsonObject body = GSON.fromJson(response.body(), JsonObject.class);
            String undashed = body.get("id").getAsString().toLowerCase(Locale.ROOT);
            UUID uuid = UUID.fromString(UNDASHED_UUID.matcher(undashed).replaceFirst("$1-$2-$3-$4-$5"));
            return Optional.of(new Profile(uuid, body.get("name").getAsString()));
        } catch (Exception e) {
            throw new RuntimeException("Profile lookup failed for " + name, e);
        }
    }
}
