package com.omrix.gateway.controller;

import com.omrix.gateway.client.CompressorClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class ProxyController {

    private final CompressorClient compressorClient;

    public ProxyController(CompressorClient compressorClient) {
        this.compressorClient = compressorClient;
    }

    @PostMapping("/proxy")
    public Map<String, Object> proxy(@RequestBody Map<String, Object> body) {
        String prompt = (String) body.get("prompt");
        return compressorClient.compress(prompt);
    }
}