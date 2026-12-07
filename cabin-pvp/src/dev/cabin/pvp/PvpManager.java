package dev.cabin.pvp;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.util.FakePlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PvpManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("cabin_pvp");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type STRING_LIST_TYPE = new TypeToken<List<String>>() {}.getType();
    private static final long HINT_COOLDOWN_MS = 2000L;

    private static final Set<UUID> ENABLED_PLAYERS = ConcurrentHashMap.newKeySet();
    private static final ConcurrentHashMap<UUID, Long> LAST_HINT_MS = new ConcurrentHashMap<>();
    private static volatile Path storagePath;

    private PvpManager() {
    }

    public static synchronized void load(MinecraftServer server) {
        ENABLED_PLAYERS.clear();
        LAST_HINT_MS.clear();
        Path dataDir = server.m_129843_(LevelResource.f_78182_).resolve("data");
        storagePath = dataDir.resolve("cabin_pvp_enabled.json");
        if (!Files.exists(storagePath)) {
            LOGGER.info("No existing cabin_pvp_enabled.json found; defaulting all players to PvP OFF.");
            return;
        }
        try {
            String raw = Files.readString(storagePath, StandardCharsets.UTF_8).trim();
            if (raw.isEmpty()) {
                return;
            }
            List<String> ids = GSON.fromJson(raw, STRING_LIST_TYPE);
            if (ids != null) {
                for (String s : ids) {
                    try {
                        ENABLED_PLAYERS.add(UUID.fromString(s));
                    } catch (IllegalArgumentException ignored) {
                        LOGGER.warn("Skipping invalid UUID in cabin_pvp_enabled.json: {}", s);
                    }
                }
            }
            LOGGER.info("Loaded {} PvP-enabled player(s) from {}", ENABLED_PLAYERS.size(), storagePath);
        } catch (Exception e) {
            LOGGER.error("Failed to read {}; defaulting to PvP OFF.", storagePath, e);
        }
    }

    private static synchronized void save() {
        Path path = storagePath;
        if (path == null) {
            return;
        }
        try {
            Files.createDirectories(path.getParent());
            List<String> serialized = new ArrayList<>(ENABLED_PLAYERS.size());
            for (UUID id : ENABLED_PLAYERS) {
                serialized.add(id.toString());
            }
            Collections.sort(serialized);
            Path tmp = path.resolveSibling("cabin_pvp_enabled.json.tmp");
            Files.writeString(tmp, GSON.toJson(serialized) + "\n", StandardCharsets.UTF_8);
            try {
                Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            LOGGER.error("Failed to save {}", path, e);
        }
    }

    public static boolean isEnabled(UUID uuid) {
        return ENABLED_PLAYERS.contains(uuid);
    }

    public static boolean setEnabled(UUID uuid, boolean enabled) {
        boolean changed = enabled ? ENABLED_PLAYERS.add(uuid) : ENABLED_PLAYERS.remove(uuid);
        if (changed) {
            save();
        }
        return enabled;
    }

    public static boolean toggle(UUID uuid) {
        boolean next = !isEnabled(uuid);
        return setEnabled(uuid, next);
    }

    public static int enabledCount() {
        return ENABLED_PLAYERS.size();
    }

    public static boolean canPvp(ServerPlayer a, ServerPlayer b) {
        if (a == null || b == null) {
            return false;
        }
        return isEnabled(a.m_20148_()) && isEnabled(b.m_20148_());
    }

    public static ServerPlayer resolveAttacker(DamageSource source) {
        if (source == null) {
            return null;
        }
        ServerPlayer fromEntity = unwrapPlayer(source.m_7639_());
        if (fromEntity != null) {
            return fromEntity;
        }
        return unwrapPlayer(source.m_7640_());
    }

    private static ServerPlayer unwrapPlayer(Entity entity) {
        if (entity instanceof ServerPlayer sp && !(sp instanceof FakePlayer)) {
            return sp;
        }
        if (entity instanceof Projectile proj) {
            Entity owner = proj.m_19749_();
            if (owner instanceof ServerPlayer sp && !(sp instanceof FakePlayer)) {
                return sp;
            }
        }
        if (entity instanceof OwnableEntity ownable) {
            Entity owner = ownable.m_269323_();
            if (owner instanceof ServerPlayer sp && !(sp instanceof FakePlayer)) {
                return sp;
            }
        }
        return null;
    }

    public static void notifyBlocked(ServerPlayer attacker, ServerPlayer victim) {
        long now = System.currentTimeMillis();
        Long prev = LAST_HINT_MS.get(attacker.m_20148_());
        if (prev != null && now - prev < HINT_COOLDOWN_MS) {
            return;
        }
        LAST_HINT_MS.put(attacker.m_20148_(), now);

        if (!isEnabled(attacker.m_20148_())) {
            attacker.m_5661_(
                Component.m_237113_("你尚未开启 PVP（输入 /pvp on 开启）").m_130940_(ChatFormatting.YELLOW),
                true
            );
        } else {
            attacker.m_5661_(
                Component.m_237113_("对方 (" + victim.m_6302_() + ") 未开启 PVP，无法对其造成伤害")
                    .m_130940_(ChatFormatting.RED),
                true
            );
        }
    }
}
