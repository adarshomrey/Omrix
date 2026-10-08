package com.omrix.gateway.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class CompressorClient {

    private final WebClient webClient;

    public CompressorClient(@Value("${compressor.base-url}") String baseUrl) {
        this.webClient = WebClient.builder().baseUrl(baseUrl).build();
    }

    public Map<String, Object> compress(String prompt) {
        return webClient.post()
                .uri("/compress")
                .bodyValue(Map.of("prompt", prompt))
                .retrieve()
                .bodyToMono(Map.class)
                .block();
    }

    @SuppressWarnings("unchecked")
    public List<Double> embed(String text) {
        Map<String, Object> response = webClient.post()
                .uri("/embed")
                .bodyValue(Map.of("text", text))
                .retrieve()
                .bodyToMono(Map.class)
                .block();

        List<Object> rawVector = (List<Object>) response.get("vector");
        List<Double> vector = new ArrayList<>();
        for (Object value : rawVector) {
            vector.add(((Number) value).doubleValue());
        }
               return vector;
    }
    public String generate(String prompt) {
        return generate(prompt, "gemini");
    }

       public record GenResult(String response, String used) {}

    public String generate(String prompt, String provider) {
        return generateWithUsed(prompt, provider).response();
    }

    public GenResult generateWithUsed(String prompt, String provider) {
        Map<String, Object> response = webClient.post()
                .uri("/generate")
                .bodyValue(Map.of("prompt", prompt, "provider", provider))
                .retrieve()
                .bodyToMono(Map.class)
                .block();
        String text = (String) response.get("response");
        Object usedObj = response.get("used");
        String used = usedObj instanceof String s && !s.isBlank() ? s : provider;
        return new GenResult(text, used);
    }
        public String normalize(String text) {
        Map<String, Object> response = webClient.post()
                .uri("/normalize")
                .bodyValue(Map.of("text", text))
                .retrieve()
                .bodyToMono(Map.class)
                .block();
        return (String) response.get("normalized");
    }
}
