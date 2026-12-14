package dev.cabin.netflush;

import java.util.Locale;
import java.util.concurrent.atomic.LongAdder;

/**
 * Lock-free 5-minute window counters for PLAY traffic flush consolidation.
 * Writes zero bytes while the server has no PLAY outbound activity.
 */
public final class CabinNetFlushStats {
    public static final int REASON_LIMIT = 0;
    public static final int REASON_TICK_END = 1;
    public static final int REASON_READ_COMPLETE = 2;
    public static final int REASON_SCHEDULED = 3;
    public static final int REASON_OTHER = 4;

    private static final long WINDOW_MS = Long.getLong("cabin.modStatsWindowMs", 300_000L);

    private static final LongAdder PLAY_WRITES = new LongAdder();
    private static final LongAdder FLUSH_REQUESTS = new LongAdder();
    private static final LongAdder FLUSH_COALESCED = new LongAdder();
    private static final LongAdder ACTUAL_FLUSHES = new LongAdder();
    private static final LongAdder FLUSHED_WRITES = new LongAdder();
    private static final LongAdder FLUSHED_BYTES = new LongAdder();
    private static final LongAdder FLUSH_BY_LIMIT = new LongAdder();
    private static final LongAdder FLUSH_BY_TICK_END = new LongAdder();
    private static final LongAdder FLUSH_BY_READ_COMPLETE = new LongAdder();
    private static final LongAdder FLUSH_BY_SCHEDULED = new LongAdder();
    private static final LongAdder FLUSH_BY_OTHER = new LongAdder();

    private static long tickCounter = 0L;
    private static long lastFlushMs = System.currentTimeMillis();

    private CabinNetFlushStats() {
    }

    public static void recordPlayWrite() {
        PLAY_WRITES.increment();
    }

    public static void recordFlushRequest() {
        FLUSH_REQUESTS.increment();
    }

    public static void recordFlushCoalesced() {
        FLUSH_COALESCED.increment();
    }

    public static void recordActualFlush(int writes, int bytes, int reason) {
        ACTUAL_FLUSHES.increment();
        FLUSHED_WRITES.add(writes);
        FLUSHED_BYTES.add(bytes);
        switch (reason) {
            case REASON_LIMIT -> FLUSH_BY_LIMIT.increment();
            case REASON_TICK_END -> FLUSH_BY_TICK_END.increment();
            case REASON_READ_COMPLETE -> FLUSH_BY_READ_COMPLETE.increment();
            case REASON_SCHEDULED -> FLUSH_BY_SCHEDULED.increment();
            default -> FLUSH_BY_OTHER.increment();
        }
    }

    public static void onServerTick() {
        tickCounter++;
        if (tickCounter % 20L != 0L) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastFlushMs >= WINDOW_MS) {
            flushWindow(false);
        }
    }

    public static void onServerStopping() {
        flushWindow(true);
    }

    public static void resetForTests() {
        PLAY_WRITES.reset();
        FLUSH_REQUESTS.reset();
        FLUSH_COALESCED.reset();
        ACTUAL_FLUSHES.reset();
        FLUSHED_WRITES.reset();
        FLUSHED_BYTES.reset();
        FLUSH_BY_LIMIT.reset();
        FLUSH_BY_TICK_END.reset();
        FLUSH_BY_READ_COMPLETE.reset();
        FLUSH_BY_SCHEDULED.reset();
        FLUSH_BY_OTHER.reset();
        tickCounter = 0L;
        lastFlushMs = System.currentTimeMillis();
    }

    public static Snapshot snapshotWithoutResetForTests() {
        return new Snapshot(
            PLAY_WRITES.sum(),
            FLUSH_REQUESTS.sum(),
            FLUSH_COALESCED.sum(),
            ACTUAL_FLUSHES.sum(),
            FLUSHED_WRITES.sum(),
            FLUSHED_BYTES.sum(),
            FLUSH_BY_LIMIT.sum(),
            FLUSH_BY_TICK_END.sum(),
            FLUSH_BY_READ_COMPLETE.sum(),
            FLUSH_BY_SCHEDULED.sum(),
            FLUSH_BY_OTHER.sum()
        );
    }

    public static boolean flushWindow(boolean sync) {
        long now = System.currentTimeMillis();
        long prev = lastFlushMs;
        lastFlushMs = now;
        long windowSec = Math.max(1L, Math.round((now - prev) / 1000.0));

        long playWrites = PLAY_WRITES.sumThenReset();
        long flushRequests = FLUSH_REQUESTS.sumThenReset();
        long flushCoalesced = FLUSH_COALESCED.sumThenReset();
        long actualFlushes = ACTUAL_FLUSHES.sumThenReset();
        long flushedWrites = FLUSHED_WRITES.sumThenReset();
        long flushedBytes = FLUSHED_BYTES.sumThenReset();
        long byLimit = FLUSH_BY_LIMIT.sumThenReset();
        long byTickEnd = FLUSH_BY_TICK_END.sumThenReset();
        long byReadComplete = FLUSH_BY_READ_COMPLETE.sumThenReset();
        long byScheduled = FLUSH_BY_SCHEDULED.sumThenReset();
        long byOther = FLUSH_BY_OTHER.sumThenReset();

        if (playWrites == 0L && flushRequests == 0L && actualFlushes == 0L && flushedWrites == 0L) {
            return false;
        }

        double coalesceRatio = flushRequests > 0L ? (double) flushCoalesced / (double) flushRequests : 0.0;
        double avgWritesPerFlush = actualFlushes > 0L ? (double) flushedWrites / (double) actualFlushes : 0.0;
        double avgBytesPerFlush = actualFlushes > 0L ? (double) flushedBytes / (double) actualFlushes : 0.0;

        String json = String.format(
            Locale.ROOT,
            "{\"ts_cst\":\"%s\",\"window_sec\":%d,\"play_writes\":%d,\"flush_requests\":%d,\"flush_coalesced\":%d,"
                + "\"actual_flushes\":%d,\"flushed_writes\":%d,\"flushed_bytes\":%d,"
                + "\"coalesce_ratio\":%.3f,\"avg_writes_per_flush\":%.2f,\"avg_bytes_per_flush\":%.1f,"
                + "\"reasons\":{\"limit\":%d,\"tick_end\":%d,\"read_complete\":%d,\"scheduled\":%d,\"other\":%d}}",
            ModStatsWriter.jsonEscape(ModStatsWriter.nowCstIso()),
            windowSec,
            playWrites,
            flushRequests,
            flushCoalesced,
            actualFlushes,
            flushedWrites,
            flushedBytes,
            coalesceRatio,
            avgWritesPerFlush,
            avgBytesPerFlush,
            byLimit,
            byTickEnd,
            byReadComplete,
            byScheduled,
            byOther
        );

        if (sync) {
            ModStatsWriter.appendSync("net-flush", json);
        } else {
            ModStatsWriter.appendAsync("net-flush", json);
        }
        return true;
    }

    public record Snapshot(
        long playWrites,
        long flushRequests,
        long flushCoalesced,
        long actualFlushes,
        long flushedWrites,
        long flushedBytes,
        long byLimit,
        long byTickEnd,
        long byReadComplete,
        long byScheduled,
        long byOther
    ) {
    }
}
