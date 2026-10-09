package com.omrix.gateway.service;

import org.springframework.stereotype.Service;

import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.DoubleAdder;

@Service
public class MetricsService {

    // USD per 1 million tokens (gemini-3.5-flash-lite, paid tier)
    private static final double INPUT_PRICE_PER_M = 0.30;
    private static final double OUTPUT_PRICE_PER_M = 2.50;

    private final AtomicLong totalRequests = new AtomicLong(0);
    private final AtomicLong cacheHits = new AtomicLong(0);
    private final AtomicLong cacheMisses = new AtomicLong(0);
    private final AtomicLong reuseCount = new AtomicLong(0);
    private final AtomicLong tokensOriginalTotal = new AtomicLong(0);
    private final AtomicLong tokensCompressedTotal = new AtomicLong(0);
    private final AtomicLong cacheHitTokensSaved = new AtomicLong(0);
    private final AtomicLong cacheHitOutputTokensSaved = new AtomicLong(0);

    private final DoubleAdder costWithoutOmrix = new DoubleAdder();
    private final DoubleAdder costWithOmrix = new DoubleAdder();

    // ---- Purane methods (compat) ----
    public void recordCacheHit(long tokensOriginal, long tokensCompressed) {
        recordCacheHit(tokensOriginal, tokensCompressed, "cache", 0);
    }

    public void recordCacheMiss(long tokensOriginal, long tokensCompressed) {
        recordCacheMiss(tokensOriginal, tokensCompressed, "gemini", 0);
    }

    // ---- Cache hit: poora LLM call bacha ----
    public void recordCacheHit(long tokensOriginal, long tokensCompressed,
                               String model, long responseChars) {
        totalRequests.incrementAndGet();
        cacheHits.incrementAndGet();
        tokensOriginalTotal.addAndGet(tokensOriginal);
        tokensCompressedTotal.addAndGet(tokensCompressed);
        cacheHitTokensSaved.addAndGet(tokensCompressed);

        long outTokens = responseChars / 4;
        cacheHitOutputTokensSaved.addAndGet(outTokens);
        costWithoutOmrix.add(costOf(tokensOriginal, outTokens));
        // Omrix ke saath: cache hit = $0
    }

    // ---- Cache miss: normal LLM call ----
    public void recordCacheMiss(long tokensOriginal, long tokensCompressed,
                                String model, long responseChars) {
        totalRequests.incrementAndGet();
        cacheMisses.incrementAndGet();
        tokensOriginalTotal.addAndGet(tokensOriginal);
        tokensCompressedTotal.addAndGet(tokensCompressed);

        long outTokens = responseChars / 4;
        costWithoutOmrix.add(costOf(tokensOriginal, outTokens));
        costWithOmrix.add(costOf(tokensCompressed, outTokens));
    }

    // ---- Answer reuse: chhoti call, purane jawab se ----
    // Estimate: poora fresh jawab purane jawab jitna lamba hota.
    public void recordReuse(long tokensOriginal, long tokensCompressed,
                            long relatedAnswerChars, long reuseAnswerChars) {
        totalRequests.incrementAndGet();
        cacheMisses.incrementAndGet();
        reuseCount.incrementAndGet();
        tokensOriginalTotal.addAndGet(tokensOriginal);
        tokensCompressedTotal.addAndGet(tokensCompressed);

        long relatedTokens = relatedAnswerChars / 4;
        long reuseOutTokens = reuseAnswerChars / 4;
        // Bina Omrix: original prompt + poora fresh jawab
        costWithoutOmrix.add(costOf(tokensOriginal, relatedTokens));
        // Omrix ke saath: compressed prompt + purana jawab (input) + chhota jawab (output)
        costWithOmrix.add(costOf(tokensCompressed + relatedTokens, reuseOutTokens));
    }

    private double costOf(long inputTokens, long outputTokens) {
        return inputTokens * INPUT_PRICE_PER_M / 1_000_000.0
                + outputTokens * OUTPUT_PRICE_PER_M / 1_000_000.0;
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
        long outputAvoided = cacheHitOutputTokensSaved.get();
        long tokensSaved = compressionSaved + fullyAvoided + outputAvoided;

        double without = costWithoutOmrix.sum();
        double with = costWithOmrix.sum();
        double saved = without - with;
        double projectedPer1000 = total == 0 ? 0.0 : (saved / total * 1000.0);
        boolean pricesConfigured = INPUT_PRICE_PER_M > 0 || OUTPUT_PRICE_PER_M > 0;

        return new MetricsSnapshot(total, hits, misses, hitRate, tokOrig, tokComp,
                compressionPct, saved, tokensSaved, without, with,
                projectedPer1000, pricesConfigured, reuseCount.get());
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
            long tokensSavedTotal,
            double costWithoutOmrixUsd,
            double costWithOmrixUsd,
            double projectedSavingsPer1000Usd,
            boolean pricesConfigured,
            long reuseCount
    ) {}
}