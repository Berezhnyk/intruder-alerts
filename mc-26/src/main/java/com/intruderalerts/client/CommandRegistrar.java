package com.intruderalerts.client;

import com.intruderalerts.core.TelemetryManager;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.ChatFormatting;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

public class CommandRegistrar {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static TelemetryManager TELEMETRY;

    public static void register(TrustManager trustManager, PlayerTracker playerTracker, ZoneManager zoneManager, AlertManager alertManager, SettingsManager settingsManager, HistoryManager historyManager, IgnoreManager ignoreManager, TelemetryManager telemetryManager) {
        TELEMETRY = telemetryManager;
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(literal("intruder")
                    .executes(ctx -> executeGui(ctx.getSource(), "gui.open"))
                    .then(literal("demo")
                            .then(argument("name", StringArgumentType.word())
                                    .executes(ctx -> {
                                        record("demo", ctx.getSource());
                                        alertManager.alert(StringArgumentType.getString(ctx, "name"));
                                        return 1;
                                    })
                            )
                    )
                    .then(literal("trust")
                            .then(argument("name", StringArgumentType.word())
                                    .suggests(suggestOnlinePlayers())
                                    .executes(ctx -> {
                                        String name = StringArgumentType.getString(ctx, "name");
                                        return executeTrust(ctx.getSource(), trustManager, name);
                                    })
                            )
                    )
                    .then(literal("untrust")
                            .then(argument("name", StringArgumentType.word())
                                    .suggests(suggestTrustedPlayers(trustManager))
                                    .executes(ctx -> {
                                        String name = StringArgumentType.getString(ctx, "name");
                                        return executeUntrust(ctx.getSource(), trustManager, name);
                                    })
                            )
                    )
                    .then(literal("list")
                            .executes(ctx -> executeList(ctx.getSource(), trustManager))
                    )
                    .then(literal("toggle")
                            .executes(ctx -> executeToggle(ctx.getSource(), playerTracker))
                    )
                    .then(literal("gui")
                            .executes(ctx -> executeGui(ctx.getSource(), "gui"))
                    )
                    .then(literal("settings")
                            .then(literal("sounds")
                                    .then(literal("toggle")
                                            .executes(ctx -> executeSettingsSoundsToggle(ctx.getSource(), settingsManager))
                                    )
                                    .then(literal("set")
                                            .then(argument("sound", StringArgumentType.greedyString())
                                                    .suggests(suggestSounds())
                                                    .executes(ctx -> executeSettingsSoundsSet(ctx.getSource(), settingsManager, alertManager, StringArgumentType.getString(ctx, "sound")))
                                            )
                                    )
                                    .then(literal("volume")
                                            .then(argument("percent", IntegerArgumentType.integer(0, 100))
                                                    .executes(ctx -> executeSettingsSoundsVolume(ctx.getSource(), settingsManager, alertManager, IntegerArgumentType.getInteger(ctx, "percent")))
                                            )
                                    )
                            )
                            .then(literal("chat")
                                    .then(literal("toggle")
                                            .executes(ctx -> executeSettingToggle(ctx.getSource(), "chat", settingsManager.toggleChat()))
                                    )
                            )
                            .then(literal("toast")
                                    .then(literal("toggle")
                                            .executes(ctx -> executeSettingToggle(ctx.getSource(), "toast", settingsManager.toggleToast()))
                                    )
                            )
                            .then(literal("glow")
                                    .then(literal("toggle")
                                            .executes(ctx -> executeSettingToggle(ctx.getSource(), "glow", settingsManager.toggleGlow()))
                                    )
                            )
                            .then(literal("spawners")
                                    .then(literal("toggle")
                                            .executes(ctx -> executeSettingToggle(ctx.getSource(), "spawners", settingsManager.toggleSpawnerAlerts()))
                                    )
                            )
                            .then(literal("hud")
                                    .then(literal("toggle")
                                            .executes(ctx -> executeSettingsHudToggle(ctx.getSource(), settingsManager))
                                    )
                            )
                    )
                    .then(literal("telemetry")
                            .then(literal("on")
                                    .executes(ctx -> executeTelemetry(ctx.getSource(), telemetryManager, Boolean.TRUE))
                            )
                            .then(literal("off")
                                    .executes(ctx -> executeTelemetry(ctx.getSource(), telemetryManager, Boolean.FALSE))
                            )
                            .then(literal("status")
                                    .executes(ctx -> executeTelemetry(ctx.getSource(), telemetryManager, null))
                            )
                    )
                    .then(literal("history")
                            .executes(ctx -> executeHistoryList(ctx.getSource(), historyManager, null))
                            .then(literal("clear")
                                    .executes(ctx -> executeHistoryClear(ctx.getSource(), historyManager))
                            )
                            .then(argument("name", StringArgumentType.word())
                                    .suggests(suggestHistoryNames(historyManager))
                                    .executes(ctx -> executeHistoryList(ctx.getSource(), historyManager, StringArgumentType.getString(ctx, "name")))
                            )
                    )
                    .then(literal("ignore")
                            .then(literal("add")
                                    .then(argument("name", StringArgumentType.word())
                                            .suggests(suggestOnlinePlayers())
                                            .executes(ctx -> executeIgnoreAdd(ctx.getSource(), ignoreManager, StringArgumentType.getString(ctx, "name")))
                                    )
                            )
                            .then(literal("remove")
                                    .then(argument("name", StringArgumentType.word())
                                            .suggests(suggestIgnoredNames(ignoreManager))
                                            .executes(ctx -> executeIgnoreRemove(ctx.getSource(), ignoreManager, StringArgumentType.getString(ctx, "name")))
                                    )
                            )
                            .then(literal("list")
                                    .executes(ctx -> executeIgnoreList(ctx.getSource(), ignoreManager))
                            )
                    )
                    .then(literal("zone")
                            .then(literal("add")
                                    .then(argument("name", StringArgumentType.word())
                                            .executes(ctx -> {
                                                String name = StringArgumentType.getString(ctx, "name");
                                                return executeZoneAdd(ctx.getSource(), zoneManager, name);
                                            })
                                    )
                            )
                            .then(literal("remove")
                                    .then(argument("name", StringArgumentType.word())
                                            .suggests(suggestZoneNames(zoneManager))
                                            .executes(ctx -> {
                                                String name = StringArgumentType.getString(ctx, "name");
                                                return executeZoneRemove(ctx.getSource(), zoneManager, name);
                                            })
                                    )
                            )
                            .then(literal("list")
                                    .executes(ctx -> executeZoneList(ctx.getSource(), zoneManager))
                            )
                    )
            );
        });
    }

    /** Emits a command_used telemetry event for any /intruder command. */
    private static void record(String command, FabricClientCommandSource source) {
        if (TELEMETRY == null) {
            return;
        }
        Minecraft client = source.getClient();
        String uuid = client.player == null ? null : client.player.getUUID().toString();
        ServerData entry = client.getCurrentServer();
        String rawServer = entry == null ? null : entry.ip;
        TELEMETRY.recordCommand(uuid, rawServer, client.hasSingleplayerServer(), command);
    }

    private static int executeTrust(FabricClientCommandSource source, TrustManager trustManager, String name) {
        record("trust", source);
        Minecraft client = source.getClient();
        if (client.getConnection() == null) {
            source.sendError(Component.translatable("intruderalerts.error.not_connected"));
            return 0;
        }

        for (PlayerInfo entry : client.getConnection().getOnlinePlayers()) {
            if (ProfileUtil.getName(entry.getProfile()).equalsIgnoreCase(name)) {
                sendTrustResult(source, trustManager, ProfileUtil.getId(entry.getProfile()), ProfileUtil.getName(entry.getProfile()));
                return 1;
            }
        }

        // Not on this server — resolve the name through the Mojang API instead.
        if (!ProfileLookup.isValidName(name)) {
            source.sendError(Component.translatable("intruderalerts.error.invalid_name", name));
            return 0;
        }

        source.sendFeedback(Component.empty()
                .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.GREEN))
                .append(Component.translatable("intruderalerts.command.trust.looking_up",
                        Component.literal(name).withStyle(ChatFormatting.YELLOW)).withStyle(ChatFormatting.WHITE)));

        ProfileLookup.byName(name).whenComplete((profile, error) -> client.execute(() -> {
            if (error != null) {
                source.sendError(Component.translatable("intruderalerts.error.lookup_failed", name));
            } else if (profile.isEmpty()) {
                source.sendError(Component.translatable("intruderalerts.error.player_not_found", name));
            } else {
                sendTrustResult(source, trustManager, profile.get().uuid(), profile.get().name());
            }
        }));

        return 1;
    }

    private static void sendTrustResult(FabricClientCommandSource source, TrustManager trustManager, UUID uuid, String actualName) {
        if (trustManager.trust(uuid, actualName)) {
            source.sendFeedback(Component.empty()
                    .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.GREEN))
                    .append(Component.translatable("intruderalerts.command.trust.success",
                            Component.literal(actualName).withStyle(ChatFormatting.YELLOW)).withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(" (" + uuid + ")").withStyle(ChatFormatting.GRAY)));
        } else {
            source.sendFeedback(Component.empty()
                    .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.YELLOW))
                    .append(Component.translatable("intruderalerts.command.trust.already",
                            Component.literal(actualName).withStyle(ChatFormatting.YELLOW)).withStyle(ChatFormatting.WHITE)));
        }
    }

    private static int executeUntrust(FabricClientCommandSource source, TrustManager trustManager, String name) {
        record("untrust", source);
        if (trustManager.untrust(name)) {
            source.sendFeedback(Component.empty()
                    .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.GREEN))
                    .append(Component.translatable("intruderalerts.command.untrust.success",
                            Component.literal(name).withStyle(ChatFormatting.YELLOW)).withStyle(ChatFormatting.WHITE)));
        } else {
            source.sendError(Component.translatable("intruderalerts.error.player_not_trusted", name));
        }

        return 1;
    }

    private static int executeList(FabricClientCommandSource source, TrustManager trustManager) {
        record("list", source);
        var entries = trustManager.getTrustedEntries();
        if (entries.isEmpty()) {
            source.sendFeedback(Component.empty()
                    .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.GREEN))
                    .append(Component.translatable("intruderalerts.command.list.empty").withStyle(ChatFormatting.WHITE)));
            return 1;
        }

        source.sendFeedback(Component.empty()
                .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.GREEN))
                .append(Component.translatable("intruderalerts.command.list.header").withStyle(ChatFormatting.WHITE)));

        for (Map.Entry<UUID, String> entry : entries) {
            source.sendFeedback(Component.empty()
                    .append(Component.literal("  - ").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal(entry.getValue()).withStyle(ChatFormatting.YELLOW))
                    .append(Component.literal(" (" + entry.getKey() + ")").withStyle(ChatFormatting.GRAY)));
        }

        return 1;
    }

    private static int executeToggle(FabricClientCommandSource source, PlayerTracker playerTracker) {
        record("toggle", source);
        // setEnabled(false) inside toggleEnabled already clears tracking.
        boolean enabled = IntruderAlertsClient.toggleEnabled();

        source.sendFeedback(Component.empty()
                .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.GREEN))
                .append(enabled
                        ? Component.translatable("intruderalerts.command.toggle.enabled").withStyle(ChatFormatting.GREEN)
                        : Component.translatable("intruderalerts.command.toggle.disabled").withStyle(ChatFormatting.RED)));

        return 1;
    }

    private static SuggestionProvider<FabricClientCommandSource> suggestOnlinePlayers() {
        return (ctx, builder) -> {
            Minecraft client = ctx.getSource().getClient();
            if (client.getConnection() != null) {
                for (PlayerInfo entry : client.getConnection().getOnlinePlayers()) {
                    String name = ProfileUtil.getName(entry.getProfile());
                    if (name.toLowerCase().startsWith(builder.getRemainingLowerCase())) {
                        builder.suggest(name);
                    }
                }
            }
            return builder.buildFuture();
        };
    }

    private static SuggestionProvider<FabricClientCommandSource> suggestTrustedPlayers(TrustManager trustManager) {
        return (ctx, builder) -> {
            for (String name : trustManager.getTrustedNames()) {
                if (name.toLowerCase().startsWith(builder.getRemainingLowerCase())) {
                    builder.suggest(name);
                }
            }
            return builder.buildFuture();
        };
    }

    private static SuggestionProvider<FabricClientCommandSource> suggestZoneNames(ZoneManager zoneManager) {
        return (ctx, builder) -> {
            for (String name : zoneManager.getZoneNames()) {
                if (name.toLowerCase().startsWith(builder.getRemainingLowerCase())) {
                    builder.suggest(name);
                }
            }
            return builder.buildFuture();
        };
    }

    private static int executeSettingsSoundsToggle(FabricClientCommandSource source, SettingsManager settingsManager) {
        record("settings.sounds.toggle", source);
        boolean enabled = settingsManager.toggleSound();

        source.sendFeedback(Component.empty()
                .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.GREEN))
                .append(enabled
                        ? Component.translatable("intruderalerts.command.settings.sounds.enabled").withStyle(ChatFormatting.GREEN)
                        : Component.translatable("intruderalerts.command.settings.sounds.disabled").withStyle(ChatFormatting.RED)));

        return 1;
    }

    private static SuggestionProvider<FabricClientCommandSource> suggestSounds() {
        return (ctx, builder) -> {
            for (Identifier id : ctx.getSource().getClient().getSoundManager().getAvailableSounds()) {
                if (id.toString().contains(builder.getRemainingLowerCase())) {
                    builder.suggest(id.toString());
                }
            }
            return builder.buildFuture();
        };
    }

    private static int executeSettingsSoundsSet(FabricClientCommandSource source, SettingsManager settingsManager, AlertManager alertManager, String sound) {
        record("settings.sounds.set", source);
        Identifier id = Identifier.tryParse(sound.trim());
        if (id == null || source.getClient().getSoundManager().getSoundEvent(id) == null) {
            source.sendError(Component.translatable("intruderalerts.error.sound_not_found", sound));
            return 0;
        }
        settingsManager.setAlertSound(id.toString());
        alertManager.playAlertSound();
        source.sendFeedback(Component.empty()
                .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.GREEN))
                .append(Component.translatable("intruderalerts.config.sound_choice",
                        Component.literal(id.toString()).withStyle(ChatFormatting.YELLOW)).withStyle(ChatFormatting.WHITE)));
        return 1;
    }

    private static int executeSettingsSoundsVolume(FabricClientCommandSource source, SettingsManager settingsManager, AlertManager alertManager, int percent) {
        record("settings.sounds.volume", source);
        settingsManager.setSoundVolume(percent);
        alertManager.playAlertSound();
        source.sendFeedback(Component.empty()
                .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.GREEN))
                .append(Component.translatable("intruderalerts.config.volume",
                        Component.literal(percent + "%").withStyle(ChatFormatting.YELLOW)).withStyle(ChatFormatting.WHITE)));
        return 1;
    }

    /** Reports the new state of the chat, toast, glow or spawners setting. */
    private static int executeSettingToggle(FabricClientCommandSource source, String setting, boolean enabled) {
        record("settings." + setting + ".toggle", source);
        source.sendFeedback(Component.empty()
                .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.GREEN))
                .append(Component.translatable("intruderalerts.config." + setting).withStyle(ChatFormatting.WHITE))
                .append(Component.literal(": ").withStyle(ChatFormatting.WHITE))
                .append(enabled
                        ? Component.translatable("intruderalerts.command.toggle.enabled").withStyle(ChatFormatting.GREEN)
                        : Component.translatable("intruderalerts.command.toggle.disabled").withStyle(ChatFormatting.RED)));
        return 1;
    }

    private static int executeSettingsHudToggle(FabricClientCommandSource source, SettingsManager settingsManager) {
        record("settings.hud.toggle", source);
        boolean enabled = settingsManager.toggleHud();

        source.sendFeedback(Component.empty()
                .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.GREEN))
                .append(enabled
                        ? Component.translatable("intruderalerts.command.settings.hud.enabled").withStyle(ChatFormatting.GREEN)
                        : Component.translatable("intruderalerts.command.settings.hud.disabled").withStyle(ChatFormatting.RED)));

        return 1;
    }

    private static int executeGui(FabricClientCommandSource source, String command) {
        record(command, source);
        Minecraft client = source.getClient();
        // Defer a tick: opening the screen directly would be undone when the chat screen
        // closes after the command finishes.
        client.schedule(() -> client.setScreenAndShow(new IntruderScreen(null)));
        return 1;
    }

    private static int executeTelemetry(FabricClientCommandSource source, TelemetryManager telemetryManager, Boolean target) {
        record("telemetry." + (target == null ? "status" : target ? "on" : "off"), source);
        if (target != null) {
            telemetryManager.setEnabled(target);
        }
        boolean on = telemetryManager.isEnabled();
        String key;
        if (target == null) {
            key = on ? "intruderalerts.command.telemetry.status_on" : "intruderalerts.command.telemetry.status_off";
        } else {
            key = on ? "intruderalerts.command.telemetry.enabled" : "intruderalerts.command.telemetry.disabled";
        }

        source.sendFeedback(Component.empty()
                .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.GREEN))
                .append(Component.translatable(key).withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED)));

        return 1;
    }

    private static int executeZoneAdd(FabricClientCommandSource source, ZoneManager zoneManager, String name) {
        record("zone.add", source);
        Minecraft client = source.getClient();
        if (client.player == null) {
            source.sendError(Component.translatable("intruderalerts.error.not_in_world"));
            return 0;
        }

        double x = client.player.getX();
        double y = client.player.getY();
        double z = client.player.getZ();
        String dimension = client.level.dimension().identifier().toString();

        if (zoneManager.addZone(name, x, y, z, dimension)) {
            source.sendFeedback(Component.empty()
                    .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.GREEN))
                    .append(Component.translatable("intruderalerts.command.zone.added",
                            Component.literal(name).withStyle(ChatFormatting.YELLOW)).withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(String.format(" at %.0f, %.0f, %.0f in %s", x, y, z, dimension)).withStyle(ChatFormatting.GRAY)));
        } else {
            source.sendFeedback(Component.empty()
                    .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.YELLOW))
                    .append(Component.translatable("intruderalerts.command.zone.exists",
                            Component.literal(name).withStyle(ChatFormatting.YELLOW)).withStyle(ChatFormatting.WHITE)));
        }

        return 1;
    }

    private static int executeZoneRemove(FabricClientCommandSource source, ZoneManager zoneManager, String name) {
        record("zone.remove", source);
        if (zoneManager.removeZone(name)) {
            source.sendFeedback(Component.empty()
                    .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.GREEN))
                    .append(Component.translatable("intruderalerts.command.zone.removed",
                            Component.literal(name).withStyle(ChatFormatting.YELLOW)).withStyle(ChatFormatting.WHITE)));
        } else {
            source.sendError(Component.translatable("intruderalerts.error.zone_not_found", name));
        }

        return 1;
    }

    private static int executeZoneList(FabricClientCommandSource source, ZoneManager zoneManager) {
        record("zone.list", source);
        var zones = zoneManager.getZones();
        if (zones.isEmpty()) {
            source.sendFeedback(Component.empty()
                    .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.GREEN))
                    .append(Component.translatable("intruderalerts.command.zone.list_empty").withStyle(ChatFormatting.WHITE)));
            return 1;
        }

        source.sendFeedback(Component.empty()
                .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.GREEN))
                .append(Component.translatable("intruderalerts.command.zone.list_header").withStyle(ChatFormatting.WHITE)));

        for (ZoneManager.ZoneEntry zone : zones) {
            source.sendFeedback(Component.empty()
                    .append(Component.literal("  - ").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal(zone.name).withStyle(ChatFormatting.YELLOW))
                    .append(Component.literal(String.format(" (%.0f, %.0f, %.0f in %s)", zone.x, zone.y, zone.z, zone.dimension)).withStyle(ChatFormatting.GRAY)));
        }

        return 1;
    }

    private static int executeIgnoreAdd(FabricClientCommandSource source, IgnoreManager ignoreManager, String name) {
        record("ignore.add", source);
        if (ignoreManager.addName(name)) {
            source.sendFeedback(Component.empty()
                    .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.GREEN))
                    .append(Component.translatable("intruderalerts.command.ignore.added",
                            Component.literal(name).withStyle(ChatFormatting.YELLOW)).withStyle(ChatFormatting.WHITE)));
        } else {
            source.sendFeedback(Component.empty()
                    .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.YELLOW))
                    .append(Component.translatable("intruderalerts.command.ignore.exists",
                            Component.literal(name).withStyle(ChatFormatting.YELLOW)).withStyle(ChatFormatting.WHITE)));
        }
        return 1;
    }

    private static int executeIgnoreRemove(FabricClientCommandSource source, IgnoreManager ignoreManager, String name) {
        record("ignore.remove", source);
        if (ignoreManager.removeName(name)) {
            source.sendFeedback(Component.empty()
                    .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.GREEN))
                    .append(Component.translatable("intruderalerts.command.ignore.removed",
                            Component.literal(name).withStyle(ChatFormatting.YELLOW)).withStyle(ChatFormatting.WHITE)));
        } else {
            source.sendError(Component.translatable("intruderalerts.error.ignore_not_found", name));
        }
        return 1;
    }

    private static int executeIgnoreList(FabricClientCommandSource source, IgnoreManager ignoreManager) {
        record("ignore.list", source);
        List<String> names = ignoreManager.getNames();
        if (names.isEmpty()) {
            source.sendFeedback(Component.empty()
                    .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.GREEN))
                    .append(Component.translatable("intruderalerts.command.ignore.list_empty").withStyle(ChatFormatting.WHITE)));
            return 1;
        }

        source.sendFeedback(Component.empty()
                .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.GREEN))
                .append(Component.translatable("intruderalerts.command.ignore.list_header").withStyle(ChatFormatting.WHITE)));

        for (String name : names) {
            source.sendFeedback(Component.empty()
                    .append(Component.literal("  - ").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal(name).withStyle(ChatFormatting.YELLOW)));
        }
        return 1;
    }

    private static SuggestionProvider<FabricClientCommandSource> suggestIgnoredNames(IgnoreManager ignoreManager) {
        return (ctx, builder) -> {
            for (String name : ignoreManager.getNames()) {
                if (name.toLowerCase().startsWith(builder.getRemainingLowerCase())) {
                    builder.suggest(name);
                }
            }
            return builder.buildFuture();
        };
    }

    private static int executeHistoryList(FabricClientCommandSource source, HistoryManager historyManager, String filterName) {
        record(filterName == null ? "history" : "history.filter", source);
        List<HistoryManager.HistoryEntry> all = historyManager.getEntries();
        List<HistoryManager.HistoryEntry> filtered = new ArrayList<>();
        for (HistoryManager.HistoryEntry entry : all) {
            if (filterName == null || (entry.name != null && entry.name.equalsIgnoreCase(filterName))) {
                filtered.add(entry);
            }
        }

        if (filtered.isEmpty()) {
            Component body = filterName == null
                    ? Component.translatable("intruderalerts.command.history.empty")
                    : Component.translatable("intruderalerts.command.history.not_found", Component.literal(filterName).withStyle(ChatFormatting.YELLOW));
            source.sendFeedback(Component.empty()
                    .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.GREEN))
                    .append(body.copy().withStyle(ChatFormatting.WHITE)));
            return 1;
        }

        source.sendFeedback(Component.empty()
                .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.GREEN))
                .append(Component.translatable("intruderalerts.command.history.header").withStyle(ChatFormatting.WHITE)));

        int start = filterName == null ? Math.max(0, filtered.size() - 20) : 0;
        for (int i = filtered.size() - 1; i >= start; i--) {
            HistoryManager.HistoryEntry entry = filtered.get(i);
            source.sendFeedback(formatHistoryRow(entry));
        }

        return 1;
    }

    private static Component formatHistoryRow(HistoryManager.HistoryEntry entry) {
        String enteredAt = formatTime(entry.enteredAt);
        String enterCoords = String.format("%.0f, %.0f, %.0f in %s",
                entry.enterX, entry.enterY, entry.enterZ, entry.enterDimension);
        String lastCoords = String.format("%.0f, %.0f, %.0f in %s",
                entry.lastX, entry.lastY, entry.lastZ, entry.lastDimension);

        Component base = Component.empty()
                .append(Component.literal("  - ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(entry.name == null ? entry.uuid : entry.name).withStyle(ChatFormatting.YELLOW))
                .append(Component.literal(" entered ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(enteredAt).withStyle(ChatFormatting.WHITE))
                .append(Component.literal(" at ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(enterCoords).withStyle(ChatFormatting.WHITE));

        if (entry.exitedAt == null) {
            return base.copy()
                    .append(Component.literal(" · ").withStyle(ChatFormatting.GRAY))
                    .append(Component.translatable("intruderalerts.command.history.row_open").withStyle(ChatFormatting.GREEN));
        }

        String exitedAt = formatTime(entry.exitedAt);
        ChatFormatting reasonColor = HistoryManager.EXIT_LOGGED_OUT.equals(entry.exitReason) ? ChatFormatting.RED : ChatFormatting.AQUA;
        String reasonKey = HistoryManager.EXIT_LOGGED_OUT.equals(entry.exitReason)
                ? "intruderalerts.command.history.exit_logout"
                : "intruderalerts.command.history.exit_range";

        return base.copy()
                .append(Component.literal(" · ").withStyle(ChatFormatting.GRAY))
                .append(Component.translatable(reasonKey).withStyle(reasonColor))
                .append(Component.literal(" ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(exitedAt).withStyle(ChatFormatting.WHITE))
                .append(Component.literal(" at ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(lastCoords).withStyle(ChatFormatting.WHITE));
    }

    private static String formatTime(long epochMillis) {
        return TIME_FORMATTER.format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()));
    }

    private static int executeHistoryClear(FabricClientCommandSource source, HistoryManager historyManager) {
        record("history.clear", source);
        historyManager.clear();
        source.sendFeedback(Component.empty()
                .append(Component.translatable("intruderalerts.prefix").withStyle(ChatFormatting.GREEN))
                .append(Component.translatable("intruderalerts.command.history.cleared").withStyle(ChatFormatting.WHITE)));
        return 1;
    }

    private static SuggestionProvider<FabricClientCommandSource> suggestHistoryNames(HistoryManager historyManager) {
        return (ctx, builder) -> {
            for (String name : historyManager.getKnownNames()) {
                if (name.toLowerCase().startsWith(builder.getRemainingLowerCase())) {
                    builder.suggest(name);
                }
            }
            return builder.buildFuture();
        };
    }
}
