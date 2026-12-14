package dev.cabin.netflush;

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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * Asynchronous single-thread JSONL writer for /data/mod-stats (zero impact on Server thread).
 */
public final class ModStatsWriter {
    public static final ZoneOffset CST_ZONE = ZoneOffset.ofHours(8);
    private static final Logger LOGGER = LoggerFactory.getLogger("cabin_net_flush");
    private static final DateTimeFormatter ISO_SEC = DateTimeFormatter.ISO_OFFSET_DATE_TIME;
    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "cabin-mod-stats-writer");
        t.setDaemon(true);
        return t;
    });

    private static final Object SYNC_FALLBACK_LOCK = new Object();

    private ModStatsWriter() {
    }

    public static String nowCstIso() {
        return ZonedDateTime.now(CST_ZONE).withNano(0).format(ISO_SEC);
    }

    public static int nowHourCst() {
        return ZonedDateTime.now(CST_ZONE).getHour();
    }

    public static String gamingDayNow() {
        return ZonedDateTime.now(CST_ZONE).minusHours(4).toLocalDate().format(DAY_FMT);
    }

    public static String gamingDayForEpochMs(long epochMs) {
        return Instant.ofEpochMilli(epochMs).atZone(CST_ZONE).minusHours(4).toLocalDate().format(DAY_FMT);
    }

    private static Path resolveFile(String prefix, long epochMs) {
        String dir = System.getProperty("cabin.modStatsDir", "/data/mod-stats");
        String day = gamingDayForEpochMs(epochMs);
        return Path.of(dir, prefix + "-" + day + ".jsonl");
    }

    private static void writeLineNow(String prefix, long epochMs, String jsonLine) {
        synchronized (SYNC_FALLBACK_LOCK) {
            try {
                Path target = resolveFile(prefix, epochMs);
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
                LOGGER.warn("Failed writing mod-stats {}: {}", prefix, t.toString());
            }
        }
    }

    public static void appendAsync(String prefix, String jsonLine) {
        long nowMs = System.currentTimeMillis();
        try {
            WRITER.execute(() -> writeLineNow(prefix, nowMs, jsonLine));
        } catch (Throwable t) {
            LOGGER.warn("Failed queuing mod-stats {}: {}", prefix, t.toString());
        }
    }

    public static void appendSync(String prefix, String jsonLine) {
        long nowMs = System.currentTimeMillis();
        try {
            Future<?> f = WRITER.submit(() -> writeLineNow(prefix, nowMs, jsonLine));
            f.get(2, TimeUnit.SECONDS);
        } catch (Throwable t) {
            writeLineNow(prefix, nowMs, jsonLine);
        }
    }

    public static void awaitIdle() {
        try {
            WRITER.submit(() -> { }).get(2, TimeUnit.SECONDS);
        } catch (Throwable ignored) {
        }
    }

    public static String jsonEscape(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }
}
