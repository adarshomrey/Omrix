package com.omrix.gateway.controller;

import com.omrix.gateway.client.CompressorClient;
import com.omrix.gateway.model.CacheEntry;
import com.omrix.gateway.service.CacheService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
public class ProxyController {

    private final CompressorClient compressorClient;
    private final CacheService cacheService;

    public ProxyController(CompressorClient compressorClient, CacheService cacheService) {
        this.compressorClient = compressorClient;
        this.cacheService = cacheService;
    }

    @PostMapping("/proxy")
    public Map<String, Object> proxy(@RequestBody Map<String, Object> body) {
        String prompt = (String) body.get("prompt");

        Map<String, Object> compressResult = compressorClient.compress(prompt);
        String compressedPrompt = (String) compressResult.get("compressed");

        List<Double> vector = compressorClient.embed(compressedPrompt);

        Optional<CacheEntry> cached = cacheService.findSimilar(vector);

        if (cached.isPresent()) {
            return Map.of(
                    "response", cached.get().getResponse(),
                    "source", "cache",
                    "compressed", compressedPrompt,
                    "tokens_original", compressResult.get("original_tokens"),
                    "tokens_compressed", compressResult.get("compressed_tokens")
            );
        }

        // Cache miss: Phase 5 will call the real LLM here instead of this placeholder.
        String placeholderResponse = "PLACEHOLDER_RESPONSE (real LLM call comes in Phase 5)";
        cacheService.save(new CacheEntry(compressedPrompt, vector, placeholderResponse));

        return Map.of(
                "response", placeholderResponse,
                "source", "llm",
                "compressed", compressedPrompt,
                "tokens_original", compressResult.get("original_tokens"),
                "tokens_compressed", compressResult.get("compressed_tokens")
        );
    }
}