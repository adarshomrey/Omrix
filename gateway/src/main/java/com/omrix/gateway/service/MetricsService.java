package com.omrix.gateway.service;

import org.springframework.stereotype.Service;

import java.util.concurrent.atomic.AtomicLong;

@Service
public class MetricsService {

    // Approximate rate for Gemini flash-lite tier — demo/estimate purposes only
    private static final double COST_PER_1K_TOKENS_USD = 0.0002;

    private final AtomicLong totalRequests = new AtomicLong(0);
    private final AtomicLong cacheHits = new AtomicLong(0);
    private final AtomicLong cacheMisses = new AtomicLong(0);
    private final AtomicLong tokensOriginalTotal = new AtomicLong(0);
    private final AtomicLong tokensCompressedTotal = new AtomicLong(0);
    private final AtomicLong cacheHitTokensSaved = new AtomicLong(0);

    public void recordCacheHit(long tokensOriginal, long tokensCompressed) {
        totalRequests.incrementAndGet();
        cacheHits.incrementAndGet();
        tokensOriginalTotal.addAndGet(tokensOriginal);
        tokensCompressedTotal.addAndGet(tokensCompressed);
        cacheHitTokensSaved.addAndGet(tokensCompressed);
    }

    public void recordCacheMiss(long tokensOriginal, long tokensCompressed) {
        totalRequests.incrementAndGet();
        cacheMisses.incrementAndGet();
        tokensOriginalTotal.addAndGet(tokensOriginal);
        tokensCompressedTotal.addAndGet(tokensCompressed);
    }

    public MetricsSnapshot snapshot() {
        long total = totalRequests.get();
        long hits = cacheHits.get();
        long misses = cacheMisses.get();
        double hitRate = total == 0 ? 0.0 : (hits * 100.0 / total);

        long tokOrig = tokensOriginalTotal.get();
        long tokComp = tokensCompressedTotal.get();
        double compressionPct = tokOrig == 0 ? 0.0 : ((tokOrig - tokComp) * 100.0 / tokOrig);

        long compressionSaved = tokOrig - tokComp;
        long fullyAvoided = cacheHitTokensSaved.get();
        double costSaved = (compressionSaved + fullyAvoided) / 1000.0 * COST_PER_1K_TOKENS_USD;

                long tokensSaved = compressionSaved + fullyAvoided;
        return new MetricsSnapshot(total, hits, misses, hitRate, tokOrig, tokComp, compressionPct, costSaved, tokensSaved);
    }

       public record MetricsSnapshot(
            long totalRequests,
            long cacheHits,
            long cacheMisses,
            double cacheHitRatePercent,
            long tokensOriginalTotal,
            long tokensCompressedTotal,
            double compressionPercent,
            double estimatedCostSavedUsd,
            long tokensSavedTotal
    ) {}
}