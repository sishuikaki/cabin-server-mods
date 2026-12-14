package dev.cabin.trialsnetfix;

import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * Single-threaded Server-thread counters + async daemon JSONL writer for Trials updateBlock suppression.
 * Writes zero bytes while no TrialSpawner/TrialVault block entities are ticking.
 */
public final class TrialsNetfixStats {
    private static final Logger LOGGER = LoggerFactory.getLogger("cabin_trials_netfix");
    private static final ZoneOffset CST_ZONE = ZoneOffset.ofHours(8);
    private static final DateTimeFormatter ISO_SEC = DateTimeFormatter.ISO_OFFSET_DATE_TIME;
    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final long WINDOW_MS = Long.getLong("cabin.modStatsWindowMs", 300_000L);

    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "cabin-trials-stats-writer");
        t.setDaemon(true);
        return t;
    });
    private static final Object SYNC_LOCK = new Object();

    // Mutated and read strictly on Server thread:
    private static long spawnerPassed = 0L;
    private static long spawnerSuppressed = 0L;
    private static long vaultPassed = 0L;
    private static long vaultSuppressed = 0L;
    private static long tickCounter = 0L;
    private static long lastFlushMs = System.currentTimeMillis();

    private TrialsNetfixStats() {
    }

    public static void recordSpawner(boolean passed) {
        if (passed) {
            spawnerPassed++;
        } else {
            spawnerSuppressed++;
        }
    }

    public static void recordVault(boolean passed) {
        if (passed) {
            vaultPassed++;
        } else {
            vaultSuppressed++;
        }
    }

    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event == null || event.phase != TickEvent.Phase.END) {
            return;
        }
        tickCounter++;
        if (tickCounter % 20L != 0L) {
            return;
        }
        if (System.currentTimeMillis() - lastFlushMs >= WINDOW_MS) {
            flushWindow(false);
        }
    }

    public static void onServerStopping(ServerStoppingEvent event) {
        flushWindow(true);
    }

    public static void resetForTests() {
        spawnerPassed = 0L;
        spawnerSuppressed = 0L;
        vaultPassed = 0L;
        vaultSuppressed = 0L;
        tickCounter = 0L;
        lastFlushMs = System.currentTimeMillis();
    }

    public static boolean flushWindow(boolean sync) {
        long now = System.currentTimeMillis();
        long prev = lastFlushMs;
        lastFlushMs = now;
        long windowSec = Math.max(1L, Math.round((now - prev) / 1000.0));

        long sp = spawnerPassed;
        long ss = spawnerSuppressed;
        long vp = vaultPassed;
        long vs = vaultSuppressed;
        spawnerPassed = 0L;
        spawnerSuppressed = 0L;
        vaultPassed = 0L;
        vaultSuppressed = 0L;

        long totalCalls = sp + ss + vp + vs;
        if (totalCalls == 0L) {
            return false;
        }

        long totalSuppressed = ss + vs;
        double suppressRatePct = (100.0 * totalSuppressed) / (double) totalCalls;
        String tsCst = ZonedDateTime.now(CST_ZONE).withNano(0).format(ISO_SEC);
        String json = String.format(
            Locale.ROOT,
            "{\"ts_cst\":\"%s\",\"window_sec\":%d,\"spawner_passed\":%d,\"spawner_suppressed\":%d,"
                + "\"vault_passed\":%d,\"vault_suppressed\":%d,\"total_calls\":%d,\"total_suppressed\":%d,"
                + "\"suppress_rate_pct\":%.2f}",
            tsCst,
            windowSec,
            sp,
            ss,
            vp,
            vs,
            totalCalls,
            totalSuppressed,
            suppressRatePct
        );

        if (sync) {
            appendSync(now, json);
        } else {
            appendAsync(now, json);
        }
        return true;
    }

    private static void writeLineNow(long epochMs, String jsonLine) {
        synchronized (SYNC_LOCK) {
            try {
                String dir = System.getProperty("cabin.modStatsDir", "/data/mod-stats");
                String day = Instant.ofEpochMilli(epochMs).atZone(CST_ZONE).minusHours(4).toLocalDate().format(DAY_FMT);
                Path target = Path.of(dir, "trials-netfix-" + day + ".jsonl");
                Path parent = target.getParent();
                if (parent != null) {
                    Files.createDirectories(parent);
                }
                Files.writeString(
                    target,
                    jsonLine + "\n",
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
                );
            } catch (Throwable t) {
                LOGGER.warn("Failed writing trials-netfix stats: {}", t.toString());
            }
        }
    }

    private static void appendAsync(long epochMs, String jsonLine) {
        try {
            WRITER.execute(() -> writeLineNow(epochMs, jsonLine));
        } catch (Throwable t) {
            LOGGER.warn("Failed queuing trials-netfix stats: {}", t.toString());
        }
    }

    private static void appendSync(long epochMs, String jsonLine) {
        try {
            Future<?> f = WRITER.submit(() -> writeLineNow(epochMs, jsonLine));
            f.get(2, TimeUnit.SECONDS);
        } catch (Throwable t) {
            writeLineNow(epochMs, jsonLine);
        }
    }
}
