package com.omrix.gateway.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.omrix.gateway.model.CacheEntry;
import com.omrix.gateway.util.CosineSimilarity;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class CacheService {

    private static final String CACHE_KEY_PREFIX = "omrix:cache:";
    // Sorted set: member = cache key, score = save time (purani entries pehle)
    private static final String CACHE_INDEX = "omrix:cache:index";
    private static final String EXACT_KEY_PREFIX = "omrix:exact:";
    private static final String NORM_KEY_PREFIX = "omrix:norm:";

    private static final double SIMILARITY_THRESHOLD = 0.90;
    private static final Duration TTL = Duration.ofHours(24);
    private static final int MAX_ENTRIES = 1000;

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public CacheService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = new ObjectMapper();
    }

    // ---------- Fast path 1: exact match (no Gemini calls) ----------

    public Optional<String> findExact(String prompt) {
        String response = redisTemplate.opsForValue().get(EXACT_KEY_PREFIX + hash(prompt));
        return Optional.ofNullable(response);
    }

    public void saveExact(String prompt, String response) {
        redisTemplate.opsForValue().set(EXACT_KEY_PREFIX + hash(prompt), response, TTL);
    }

    // ---------- Fast path 2: normalization cache ----------

    public Optional<String> findNormalized(String prompt) {
        String normalized = redisTemplate.opsForValue().get(NORM_KEY_PREFIX + hash(prompt));
        return Optional.ofNullable(normalized);
    }

    public void saveNormalized(String prompt, String normalized) {
        redisTemplate.opsForValue().set(NORM_KEY_PREFIX + hash(prompt), normalized, TTL);
    }

    // ---------- Semantic (vector) search ----------

    public Optional<CacheEntry> findSimilar(List<Double> vector) {
        Set<String> keys = redisTemplate.opsForZSet().range(CACHE_INDEX, 0, -1);
        if (keys == null || keys.isEmpty()) {
            return Optional.empty();
        }

        CacheEntry best = null;
        double bestSimilarity = -1;

        for (String key : keys) {
            String json = redisTemplate.opsForValue().get(key);
            if (json == null) {
                // TTL se expire ho chuki entry, index se bhi hatao
                redisTemplate.opsForZSet().remove(CACHE_INDEX, key);
                continue;
            }
            try {
                CacheEntry entry = objectMapper.readValue(json, CacheEntry.class);
                double similarity = CosineSimilarity.compute(vector, entry.getVector());
                if (similarity >= SIMILARITY_THRESHOLD && similarity > bestSimilarity) {
                    best = entry;
                    bestSimilarity = similarity;
                }
            } catch (Exception e) {
                // skip malformed/incompatible entries
            }
        }

        return Optional.ofNullable(best);
    }

       // Answer reuse ke liye: threshold (0.90) se kam, par related purani entry
    public Optional<CacheEntry> findRelated(List<Double> vector, double minSimilarity) {
        Set<String> keys = redisTemplate.opsForZSet().range(CACHE_INDEX, 0, -1);
        if (keys == null || keys.isEmpty()) {
            return Optional.empty();
        }

        CacheEntry best = null;
        double bestSimilarity = -1;

        for (String key : keys) {
            String json = redisTemplate.opsForValue().get(key);
            if (json == null) {
                continue;
            }
            try {
                CacheEntry entry = objectMapper.readValue(json, CacheEntry.class);
                double similarity = CosineSimilarity.compute(vector, entry.getVector());
                if (similarity >= minSimilarity && similarity > bestSimilarity) {
                    best = entry;
                    bestSimilarity = similarity;
                }
            } catch (Exception e) {
                // skip malformed entries
            }
        }

        return Optional.ofNullable(best);
    }
    public void save(CacheEntry entry) {
        try {
            String key = CACHE_KEY_PREFIX + UUID.randomUUID();
            String json = objectMapper.writeValueAsString(entry);
            redisTemplate.opsForValue().set(key, json, TTL);
            redisTemplate.opsForZSet().add(CACHE_INDEX, key, System.currentTimeMillis());
            evictIfNeeded();
        } catch (Exception e) {
            throw new RuntimeException("Failed to save cache entry", e);
        }
    }

    // ---------- Size limit ----------

    private void evictIfNeeded() {
        Long size = redisTemplate.opsForZSet().size(CACHE_INDEX);
        if (size == null || size <= MAX_ENTRIES) {
            return;
        }
        long excess = size - MAX_ENTRIES;
        Set<String> oldest = redisTemplate.opsForZSet().range(CACHE_INDEX, 0, excess - 1);
        if (oldest != null && !oldest.isEmpty()) {
            redisTemplate.delete(oldest);
            redisTemplate.opsForZSet().remove(CACHE_INDEX, oldest.toArray());
        }
    }

    // ---------- Helper ----------

    private String hash(String text) {
        try {
            String clean = text.trim().toLowerCase();
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(clean.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (Exception e) {
            throw new RuntimeException("Hashing failed", e);
        }
    }
}