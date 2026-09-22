package com.omrix.gateway.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.omrix.gateway.model.CacheEntry;
import com.omrix.gateway.util.CosineSimilarity;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class CacheService {

    private static final String CACHE_KEY_PREFIX = "omrix:cache:";
    private static final String CACHE_KEYS_SET = "omrix:cache:keys";
    private static final double SIMILARITY_THRESHOLD = 0.95;

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public CacheService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = new ObjectMapper();
    }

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
}