package com.banksentryx.config;

import org.springframework.stereotype.Component;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.LongAdder;

/** Process-local observations. These are measurements since restart, not an SLA or benchmark claim. */
@Component
public class ApiPerformanceTracker {
    private static final int WINDOW_SIZE = 1000;
    private final LongAdder requests = new LongAdder();
    private final LongAdder serverErrors = new LongAdder();
    private final ConcurrentLinkedDeque<Long> recentLatencyMs = new ConcurrentLinkedDeque<>();
    private final long startedAtNanos = System.nanoTime();

    public void record(int status, long durationMs) {
        requests.increment();
        if (status >= 500) serverErrors.increment();
        recentLatencyMs.addLast(Math.max(0, durationMs));
        while (recentLatencyMs.size() > WINDOW_SIZE) recentLatencyMs.pollFirst();
    }

    public Snapshot snapshot() {
        ArrayList<Long> values = new ArrayList<>(recentLatencyMs);
        values.sort(Comparator.naturalOrder());
        long sampleCount = values.size();
        long p95 = percentile(values, 0.95);
        long p50 = percentile(values, 0.50);
        long count = requests.sum();
        double availability = count == 0 ? 0.0 : 100.0 * (count - serverErrors.sum()) / count;
        long uptimeSeconds = Math.max(1, (System.nanoTime() - startedAtNanos) / 1_000_000_000L);
        double requestsPerSecond = count / (double) uptimeSeconds;
        return new Snapshot(count, serverErrors.sum(), sampleCount, p50, p95,
                Math.round(availability * 100.0) / 100.0, uptimeSeconds,
                ManagementFactory.getRuntimeMXBean().getUptime() / 1000, requestsPerSecond);
    }

    private long percentile(ArrayList<Long> sorted, double quantile) {
        if (sorted.isEmpty()) return 0;
        int index = Math.min(sorted.size() - 1, Math.max(0, (int) Math.ceil(quantile * sorted.size()) - 1));
        return sorted.get(index);
    }

    public record Snapshot(long requestCount, long serverErrorCount, long rollingSampleCount,
                           long p50Ms, long p95Ms, double observedAvailabilityPercent,
                           long trackerUptimeSeconds, long processUptimeSeconds, double requestsPerSecond) {}
}
