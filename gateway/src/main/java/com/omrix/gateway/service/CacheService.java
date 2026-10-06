package com.omrix.gateway.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.omrix.gateway.model.CacheEntry;
import com.omrix.gateway.util.CosineSimilarity;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class CacheService {

    private static final String CACHE_KEY_PREFIX = "omrix:cache:";
    private static final String CACHE_KEYS_SET = "omrix:cache:keys";
    private static final String EXACT_KEY_PREFIX = "omrix:exact:";
    private static final String NORM_KEY_PREFIX = "omrix:norm:";
    private static final double SIMILARITY_THRESHOLD = 0.90;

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
        redisTemplate.opsForValue().set(EXACT_KEY_PREFIX + hash(prompt), response);
    }

    // ---------- Fast path 2: normalization cache ----------

    public Optional<String> findNormalized(String prompt) {
        String normalized = redisTemplate.opsForValue().get(NORM_KEY_PREFIX + hash(prompt));
        return Optional.ofNullable(normalized);
    }

    public void saveNormalized(String prompt, String normalized) {
        redisTemplate.opsForValue().set(NORM_KEY_PREFIX + hash(prompt), normalized);
    }

    // ---------- Semantic (vector) search ----------

    public Optional<CacheEntry> findSimilar(List<Double> vector) {
        Set<String> keys = redisTemplate.opsForSet().members(CACHE_KEYS_SET);
        if (keys == null) {
            return Optional.empty();
        }

        for (String key : keys) {
            String json = redisTemplate.opsForValue().get(key);
            if (json == null) {
                continue;
            }
            try {
                CacheEntry entry = objectMapper.readValue(json, CacheEntry.class);
                double similarity = CosineSimilarity.compute(vector, entry.getVector());
                if (similarity >= SIMILARITY_THRESHOLD) {
                    return Optional.of(entry);
                }
            } catch (Exception e) {
                // skip malformed/incompatible entries
            }
        }

        return Optional.empty();
    }

    public void save(CacheEntry entry) {
        try {
            String key = CACHE_KEY_PREFIX + UUID.randomUUID();
            String json = objectMapper.writeValueAsString(entry);
            redisTemplate.opsForValue().set(key, json);
            redisTemplate.opsForSet().add(CACHE_KEYS_SET, key);
        } catch (Exception e) {
            throw new RuntimeException("Failed to save cache entry", e);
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