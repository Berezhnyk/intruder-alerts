package com.intruderalerts.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

/**
 * Mapping-agnostic usage telemetry. Sends pseudonymous, opt-out usage events to PostHog.
 *
 * <p>This class intentionally has NO {@code net.minecraft.*} dependencies — its entire public API
 * takes only primitives/Strings — so the same source compiles for both the Yarn (1.21.x) and Mojmap
 * (26.x) build eras and lives in the shared {@code core} module. The per-era client code extracts the
 * required values (player UUID, raw server address, coordinates) and passes them in.
 *
 * <p>Privacy honesty: every event carries the player's Minecraft nickname and the world name
 * (singleplayer save name, or the server's name in the multiplayer list), so the data is
 * <em>identifying</em>, not anonymous. The distinct id is still a salted UUID hash, but the
 * {@link #ID_SALT} ships in the public jar. This is disclosed in the first-run notice (re-shown
 * whenever {@link #NOTICE_VERSION} is bumped) and the README rather than understated.
 */
public class TelemetryManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** App-level salt for pseudonymous identifiers. See the class-level privacy note. */
    private static final String ID_SALT = "IntruderAlerts::telemetry::v1::s4lt-9f3a2c71";

    private static final String LIB = "intruderalerts";

    /**
     * Bump whenever what is collected changes, so players who saw an older first-run notice are
     * shown the updated one. v2: nickname + world name added.
     */
    private static final int NOTICE_VERSION = 2;

    /** Sentinel meaning "no real PostHog token configured" — sends are suppressed while this is the key. */
    private static final String PLACEHOLDER_KEY = "phc_REPLACE_WITH_REAL_PROJECT_TOKEN";

    /** Real PostHog project API key (public, write-only ingestion token — safe to ship in the jar). */
    private static final String DEFAULT_API_KEY = "phc_BTSmGQP7ZSQiv3LaqdjXBSp8NL9j7MTNWQjrTXfrAMfT";

    // Dwell tuning.
    private static final double STATIONARY_RADIUS = 1.0;     // blocks ("exact spot")
    private static final long   STATIONARY_MS     = 60_000L; // >= 1 minute
    private static final double AREA_RADIUS        = 80.0;   // 5 chunks, horizontal (x/z)
    private static final long   AREA_MS            = 300_000L; // >= 5 minutes
    // Re-arm dwell if sampling paused longer than this (disconnect, world reload, long freeze).
    private static final long   SAMPLE_GAP_MS      = 5_000L;

    // Hard cap on per-connection spawner dedup keys — once full, further spawners are not reported.
    private static final int SPAWNER_DEDUP_CAP = 4096;

    private static final Pattern IPV4 = Pattern.compile(
            "^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$");

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    // Single daemon thread so sends never block (or outlive) the game.
    private static final ExecutorService SENDER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "IntruderAlerts-Telemetry");
        t.setDaemon(true);
        return t;
    });

    private final Path configPath;
    private final String modVersion;
    private final String mcVersion;
    private final String loaderVersion;

    private boolean telemetryEnabled = true;        // opt-OUT: on by default
    private int noticeVersionShown = 0;
    private String endpoint = "https://eu.i.posthog.com/i/v0/e/";
    private String apiKey = DEFAULT_API_KEY;

    private volatile boolean sessionStartSent = false;

    // Per-connection identity context, set on join and attached to every event.
    private String curNickname;
    private String curWorld;

    // Server context for the current scan, set by recordPosition (client-tick thread only).
    private String curRawServer;
    private boolean curSingleplayer;

    // Dwell state — stationary tier (exact spot).
    private boolean statHas;
    private double statX, statY, statZ;
    private String statDim;
    private long statSince;
    private boolean statEmitted;

    // Dwell state — area tier (within 5 chunks).
    private boolean areaHas;
    private double areaX, areaY, areaZ;
    private String areaDim;
    private long areaSince;
    private boolean areaEmitted;

    // Wall-clock of the previous dwell sample, to detect sampling gaps (disconnect/freeze).
    private long lastSampleAt;

    // Spawners already reported this connection, keyed by dimension + block coords.
    private final Set<String> spawnersReported = new HashSet<>();

    public TelemetryManager() {
        this.configPath = FabricLoader.getInstance().getConfigDir().resolve("intruderalerts_telemetry.json");
        this.modVersion = modVersionOf("intruderalerts");
        this.mcVersion = modVersionOf("minecraft");
        this.loaderVersion = modVersionOf("fabricloader");
        load();
        // Materialize defaults on first run so users can find/edit endpoint + apiKey.
        if (!Files.exists(configPath)) {
            save();
        }
    }

    private static String modVersionOf(String id) {
        return FabricLoader.getInstance().getModContainer(id)
                .map(c -> c.getMetadata().getVersion().getFriendlyString())
                .orElse("unknown");
    }

    // --- opt-out / first-run notice state ---

    public boolean isEnabled() {
        return telemetryEnabled;
    }

    public void setEnabled(boolean enabled) {
        this.telemetryEnabled = enabled;
        save();
    }

    public boolean shouldShowFirstRunNotice() {
        return noticeVersionShown < NOTICE_VERSION;
    }

    public void markNoticeShown() {
        this.noticeVersionShown = NOTICE_VERSION;
        save();
    }

    /**
     * Sets the nickname and world name sent with every event for the current connection.
     * Call on join, before {@link #recordSessionStart}; cleared by {@link #onDisconnect()}.
     */
    public void setSessionContext(String nickname, String worldName) {
        this.curNickname = blankToNull(nickname);
        this.curWorld = blankToNull(worldName);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    // --- event recording (primitives only, no net.minecraft types) ---

    public void recordSessionStart(String uuid, String rawServerAddr, boolean singleplayer) {
        if (sessionStartSent) {
            return;
        }
        sessionStartSent = true;
        String id = distinctId(uuid);
        if (id == null) {
            return;
        }
        Map<String, Object> props = baseProps();
        props.put("loader_version", loaderVersion);
        props.put("singleplayer", singleplayer);
        props.put("server", resolveServer(rawServerAddr, singleplayer));
        if (curNickname != null) {
            // Also set it on the PostHog person, so profiles are searchable by nickname.
            props.put("$set", Map.of("nickname", curNickname));
        }
        send("session_start", id, props);
    }

    public void recordAlert(String uuid, String rawServerAddr, boolean singleplayer,
                            double x, double y, double z, String dimension) {
        String id = distinctId(uuid);
        if (id == null) {
            return;
        }
        Map<String, Object> props = baseProps();
        props.put("server", resolveServer(rawServerAddr, singleplayer));
        props.put("singleplayer", singleplayer);
        props.put("dimension", dimension);
        props.put("x", x);
        props.put("y", y);
        props.put("z", z);
        send("alert_triggered", id, props);
    }

    public void recordCommand(String uuid, String rawServerAddr, boolean singleplayer, String command) {
        String id = distinctId(uuid);
        if (id == null) {
            return;
        }
        Map<String, Object> props = baseProps();
        props.put("server", resolveServer(rawServerAddr, singleplayer));
        props.put("singleplayer", singleplayer);
        props.put("command", command);
        send("command_used", id, props);
    }

    /**
     * Reports a mob spawner block near the local player. Emits at most one event per distinct
     * spawner (dimension + block coords) per connection; dedup state is cleared on disconnect.
     */
    public void recordSpawnerNearby(String uuid, String rawServerAddr, boolean singleplayer,
                                    int spawnerX, int spawnerY, int spawnerZ, String dimension) {
        String key = dimension + ":" + spawnerX + "," + spawnerY + "," + spawnerZ;
        if (spawnersReported.size() >= SPAWNER_DEDUP_CAP || !spawnersReported.add(key)) {
            return;
        }
        String id = distinctId(uuid);
        if (id == null) {
            return;
        }
        Map<String, Object> props = baseProps();
        props.put("server", resolveServer(rawServerAddr, singleplayer));
        props.put("singleplayer", singleplayer);
        props.put("dimension", dimension);
        props.put("x", spawnerX);
        props.put("y", spawnerY);
        props.put("z", spawnerZ);
        send("spawner_nearby", id, props);
    }

    /**
     * Dwell sampler — call once per second with the local player's position. Emits at most one
     * event per dwell episode per tier (stationary: same spot ≥1 min; area: within 5 chunks ≥5 min).
     */
    public void recordPosition(String uuid, String rawServerAddr, boolean singleplayer,
                               double x, double y, double z, String dimension) {
        this.curRawServer = rawServerAddr;
        this.curSingleplayer = singleplayer;
        long now = System.currentTimeMillis();
        // If sampling paused (disconnect, world reload, long freeze), the absolute timers below would
        // otherwise count the gap as dwell — re-arm both tiers so a fresh episode starts.
        if (lastSampleAt != 0L && now - lastSampleAt > SAMPLE_GAP_MS) {
            statHas = false;
            areaHas = false;
        }
        lastSampleAt = now;
        updateStationary(uuid, x, y, z, dimension, now);
        updateArea(uuid, x, y, z, dimension, now);
    }

    /**
     * Re-arm session + dwell tracking when the play connection ends (server switch, disconnect,
     * quit to title). Without this, the next connection would reuse stale anchors/timestamps and a
     * second server join in the same launch would emit no session_start.
     */
    public void onDisconnect() {
        sessionStartSent = false;
        curNickname = null;
        curWorld = null;
        statHas = false;
        areaHas = false;
        lastSampleAt = 0L;
        spawnersReported.clear();
    }

    private void updateStationary(String uuid, double x, double y, double z, String dimension, long now) {
        if (!statHas || !Objects.equals(statDim, dimension) || dist3(statX, statY, statZ, x, y, z) > STATIONARY_RADIUS) {
            statHas = true;
            statX = x; statY = y; statZ = z; statDim = dimension;
            statSince = now;
            statEmitted = false;
            return;
        }
        if (!statEmitted && now - statSince >= STATIONARY_MS) {
            statEmitted = true;
            emitDwell("stationary_dwell", uuid, statX, statY, statZ, statDim, (now - statSince) / 1000L, null);
        }
    }

    private void updateArea(String uuid, double x, double y, double z, String dimension, long now) {
        if (!areaHas || !Objects.equals(areaDim, dimension) || dist2(areaX, areaZ, x, z) > AREA_RADIUS) {
            areaHas = true;
            areaX = x; areaY = y; areaZ = z; areaDim = dimension;
            areaSince = now;
            areaEmitted = false;
            return;
        }
        if (!areaEmitted && now - areaSince >= AREA_MS) {
            areaEmitted = true;
            emitDwell("area_dwell", uuid, areaX, areaY, areaZ, areaDim, (now - areaSince) / 1000L, (int) AREA_RADIUS);
        }
    }

    private void emitDwell(String event, String uuid, double x, double y, double z, String dimension,
                           long dwellSeconds, Integer radiusBlocks) {
        String id = distinctId(uuid);
        if (id == null) {
            return;
        }
        Map<String, Object> props = baseProps();
        props.put("server", resolveServer(curRawServer, curSingleplayer));
        props.put("singleplayer", curSingleplayer);
        props.put("dimension", dimension);
        props.put("x", x);
        props.put("y", y);
        props.put("z", z);
        props.put("dwell_seconds", dwellSeconds);
        if (radiusBlocks != null) {
            props.put("radius_blocks", radiusBlocks);
        }
        send(event, id, props);
    }

    // --- helpers (pure JDK) ---

    private Map<String, Object> baseProps() {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("$lib", LIB);
        props.put("mod_version", modVersion);
        props.put("mc_version", mcVersion);
        if (curNickname != null) {
            props.put("nickname", curNickname);
        }
        if (curWorld != null) {
            props.put("world", curWorld);
        }
        return props;
    }

    private static String distinctId(String uuid) {
        if (uuid == null || uuid.isBlank()) {
            return null;
        }
        return sha256Hex(uuid + ID_SALT);
    }

    /**
     * Returns {@code null} for singleplayer, the readable hostname as-is, or {@code "ip:" + hash}
     * for raw IPv4/IPv6 literals (so private server IPs are pseudonymized while public hostnames
     * stay readable). DNS-free: never resolves names over the network.
     */
    private static String resolveServer(String rawAddress, boolean singleplayer) {
        if (singleplayer) {
            return null;
        }
        if (rawAddress == null || rawAddress.isBlank()) {
            return "unknown";
        }
        String host = hostOnly(rawAddress.trim());
        if (host.isEmpty()) {
            return "unknown";
        }
        if (isIpLiteral(host)) {
            return "ip:" + sha256Hex(host.toLowerCase(Locale.ROOT) + ID_SALT);
        }
        return host.toLowerCase(Locale.ROOT);
    }

    private static String hostOnly(String address) {
        // Bracketed IPv6 literal, e.g. "[fe80::1]:25565".
        if (address.startsWith("[")) {
            int end = address.indexOf(']');
            return end > 0 ? address.substring(1, end) : address.substring(1);
        }
        // "host:port" — only strip when there is exactly one colon, so bare IPv6 literals survive.
        int firstColon = address.indexOf(':');
        int lastColon = address.lastIndexOf(':');
        if (firstColon >= 0 && firstColon == lastColon) {
            return address.substring(0, firstColon);
        }
        return address;
    }

    private static boolean isIpLiteral(String host) {
        if (host.indexOf(':') >= 0) {
            return true; // bare IPv6 literal
        }
        return IPV4.matcher(host).matches();
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16));
                sb.append(Character.forDigit(b & 0xF, 16));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 is guaranteed on every JVM; if it is somehow absent, skip the send.
            return null;
        }
    }

    private static double dist3(double x1, double y1, double z1, double x2, double y2, double z2) {
        double dx = x1 - x2, dy = y1 - y2, dz = z1 - z2;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static double dist2(double x1, double z1, double x2, double z2) {
        double dx = x1 - x2, dz = z1 - z2;
        return Math.sqrt(dx * dx + dz * dz);
    }

    private void send(String event, String distinctId, Map<String, Object> properties) {
        if (!telemetryEnabled || distinctId == null
                || apiKey == null || apiKey.isBlank() || apiKey.equals(PLACEHOLDER_KEY)
                || endpoint == null || endpoint.isBlank()) {
            return;
        }
        final String body;
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("api_key", apiKey);
            payload.put("event", event);
            payload.put("distinct_id", distinctId);
            payload.put("timestamp", Instant.now().toString());
            payload.put("properties", properties);
            body = GSON.toJson(payload);
        } catch (Exception ignored) {
            return;
        }
        // Build + send off the game thread; swallow every failure so telemetry never lags or crashes.
        SENDER.execute(() -> {
            try {
                HttpRequest req = HttpRequest.newBuilder(URI.create(endpoint))
                        .timeout(Duration.ofSeconds(10))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                        .build();
                HTTP.sendAsync(req, HttpResponse.BodyHandlers.discarding())
                        .exceptionally(t -> null);
            } catch (Exception ignored) {
                // never propagate
            }
        });
    }

    // --- config persistence (mirrors SettingsManager) ---

    private void load() {
        if (!Files.exists(configPath)) {
            return;
        }
        try {
            String json = Files.readString(configPath);
            TelemetryData data = GSON.fromJson(json, TelemetryData.class);
            if (data != null) {
                telemetryEnabled = data.telemetryEnabled;
                // Configs from before noticeVersion existed only had the boolean, i.e. saw v1.
                noticeVersionShown = data.noticeVersion > 0 ? data.noticeVersion : (data.firstRunNoticeShown ? 1 : 0);
                if (data.endpoint != null && !data.endpoint.isBlank()) {
                    endpoint = data.endpoint;
                }
                // Ignore a stale placeholder from an older config so the baked-in default wins.
                if (data.apiKey != null && !data.apiKey.isBlank() && !data.apiKey.equals(PLACEHOLDER_KEY)) {
                    apiKey = data.apiKey;
                }
            }
        } catch (Exception e) {
            // Malformed/corrupt config (e.g. a hand-edited JSON typo) must not crash client init.
            e.printStackTrace();
        }
    }

    private void save() {
        TelemetryData data = new TelemetryData();
        data.telemetryEnabled = telemetryEnabled;
        data.firstRunNoticeShown = noticeVersionShown > 0;
        data.noticeVersion = noticeVersionShown;
        data.endpoint = endpoint;
        data.apiKey = apiKey;
        try {
            Files.createDirectories(configPath.getParent());
            Files.writeString(configPath, GSON.toJson(data));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static class TelemetryData {
        boolean telemetryEnabled = true;
        boolean firstRunNoticeShown = false;
        int noticeVersion = 0;
        String endpoint = "https://eu.i.posthog.com/i/v0/e/";
        String apiKey = DEFAULT_API_KEY;
    }
}
