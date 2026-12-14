package dev.cabin.netflush;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Ultra-lightweight per-dimension loaded-chunk and entity snapshot captured once on startup
 * and once per hour on Server thread, formatted and written asynchronously.
 */
public final class CabinWorldSnapshot {
    private static final Logger LOGGER = LoggerFactory.getLogger("cabin_net_flush");

    private static long ticks = 0L;
    private static boolean startupCaptured = false;
    private static long lastHourBucket = -1L;

    private CabinWorldSnapshot() {
    }

    public static void onServerTick(MinecraftServer server) {
        if (server == null) {
            return;
        }
        ticks++;
        if (ticks % 20L != 0L) {
            return;
        }
        long nowSec = System.currentTimeMillis() / 1000L;
        long bucket = nowSec / 3600L;
        if (!startupCaptured) {
            if (ticks >= 200L) {
                startupCaptured = true;
                lastHourBucket = bucket;
                captureAndWrite(server, "startup", false);
            }
            return;
        }
        if (bucket != lastHourBucket) {
            lastHourBucket = bucket;
            captureAndWrite(server, "hourly", false);
        }
    }

    public static void onServerStopping() {
        ModStatsWriter.awaitIdle();
    }

    public static void captureAndWrite(MinecraftServer server, String trigger, boolean sync) {
        try {
            int totalDimensions = 0;
            int totalLoadedChunks = 0;
            int totalForcedChunks = 0;
            int totalEntities = 0;
            int totalPlayers = 0;
            List<DimSnapshot> activeDims = new ArrayList<>();

            for (ServerLevel level : server.m_129785_()) {
                totalDimensions++;
                String dimId = level.m_46472_().m_135782_().toString();
                int loadedChunks = level.m_7726_().m_8482_();
                int forcedChunks = level.m_8902_().size();
                int players = level.m_6907_().size();

                int entities = 0;
                Map<String, Integer> typeCounts = new HashMap<>();
                for (Entity e : level.m_8583_()) {
                    entities++;
                    ResourceLocation key = EntityType.m_20613_(e.m_6095_());
                    String typeId = (key != null) ? key.toString() : "unknown";
                    typeCounts.merge(typeId, 1, Integer::sum);
                }

                totalLoadedChunks += loadedChunks;
                totalForcedChunks += forcedChunks;
                totalEntities += entities;
                totalPlayers += players;

                if (loadedChunks > 0 || entities > 0 || players > 0) {
                    List<Map.Entry<String, Integer>> sorted = new ArrayList<>(typeCounts.entrySet());
                    sorted.sort(
                        Comparator.<Map.Entry<String, Integer>>comparingInt(Map.Entry::getValue)
                            .reversed()
                            .thenComparing(Map.Entry::getKey)
                    );
                    Map<String, Integer> top = new LinkedHashMap<>();
                    int limit = Math.min(8, sorted.size());
                    for (int i = 0; i < limit; i++) {
                        Map.Entry<String, Integer> en = sorted.get(i);
                        top.put(en.getKey(), en.getValue());
                    }
                    activeDims.add(new DimSnapshot(dimId, loadedChunks, forcedChunks, players, entities, top));
                }
            }

            StringBuilder sb = new StringBuilder(512);
            sb.append("{\"ts_cst\":\"").append(ModStatsWriter.jsonEscape(ModStatsWriter.nowCstIso())).append('"');
            sb.append(",\"hour_cst\":").append(ModStatsWriter.nowHourCst());
            sb.append(",\"trigger\":\"").append(ModStatsWriter.jsonEscape(trigger)).append('"');
            sb.append(",\"total_dimensions\":").append(totalDimensions);
            sb.append(",\"total_loaded_chunks\":").append(totalLoadedChunks);
            sb.append(",\"total_forced_chunks\":").append(totalForcedChunks);
            sb.append(",\"total_entities\":").append(totalEntities);
            sb.append(",\"total_players\":").append(totalPlayers);
            sb.append(",\"dimensions\":{");
            for (int i = 0; i < activeDims.size(); i++) {
                DimSnapshot d = activeDims.get(i);
                if (i > 0) {
                    sb.append(',');
                }
                sb.append('"').append(ModStatsWriter.jsonEscape(d.dimId)).append("\":{");
                sb.append("\"loaded_chunks\":").append(d.loadedChunks);
                sb.append(",\"forced_chunks\":").append(d.forcedChunks);
                sb.append(",\"players\":").append(d.players);
                sb.append(",\"entities\":").append(d.entities);
                sb.append(",\"top_entities\":{");
                int j = 0;
                for (Map.Entry<String, Integer> en : d.topEntities.entrySet()) {
                    if (j++ > 0) {
                        sb.append(',');
                    }
                    sb.append('"').append(ModStatsWriter.jsonEscape(en.getKey())).append("\":").append(en.getValue());
                }
                sb.append("}}");
            }
            sb.append("}}");

            String json = sb.toString();
            if (sync) {
                ModStatsWriter.appendSync("world-hourly", json);
            } else {
                ModStatsWriter.appendAsync("world-hourly", json);
            }
        } catch (Throwable t) {
            LOGGER.warn("CabinWorldSnapshot capture failed: {}", t.toString());
        }
    }

    private record DimSnapshot(
        String dimId,
        int loadedChunks,
        int forcedChunks,
        int players,
        int entities,
        Map<String, Integer> topEntities
    ) {
    }
}
