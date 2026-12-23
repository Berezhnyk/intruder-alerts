package com.intruderalerts.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public class HistoryManager {
    public static final String EXIT_OUT_OF_RANGE = "OUT_OF_RANGE";
    public static final String EXIT_LOGGED_OUT = "LOGGED_OUT";

    // Per server, so a busy server can't push another server's encounters out.
    private static final int MAX_ENTRIES = 500;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type ENTRY_LIST_TYPE = new TypeToken<List<HistoryEntry>>() {}.getType();

    private final Path configPath;
    private final List<HistoryEntry> entries = new ArrayList<>();
    private final Map<UUID, HistoryEntry> openEncounters = new HashMap<>();
    // ServerKey of the server being played (or last played), which every view is scoped to.
    private String currentServer;
    // Bumped whenever an entry is added, closed or removed, so open screens know to rebuild their list.
    private int revision;

    public HistoryManager() {
        this.configPath = FabricLoader.getInstance().getConfigDir().resolve("intruderalerts_history.json");
        load();
    }

    public void recordSeen(UUID uuid, String name, double x, double y, double z, String dimension) {
        long now = System.currentTimeMillis();
        HistoryEntry open = openEncounters.get(uuid);
        if (open == null) {
            HistoryEntry entry = new HistoryEntry();
            entry.uuid = uuid.toString();
            entry.server = currentServer;
            entry.name = name;
            entry.enteredAt = now;
            entry.enterX = x;
            entry.enterY = y;
            entry.enterZ = z;
            entry.enterDimension = dimension;
            entry.lastSeenAt = now;
            entry.lastX = x;
            entry.lastY = y;
            entry.lastZ = z;
            entry.lastDimension = dimension;
            entries.add(entry);
            openEncounters.put(uuid, entry);
            trim();
            save();
        } else {
            open.name = name;
            open.lastSeenAt = now;
            open.lastX = x;
            open.lastY = y;
            open.lastZ = z;
            open.lastDimension = dimension;
        }
    }

    public void recordExit(UUID uuid, boolean stillInTabList) {
        HistoryEntry open = openEncounters.remove(uuid);
        if (open == null) {
            return;
        }
        open.exitedAt = System.currentTimeMillis();
        open.exitReason = stillInTabList ? EXIT_OUT_OF_RANGE : EXIT_LOGGED_OUT;
        save();
    }

    public void closeAllOpen(String reason) {
        if (openEncounters.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        for (HistoryEntry entry : openEncounters.values()) {
            entry.exitedAt = now;
            entry.exitReason = reason;
        }
        openEncounters.clear();
        save();
    }

    /** Scopes recording and every view to {@code serverKey} (see {@link ServerKey}). */
    public void setCurrentServer(String serverKey) {
        if (Objects.equals(currentServer, serverKey)) {
            return;
        }
        closeAllOpen(EXIT_OUT_OF_RANGE);
        currentServer = serverKey;
        revision++;
    }

    /** Entries recorded on the current server, oldest first. */
    public List<HistoryEntry> getEntries() {
        List<HistoryEntry> result = new ArrayList<>();
        for (HistoryEntry entry : entries) {
            if (isCurrentServer(entry)) {
                result.add(entry);
            }
        }
        return Collections.unmodifiableList(result);
    }

    public int getRevision() {
        return revision;
    }

    public Set<String> getKnownNames() {
        Set<String> names = new LinkedHashSet<>();
        for (HistoryEntry entry : entries) {
            if (entry.name != null && isCurrentServer(entry)) {
                names.add(entry.name);
            }
        }
        return Collections.unmodifiableSet(names);
    }

    /** Clears the current server's history only. */
    public void clear() {
        entries.removeIf(this::isCurrentServer);
        openEncounters.clear();
        save();
    }

    private boolean isCurrentServer(HistoryEntry entry) {
        return Objects.equals(entry.server, currentServer);
    }

    private void trim() {
        int count = 0;
        for (HistoryEntry entry : entries) {
            if (isCurrentServer(entry)) {
                count++;
            }
        }
        for (int i = 0; i < entries.size() && count > MAX_ENTRIES; ) {
            HistoryEntry entry = entries.get(i);
            if (!isCurrentServer(entry)) {
                i++;
                continue;
            }
            entries.remove(i);
            count--;
            if (entry.exitedAt == null) {
                try {
                    openEncounters.remove(UUID.fromString(entry.uuid));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
    }

    private void load() {
        if (!Files.exists(configPath)) {
            return;
        }
        try {
            String json = Files.readString(configPath);
            List<HistoryEntry> loaded = GSON.fromJson(json, ENTRY_LIST_TYPE);
            if (loaded != null) {
                for (HistoryEntry entry : loaded) {
                    if (entry.exitedAt == null) {
                        entry.exitedAt = entry.lastSeenAt;
                        entry.exitReason = EXIT_OUT_OF_RANGE;
                    }
                    entries.add(entry);
                }
                // Until a server is joined (e.g. ModMenu on the title screen), show the last one played.
                if (!entries.isEmpty()) {
                    currentServer = entries.get(entries.size() - 1).server;
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void save() {
        revision++;
        try {
            Files.createDirectories(configPath.getParent());
            Files.writeString(configPath, GSON.toJson(entries));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static class HistoryEntry {
        public String uuid;
        public String name;
        // ServerKey of the server it was recorded on; null for entries from before servers were tracked.
        public String server;
        public long enteredAt;
        public double enterX;
        public double enterY;
        public double enterZ;
        public String enterDimension;
        public long lastSeenAt;
        public double lastX;
        public double lastY;
        public double lastZ;
        public String lastDimension;
        public Long exitedAt;
        public String exitReason;
    }
}
