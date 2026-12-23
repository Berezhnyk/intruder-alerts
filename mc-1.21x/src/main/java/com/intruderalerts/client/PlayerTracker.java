package com.intruderalerts.client;

import com.intruderalerts.core.TelemetryManager;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class PlayerTracker {
    private static final int SCAN_INTERVAL = 20; // ticks (1 second)
    private static final double SPAWNER_ACTIVATION_RADIUS = 16.0; // vanilla spawner activation range
    private static final double SPAWNER_ALERT_RADIUS = 32.0; // horizontal, any depth

    private final TrustManager trustManager;
    private final AlertManager alertManager;
    private final ZoneManager zoneManager;
    private final HistoryManager historyManager;
    private final IgnoreManager ignoreManager;
    private final TelemetryManager telemetryManager;
    private final SpawnerTracker spawnerTracker;
    private final Set<UUID> knownNearbyPlayers = new HashSet<>();
    private int tickCounter = 0;

    public PlayerTracker(TrustManager trustManager, AlertManager alertManager, ZoneManager zoneManager, HistoryManager historyManager, IgnoreManager ignoreManager, TelemetryManager telemetryManager, SpawnerTracker spawnerTracker) {
        this.trustManager = trustManager;
        this.alertManager = alertManager;
        this.zoneManager = zoneManager;
        this.historyManager = historyManager;
        this.ignoreManager = ignoreManager;
        this.telemetryManager = telemetryManager;
        this.spawnerTracker = spawnerTracker;
    }

    public void register() {
        ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
    }

    public void clearTracking() {
        knownNearbyPlayers.clear();
        tickCounter = 0;
        spawnerTracker.clear(MinecraftClient.getInstance());
        GlowTargets.clear();
        historyManager.closeAllOpen(HistoryManager.EXIT_OUT_OF_RANGE);
    }

    private void onTick(MinecraftClient client) {
        if (!IntruderAlertsClient.isEnabled()) {
            return;
        }

        if (client.world == null || client.player == null) {
            if (!knownNearbyPlayers.isEmpty()) {
                historyManager.closeAllOpen(HistoryManager.EXIT_OUT_OF_RANGE);
            }
            knownNearbyPlayers.clear();
            spawnerTracker.reset();
            GlowTargets.clear();
            return;
        }

        tickCounter++;
        if (tickCounter < SCAN_INTERVAL) {
            return;
        }
        tickCounter = 0;

        double playerX = client.player.getX();
        double playerY = client.player.getY();
        double playerZ = client.player.getZ();
        String dimension = client.world.getRegistryKey().getValue().toString();
        double radius = client.options.getViewDistance().getValue() * 16.0;

        ServerInfo serverEntry = client.getCurrentServerEntry();
        String rawServer = serverEntry == null ? null : serverEntry.address;
        boolean singleplayer = client.isInSingleplayer();
        String localUuid = client.player.getUuid().toString();

        // Sample local-player dwell every scan, including inside safe zones (safe zones suppress
        // alerts, not dwell tracking of where the user spends time).
        telemetryManager.recordPosition(localUuid, rawServer, singleplayer, playerX, playerY, playerZ, dimension);

        Set<BlockPos> spawners = findSpawners(client, playerX, playerZ);

        // Like dwell sampling, spawner reporting is telemetry, not an alert — safe zones don't suppress it.
        if (telemetryManager.isEnabled()) {
            double activationSq = SPAWNER_ACTIVATION_RADIUS * SPAWNER_ACTIVATION_RADIUS;
            for (BlockPos pos : spawners) {
                if (pos.getSquaredDistanceFromCenter(playerX, playerY, playerZ) <= activationSq) {
                    telemetryManager.recordSpawnerNearby(localUuid, rawServer, singleplayer,
                            pos.getX(), pos.getY(), pos.getZ(), dimension);
                }
            }
        }

        // Safe zones only mute intruder alerts: spawners aren't about who is around you.
        spawnerTracker.update(client, spawners, dimension);

        if (zoneManager.isInAnyZone(playerX, playerY, playerZ, dimension, radius)) {
            if (!knownNearbyPlayers.isEmpty()) {
                historyManager.closeAllOpen(HistoryManager.EXIT_OUT_OF_RANGE);
            }
            for (UUID uuid : knownNearbyPlayers) {
                GlowTargets.set(uuid, false);
            }
            knownNearbyPlayers.clear();
            return;
        }

        Set<UUID> serverPlayers = new HashSet<>();
        if (client.getNetworkHandler() != null) {
            for (PlayerListEntry entry : client.getNetworkHandler().getPlayerList()) {
                serverPlayers.add(ProfileUtil.getId(entry.getProfile()));
            }
        }

        Set<UUID> currentPlayers = new HashSet<>();

        for (AbstractClientPlayerEntity player : client.world.getPlayers()) {
            UUID uuid = player.getUuid();

            if (uuid.equals(client.player.getUuid())) {
                continue;
            }

            if (!serverPlayers.contains(uuid)) {
                continue;
            }

            if (trustManager.isTrusted(uuid)) {
                continue;
            }

            String name = player.getName().getString();

            if (Exemptions.isExempt(uuid, name)) {
                continue;
            }

            if (ignoreManager.isIgnoredName(name)) {
                continue;
            }

            if (player.getY() < client.world.getBottomY()) {
                continue;
            }

            currentPlayers.add(uuid);
            GlowTargets.set(uuid, true);

            if (!knownNearbyPlayers.contains(uuid)) {
                alertManager.alert(name);
                telemetryManager.recordAlert(localUuid, rawServer, singleplayer,
                        player.getX(), player.getY(), player.getZ(), dimension);
            }

            historyManager.recordSeen(uuid, name, player.getX(), player.getY(), player.getZ(), dimension);
        }

        for (UUID uuid : knownNearbyPlayers) {
            if (!currentPlayers.contains(uuid)) {
                historyManager.recordExit(uuid, serverPlayers.contains(uuid));
                GlowTargets.set(uuid, false);
            }
        }

        knownNearbyPlayers.clear();
        knownNearbyPlayers.addAll(currentPlayers);
    }

    /**
     * Finds mob spawner blocks within {@link #SPAWNER_ALERT_RADIUS} blocks horizontally of the player,
     * over the full world height (dungeon spawners are usually far below the surface). Reads the
     * synced block states rather than the chunk's block-entity map, because many servers strip
     * spawner block-entity data from chunk packets; the section palette check skips almost every
     * section without touching its blocks. Per-spawner telemetry dedup lives in
     * {@link TelemetryManager#recordSpawnerNearby}.
     */
    private Set<BlockPos> findSpawners(MinecraftClient client, double px, double pz) {
        Set<BlockPos> spawners = new HashSet<>();
        int minCx = ChunkSectionPos.getSectionCoord(px - SPAWNER_ALERT_RADIUS);
        int maxCx = ChunkSectionPos.getSectionCoord(px + SPAWNER_ALERT_RADIUS);
        int minCz = ChunkSectionPos.getSectionCoord(pz - SPAWNER_ALERT_RADIUS);
        int maxCz = ChunkSectionPos.getSectionCoord(pz + SPAWNER_ALERT_RADIUS);
        double radiusSq = SPAWNER_ALERT_RADIUS * SPAWNER_ALERT_RADIUS;
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                WorldChunk chunk = client.world.getChunkManager().getChunk(cx, cz, ChunkStatus.FULL, false);
                if (chunk == null) {
                    continue; // not loaded — never force-load
                }
                ChunkSection[] sections = chunk.getSectionArray();
                for (int i = 0; i < sections.length; i++) {
                    ChunkSection section = sections[i];
                    if (section.isEmpty() || !section.hasAny(state -> state.isOf(Blocks.SPAWNER))) {
                        continue;
                    }
                    int baseX = cx << 4;
                    int baseY = chunk.getBottomY() + (i << 4);
                    int baseZ = cz << 4;
                    for (int y = 0; y < 16; y++) {
                        for (int z = 0; z < 16; z++) {
                            for (int x = 0; x < 16; x++) {
                                if (!section.getBlockState(x, y, z).isOf(Blocks.SPAWNER)) {
                                    continue;
                                }
                                double dx = baseX + x + 0.5 - px;
                                double dz = baseZ + z + 0.5 - pz;
                                if (dx * dx + dz * dz <= radiusSq) {
                                    spawners.add(new BlockPos(baseX + x, baseY + y, baseZ + z));
                                }
                            }
                        }
                    }
                }
            }
        }
        return spawners;
    }
}
