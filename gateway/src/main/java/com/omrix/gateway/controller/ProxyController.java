package com.omrix.gateway.controller;

import com.omrix.gateway.client.CompressorClient;
import com.omrix.gateway.model.CacheEntry;
import com.omrix.gateway.service.CacheService;
import com.omrix.gateway.service.MetricsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@RestController
@CrossOrigin(originPatterns = {"http://localhost:*", "https://*.trycloudflare.com"})
public class ProxyController {

    private static final Logger logger = LoggerFactory.getLogger(ProxyController.class);
        private static final Set<String> ALLOWED_MODELS =
            Set.of("gemini", "or-nemotron", "or-apodex");

    private final CompressorClient compressorClient;
    private final CacheService cacheService;
    private final MetricsService metricsService;

    public ProxyController(CompressorClient compressorClient, CacheService cacheService, MetricsService metricsService) {
        this.compressorClient = compressorClient;
        this.cacheService = cacheService;
        this.metricsService = metricsService;
    }

    @PostMapping("/proxy")
    public ResponseEntity<Map<String, Object>> proxy(@RequestBody Map<String, Object> body) {
        String requestId = UUID.randomUUID().toString().substring(0, 8);
        long startTime = System.currentTimeMillis();

        Object promptObj = body.get("prompt");
        if (promptObj == null || ((String) promptObj).isBlank()) {
            logger.warn("[{}] Rejected request: empty or missing prompt", requestId);
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "prompt field is required and cannot be empty"
            ));
        }
        String prompt = (String) promptObj;

        String model = "gemini";
        Object modelObj = body.get("model");
        if (modelObj instanceof String m && !m.isBlank()) {
            model = m.toLowerCase();
        }
               if (!ALLOWED_MODELS.contains(model)) {
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "model must be one of: " + String.join(", ", ALLOWED_MODELS)
            ));
        }

        try {
            // Step 1: compress (local regex, no Gemini)
            Map<String, Object> compressResult = compressorClient.compress(prompt);
            String compressedPrompt = (String) compressResult.get("compressed");
            long tokensOriginal = ((Number) compressResult.get("original_tokens")).longValue();
            long tokensCompressed = ((Number) compressResult.get("compressed_tokens")).longValue();

            // Step 2: exact-match fast path (no Gemini calls at all)
            Optional<String> exact = cacheService.findExact(compressedPrompt);
            if (exact.isPresent()) {
                return cacheHit(requestId, startTime, exact.get(), compressedPrompt,
                        tokensOriginal, tokensCompressed, "exact");
            }

            // Step 3: normalize (use cached normalization if we have it)
            Optional<String> cachedNorm = cacheService.findNormalized(compressedPrompt);
            String normalizedPrompt;
            if (cachedNorm.isPresent()) {
                normalizedPrompt = cachedNorm.get();
            } else {
                normalizedPrompt = compressorClient.normalize(compressedPrompt);
                if (normalizedPrompt != null && !normalizedPrompt.isBlank()) {
                    cacheService.saveNormalized(compressedPrompt, normalizedPrompt);
                }
            }

            // Step 4: embed + semantic search
            List<Double> vector = compressorClient.embed(normalizedPrompt);
            Optional<CacheEntry> cached = cacheService.findSimilar(vector);

            if (cached.isPresent()) {
                String response = cached.get().getResponse();
                cacheService.saveExact(compressedPrompt, response);
                return cacheHit(requestId, startTime, response, compressedPrompt,
                        tokensOriginal, tokensCompressed, "semantic");
            }

                   // Step 4b: answer reuse (naya sawal purane jawab ke andar ho sakta hai)
        Optional<CacheEntry> related = cacheService.findRelated(vector, 0.60);
        if (related.isPresent()) {
            try {
                String reusePrompt = "Answer the question using ONLY the text below. "
                        + "If the text does not contain enough information to answer, reply with exactly: NOT_ENOUGH\n\n"
                        + "TEXT:\n" + related.get().getResponse()
                        + "\n\nQUESTION:\n" + compressedPrompt;
                CompressorClient.GenResult reuse = compressorClient.generateWithUsed(reusePrompt, model);
                String reuseAnswer = reuse.response();
                if (reuseAnswer != null && !reuseAnswer.isBlank() && !reuseAnswer.contains("NOT_ENOUGH")) {
                    cacheService.save(new CacheEntry(compressedPrompt, vector, reuseAnswer));
                    cacheService.saveExact(compressedPrompt, reuseAnswer);
                    long reuseLatency = System.currentTimeMillis() - startTime;
                    metricsService.recordReuse(tokensOriginal, tokensCompressed, related.get().getResponse().length(), reuseAnswer.length());
                    logger.info("[{}] REUSE -> answered from related cached answer ({}) | latency {}ms",
                            requestId, reuse.used(), reuseLatency);
                    return ResponseEntity.ok(Map.of(
                            "response", reuseAnswer,
                            "source", "llm",
                            "match_type", "reuse",
                            "model", reuse.used(),
                            "compressed", compressedPrompt,
                            "tokens_original", tokensOriginal,
                            "tokens_compressed", tokensCompressed,
                            "latency_ms", reuseLatency,
                            "request_id", requestId
                    ));
                }
                logger.info("[{}] REUSE: related answer not enough, doing full LLM call", requestId);
            } catch (Exception e) {
                logger.warn("[{}] REUSE failed, falling back to full LLM call: {}", requestId, e.getMessage());
            }
        }
            // Step 5: cache miss -> LLM (uses original compressed prompt, not normalized)
                      CompressorClient.GenResult gen = compressorClient.generateWithUsed(compressedPrompt, model);
            String llmResponse = gen.response();
            String usedModel = gen.used();
            cacheService.save(new CacheEntry(compressedPrompt, vector, llmResponse));
            cacheService.saveExact(compressedPrompt, llmResponse);

            long latency = System.currentTimeMillis() - startTime;
            metricsService.recordCacheMiss(tokensOriginal, tokensCompressed, usedModel, llmResponse.length());
            logger.info("[{}] CACHE MISS -> LLM ({}) | tokens {}->{} | latency {}ms",
                    requestId, model, tokensOriginal, tokensCompressed, latency);

            return ResponseEntity.ok(Map.of(
                    "response", llmResponse,
                    "source", "llm",
                    "model", usedModel,
                    "compressed", compressedPrompt,
                    "tokens_original", tokensOriginal,
                    "tokens_compressed", tokensCompressed,
                    "latency_ms", latency,
                    "request_id", requestId
            ));

        } catch (Exception e) {
            long latency = System.currentTimeMillis() - startTime;
            logger.error("[{}] FAILED after {}ms: {}", requestId, latency, e.getMessage(), e);

            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                    "error", "Something went wrong while processing your request",
                    "request_id", requestId
            ));
        }
    }

    private ResponseEntity<Map<String, Object>> cacheHit(String requestId, long startTime, String response,
                                                         String compressedPrompt, long tokensOriginal,
                                                         long tokensCompressed, String matchType) {
        long latency = System.currentTimeMillis() - startTime;
                metricsService.recordCacheHit(tokensOriginal, tokensCompressed, "cache", response.length());
        logger.info("[{}] CACHE HIT ({}) | tokens {}->{} | latency {}ms",
                requestId, matchType, tokensOriginal, tokensCompressed, latency);

        return ResponseEntity.ok(Map.of(
                "response", response,
                "source", "cache",
                "match_type", matchType,
                "compressed", compressedPrompt,
                "tokens_original", tokensOriginal,
                "tokens_compressed", tokensCompressed,
                "latency_ms", latency,
                "request_id", requestId
        ));
    }
}