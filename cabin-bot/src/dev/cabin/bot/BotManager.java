package dev.cabin.bot;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Action;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.util.FakePlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Manages persistent bot definitions, lightweight 5x5 entity-ticking chunk tickets,
 * natural mob-spawning range registration, client Tab/entity visibility packets,
 * and auto-pause when no real players are online.
 */
public final class BotManager {
    public static final int MAX_BOTS = 5;
    public static final int NATURAL_SPAWN_CHUNK_RADIUS = 8;
    private static final int BOT_TICKET_LEVEL = 4;
    private static final Pattern VALID_NAME = Pattern.compile("^[A-Za-z0-9_-]{1,16}$");
    private static final Logger LOGGER = LoggerFactory.getLogger("cabin_bot");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final TicketType<ChunkPos> BOT_TICKET =
        TicketType.m_9462_("cabin_bot", Comparator.comparingLong(ChunkPos::m_45588_));

    private static final Map<String, BotEntry> ENTRIES = new LinkedHashMap<>();
    private static final Map<String, ActiveBot> ACTIVE = new LinkedHashMap<>();
    private static volatile Map<DistanceManager, LongSet> botSpawnChunks = Collections.emptyMap();
    private static boolean keepOffline = false;
    private static Path storagePath;

    public static final class BotEntry {
        public String name;
        public String dimension;
        public double x;
        public double y;
        public double z;
        public float yaw;
        public float pitch;
    }

    private static final class BotStore {
        public boolean keepOffline = false;
        public List<BotEntry> bots = new ArrayList<>();
    }

    private static final class ActiveBot {
        final CabinBotPlayer player;
        final ServerLevel level;
        final ChunkPos chunkPos;

        ActiveBot(CabinBotPlayer player, ServerLevel level, ChunkPos chunkPos) {
            this.player = player;
            this.level = level;
            this.chunkPos = chunkPos;
        }
    }

    public static final class BotStatus {
        public final BotEntry entry;
        public final boolean active;

        BotStatus(BotEntry entry, boolean active) {
            this.entry = entry;
            this.active = active;
        }
    }

    public enum SpawnOutcome {
        SPAWNED,
        MOVED,
        SAVED_PAUSED,
        INVALID_NAME,
        LIMIT_REACHED
    }

    private BotManager() {
    }

    public static boolean isValidName(String name) {
        return name != null && VALID_NAME.matcher(name).matches();
    }

