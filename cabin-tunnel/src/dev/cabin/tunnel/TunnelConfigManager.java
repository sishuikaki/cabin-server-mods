package dev.cabin.tunnel;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class TunnelConfigManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("cabin_tunnel");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type CONFIG_MAP_TYPE = new TypeToken<Map<String, PlayerConfig>>() {}.getType();

    public static final int MAX_DIMENSION = 5;
    public static final int MAX_DEPTH = 20;

    private static final ConcurrentHashMap<UUID, PlayerConfig> CONFIGS = new ConcurrentHashMap<>();
    private static volatile Path storagePath;

    public static final class PlayerConfig {
        public boolean enabled = true;
        public String mode = "auto";
        public String trigger = "shift";
        public int width = 3;
        public int height = 3;
        public int depth = 3;

        public PlayerConfig copy() {
            PlayerConfig c = new PlayerConfig();
            c.enabled = this.enabled;
            c.mode = this.mode;
            c.trigger = this.trigger;
            c.width = this.width;
            c.height = this.height;
            c.depth = this.depth;
            return c;
        }

        public void sanitize() {
            if (!"auto".equals(mode) && !"straight".equals(mode) && !"down".equals(mode) && !"up".equals(mode)) {
                mode = "auto";
            }
            if (!"shift".equals(trigger) && !"noshift".equals(trigger) && !"always".equals(trigger)) {
                trigger = "shift";
            }
            width = Math.max(1, Math.min(MAX_DIMENSION, width));
            height = Math.max(1, Math.min(MAX_DIMENSION, height));
            depth = Math.max(1, Math.min(MAX_DEPTH, depth));
        }

        public String modeLabel() {
            return switch (mode) {
                case "straight" -> "直隧道/竖井 (straight)";
                case "down" -> "向下斜梯 (down)";
                case "up" -> "向上斜梯 (up)";
                default -> "视角自动 (auto)";
            };
        }

        public String triggerLabel() {
            return switch (trigger) {
                case "noshift" -> "不按Shift触发 (noshift)";
                case "always" -> "始终触发 (always)";
                default -> "按住Shift触发 (shift)";
            };
        }
    }

    private TunnelConfigManager() {
    }

    public static synchronized void load(MinecraftServer server) {
        CONFIGS.clear();
        Path dataDir = server.m_129843_(LevelResource.f_78182_).resolve("data");
        storagePath = dataDir.resolve("cabin_tunnel_config.json");
        if (!Files.exists(storagePath)) {
            LOGGER.info("No existing cabin_tunnel_config.json found; using defaults (enabled=true, shift, auto 3x3x3).");
            return;
        }
        try {
            String raw = Files.readString(storagePath, StandardCharsets.UTF_8).trim();
            if (raw.isEmpty()) {
                return;
            }
            Map<String, PlayerConfig> loaded = GSON.fromJson(raw, CONFIG_MAP_TYPE);
            if (loaded != null) {
                for (Map.Entry<String, PlayerConfig> entry : loaded.entrySet()) {
                    try {
                        UUID id = UUID.fromString(entry.getKey());
                        PlayerConfig cfg = entry.getValue() != null ? entry.getValue() : new PlayerConfig();
                        cfg.sanitize();
                        CONFIGS.put(id, cfg);
                    } catch (IllegalArgumentException ignored) {
                        LOGGER.warn("Skipping invalid UUID in cabin_tunnel_config.json: {}", entry.getKey());
                    }
                }
            }
            LOGGER.info("Loaded tunnel config for {} player(s) from {}", CONFIGS.size(), storagePath);
        } catch (Exception e) {
            LOGGER.error("Failed to read {}; using defaults.", storagePath, e);
        }
    }

    public static PlayerConfig get(UUID uuid) {
        PlayerConfig cfg = CONFIGS.get(uuid);
        if (cfg == null) {
            return new PlayerConfig();
        }
        PlayerConfig copy = cfg.copy();
        copy.sanitize();
        return copy;
    }

    public static synchronized PlayerConfig update(UUID uuid, Consumer<PlayerConfig> mutator) {
        PlayerConfig cfg = CONFIGS.computeIfAbsent(uuid, k -> new PlayerConfig()).copy();
        mutator.accept(cfg);
        cfg.sanitize();
        CONFIGS.put(uuid, cfg);
        save();
        return cfg.copy();
    }

    public static synchronized PlayerConfig reset(UUID uuid) {
        PlayerConfig cfg = new PlayerConfig();
        CONFIGS.put(uuid, cfg);
        save();
        return cfg.copy();
    }

    private static synchronized void save() {
        Path path = storagePath;
        if (path == null) {
            return;
        }
        try {
            Files.createDirectories(path.getParent());
            Map<String, PlayerConfig> out = new LinkedHashMap<>();
            for (Map.Entry<UUID, PlayerConfig> e : CONFIGS.entrySet()) {
                out.put(e.getKey().toString(), e.getValue());
            }
            String json = GSON.toJson(out);
            Path tmp = path.resolveSibling(path.getFileName().toString() + ".tmp");
            Files.writeString(tmp, json, StandardCharsets.UTF_8);
            try {
                Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            LOGGER.error("Failed to save {}", path, e);
        }
    }
}