    private static String keyOf(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    public static synchronized void resetAndLoad(MinecraftServer server) {
        ENTRIES.clear();
        ACTIVE.clear();
        rebuildBotSpawnChunks();
        keepOffline = false;
        storagePath = server.m_129843_(LevelResource.f_78182_).resolve("data").resolve("cabin_bots.json");
        if (!Files.exists(storagePath)) {
            LOGGER.info("No existing cabin_bots.json found; starting with 0 bots (keepOffline=false).");
            return;
        }
        try {
            String raw = Files.readString(storagePath, StandardCharsets.UTF_8).trim();
            if (raw.isEmpty()) {
                return;
            }
            BotStore store = GSON.fromJson(raw, BotStore.class);
            if (store == null) {
                return;
            }
            keepOffline = store.keepOffline;
            if (store.bots != null) {
                for (BotEntry entry : store.bots) {
                    if (entry != null && isValidName(entry.name) && entry.dimension != null && ENTRIES.size() < MAX_BOTS) {
                        ENTRIES.put(keyOf(entry.name), entry);
                    }
                }
            }
            LOGGER.info("Loaded {} saved bot(s) (keepOffline={}) from {}", ENTRIES.size(), keepOffline, storagePath);
        } catch (Exception e) {
            LOGGER.error("Failed to load cabin_bots.json from {}", storagePath, e);
        }
    }

    public static synchronized void onServerStarted(MinecraftServer server) {
        if (keepOffline && !ENTRIES.isEmpty()) {
            activateAll(server);
        }
    }

    public static synchronized void onServerStopping(MinecraftServer server) {
        deactivateAll(server);
    }

    public static synchronized void onRealPlayerLoggedIn(MinecraftServer server, ServerPlayer joined) {
        if (!ENTRIES.isEmpty()) {
            activateAll(server);
        }
        sendActiveInfoToPlayer(joined);
    }

    public static synchronized void onRealPlayerLoggedOut(MinecraftServer server, ServerPlayer leaving) {
        if (!keepOffline && countRealPlayersExcluding(server, leaving) == 0) {
            if (!ACTIVE.isEmpty()) {
                LOGGER.info("Last real player logged out with keepOffline=false; pausing {} bot(s).", ACTIVE.size());
                deactivateAll(server);
            }
        }
    }

    public static synchronized boolean isKeepOffline() {
        return keepOffline;
    }

    public static synchronized void setKeepOffline(MinecraftServer server, boolean enabled) {
        keepOffline = enabled;
        save();
        if (enabled) {
            activateAll(server);
        } else if (countRealPlayersExcluding(server, null) == 0) {
            deactivateAll(server);
        }
    }

    public static synchronized SpawnOutcome spawnOrMove(
            MinecraftServer server,
            String name,
            ServerLevel level,
            double x,
            double y,
            double z,
            float yaw,
            float pitch) {
        if (!isValidName(name)) {
            return SpawnOutcome.INVALID_NAME;
        }
        String key = keyOf(name);
        boolean existed = ENTRIES.containsKey(key);
        if (!existed && ENTRIES.size() >= MAX_BOTS) {
            return SpawnOutcome.LIMIT_REACHED;
        }

        BotEntry entry = new BotEntry();
        entry.name = existed ? ENTRIES.get(key).name : name;
        entry.dimension = level.m_46472_().m_135782_().toString();
        entry.x = x;
        entry.y = y;
        entry.z = z;
        entry.yaw = yaw;
        entry.pitch = pitch;
        ENTRIES.put(key, entry);
        save();

        if (!keepOffline && countRealPlayersExcluding(server, null) == 0) {
            deactivateOne(server, key);
            return SpawnOutcome.SAVED_PAUSED;
        }

        activateOne(server, entry);
        return existed ? SpawnOutcome.MOVED : SpawnOutcome.SPAWNED;
    }

    public static synchronized boolean moveExisting(
            MinecraftServer server,
            String name,
            ServerLevel level,
            double x,
            double y,
            double z,
            float yaw,
            float pitch) {
        String key = keyOf(name);
        BotEntry existing = ENTRIES.get(key);
        if (existing == null) {
            return false;
        }
        existing.dimension = level.m_46472_().m_135782_().toString();
        existing.x = x;
        existing.y = y;
        existing.z = z;
        existing.yaw = yaw;
        existing.pitch = pitch;
        save();

        if (keepOffline || countRealPlayersExcluding(server, null) > 0) {
            activateOne(server, existing);
        } else {
            deactivateOne(server, key);
        }
        return true;
    }

    public static synchronized boolean removeBot(MinecraftServer server, String name) {
        if (name == null) {
            return false;
        }
        String key = keyOf(name);
        BotEntry removed = ENTRIES.remove(key);
        deactivateOne(server, key);
        if (removed != null) {
            save();
            return true;
        }
        return false;
    }

    public static synchronized int clearAll(MinecraftServer server) {
        int count = ENTRIES.size();
        ENTRIES.clear();
        deactivateAll(server);
        save();
        return count;
    }

    public static synchronized List<BotStatus> listStatuses() {
        List<BotStatus> out = new ArrayList<>(ENTRIES.size());
        for (Map.Entry<String, BotEntry> e : ENTRIES.entrySet()) {
            out.add(new BotStatus(e.getValue(), ACTIVE.containsKey(e.getKey())));
        }
        return out;
    }

    public static synchronized boolean hasBot(String name) {
        return name != null && ENTRIES.containsKey(keyOf(name));
    }

    public static boolean isChunkNearAnyActiveBot(DistanceManager dm, long chunkPos) {
        LongSet chunks = botSpawnChunks.get(dm);
        return chunks != null && chunks.contains(chunkPos);
    }

    public static LongSet getActiveBotSpawnChunks(DistanceManager dm) {
        return botSpawnChunks.get(dm);
    }

    public static LongSet buildSpawnChunkSet(Iterable<ChunkPos> botCenters) {
        LongOpenHashSet chunks = new LongOpenHashSet(289);
        for (ChunkPos center : botCenters) {
            if (center == null) {
                continue;
            }
            for (int dx = -NATURAL_SPAWN_CHUNK_RADIUS; dx <= NATURAL_SPAWN_CHUNK_RADIUS; dx++) {
                for (int dz = -NATURAL_SPAWN_CHUNK_RADIUS; dz <= NATURAL_SPAWN_CHUNK_RADIUS; dz++) {
                    chunks.add(ChunkPos.m_45589_(center.f_45578_ + dx, center.f_45579_ + dz));
                }
            }
        }
        return chunks;
    }

    private static void rebuildBotSpawnChunks() {
        if (ACTIVE.isEmpty()) {
            botSpawnChunks = Collections.emptyMap();
            return;
        }
        Map<DistanceManager, List<ChunkPos>> byDm = new IdentityHashMap<>();
        for (ActiveBot ab : ACTIVE.values()) {
            DistanceManager dm = ab.level.m_7726_().f_8325_.m_143145_();
            byDm.computeIfAbsent(dm, k -> new ArrayList<>()).add(ab.chunkPos);
        }
        Map<DistanceManager, LongSet> next = new IdentityHashMap<>(byDm.size());
        for (Map.Entry<DistanceManager, List<ChunkPos>> entry : byDm.entrySet()) {
            next.put(entry.getKey(), buildSpawnChunkSet(entry.getValue()));
        }
        botSpawnChunks = next;
    }

    private static void activateAll(MinecraftServer server) {
        for (BotEntry entry : ENTRIES.values()) {
            if (!ACTIVE.containsKey(keyOf(entry.name))) {
                activateOne(server, entry);
            }
        }
    }

    private static void deactivateAll(MinecraftServer server) {
        for (String key : new ArrayList<>(ACTIVE.keySet())) {
            deactivateOne(server, key);
        }
    }

    private static void activateOne(MinecraftServer server, BotEntry entry) {
        String key = keyOf(entry.name);
        deactivateOne(server, key);

        ServerLevel level = findLevel(server, entry.dimension);
        if (level == null) {
            LOGGER.warn("Cannot activate bot {} in missing dimension {}", entry.name, entry.dimension);
            return;
        }

        BlockPos blockPos = BlockPos.m_274561_(entry.x, entry.y, entry.z);
        ChunkPos chunkPos = new ChunkPos(blockPos);
        level.m_7726_().m_8387_(BOT_TICKET, chunkPos, BOT_TICKET_LEVEL, chunkPos);
        // Ensure the target chunk is synchronously available before placing the bot entity.
        level.m_46745_(blockPos);

        CabinBotPlayer bot = new CabinBotPlayer(level, entry.name);
        bot.m_7678_(entry.x, entry.y, entry.z, entry.yaw, entry.pitch);
        bot.m_5616_(entry.yaw);
        bot.m_5618_(entry.yaw);

        broadcastToRealPlayers(server, buildAddInfoPacket(bot));
        level.m_8834_(bot);
        ACTIVE.put(key, new ActiveBot(bot, level, chunkPos));
        rebuildBotSpawnChunks();
        LOGGER.info("Activated bot {} at {} ({}, {}, {}) chunk ({}, {})",
            entry.name, entry.dimension, entry.x, entry.y, entry.z, chunkPos.f_45578_, chunkPos.f_45579_);
    }

    private static void deactivateOne(MinecraftServer server, String key) {
        ActiveBot active = ACTIVE.remove(key);
        if (active == null) {
            return;
        }
        rebuildBotSpawnChunks();
        try {
            active.level.m_143261_(active.player, Entity.RemovalReason.DISCARDED);
        } catch (Exception e) {
            LOGGER.warn("Error discarding bot entity {}", active.player.getBotName(), e);
        }
        try {
            active.level.m_7726_().m_8438_(BOT_TICKET, active.chunkPos, BOT_TICKET_LEVEL, active.chunkPos);
        } catch (Exception e) {
            LOGGER.warn("Error releasing chunk ticket for bot {}", active.player.getBotName(), e);
        }
        broadcastToRealPlayers(server, new ClientboundPlayerInfoRemovePacket(List.of(active.player.m_20148_())));
    }

    private static void sendActiveInfoToPlayer(ServerPlayer realPlayer) {
        if (ACTIVE.isEmpty() || realPlayer == null || realPlayer.f_8906_ == null) {
            return;
        }
        List<ServerPlayer> bots = new ArrayList<>(ACTIVE.size());
        for (ActiveBot ab : ACTIVE.values()) {
            bots.add(ab.player);
        }
        realPlayer.f_8906_.m_9829_(buildAddInfoPacket(bots));
    }

    private static ClientboundPlayerInfoUpdatePacket buildAddInfoPacket(ServerPlayer bot) {
        return buildAddInfoPacket(List.of(bot));
    }

    private static ClientboundPlayerInfoUpdatePacket buildAddInfoPacket(List<ServerPlayer> bots) {
        EnumSet<Action> actions = EnumSet.of(
            Action.ADD_PLAYER,
            Action.UPDATE_GAME_MODE,
            Action.UPDATE_LISTED,
            Action.UPDATE_DISPLAY_NAME
        );
        return new ClientboundPlayerInfoUpdatePacket(actions, bots);
    }

    private static void broadcastToRealPlayers(MinecraftServer server, Packet<?> packet) {
        if (server == null || server.m_6846_() == null) {
            return;
        }
        for (ServerPlayer sp : server.m_6846_().m_11314_()) {
            if (!(sp instanceof FakePlayer) && sp.f_8906_ != null) {
                sp.f_8906_.m_9829_(packet);
            }
        }
    }

    private static int countRealPlayersExcluding(MinecraftServer server, ServerPlayer excluded) {
        int count = 0;
        for (ServerPlayer sp : server.m_6846_().m_11314_()) {
            if (sp != excluded && !(sp instanceof FakePlayer)) {
                count++;
            }
        }
        return count;
    }

    private static ServerLevel findLevel(MinecraftServer server, String dimId) {
        ResourceLocation target = ResourceLocation.m_135820_(dimId);
        if (target == null) {
            return null;
        }
        for (ServerLevel lvl : server.m_129785_()) {
            if (lvl.m_46472_().m_135782_().equals(target)) {
                return lvl;
            }
        }
        return null;
    }

    private static void save() {
        if (storagePath == null) {
            return;
        }
        BotStore store = new BotStore();
        store.keepOffline = keepOffline;
        store.bots = new ArrayList<>(ENTRIES.values());
        try {
            Files.createDirectories(storagePath.getParent());
            Path tmp = storagePath.resolveSibling(storagePath.getFileName() + ".tmp");
            Files.writeString(tmp, GSON.toJson(store), StandardCharsets.UTF_8);
            try {
                Files.move(tmp, storagePath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(tmp, storagePath, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            LOGGER.error("Failed to save cabin_bots.json to {}", storagePath, e);
        }
    }
}
