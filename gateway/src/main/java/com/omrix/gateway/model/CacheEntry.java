package com.omrix.gateway.model;

import java.util.List;

public class CacheEntry {
    private String compressedPrompt;
    private List<Double> vector;
    private String response;

    public CacheEntry() {
    }

    public CacheEntry(String compressedPrompt, List<Double> vector, String response) {
        this.compressedPrompt = compressedPrompt;
        this.vector = vector;
        this.response = response;
    }

    public String getCompressedPrompt() {
        return compressedPrompt;
    }

    public void setCompressedPrompt(String compressedPrompt) {
        this.compressedPrompt = compressedPrompt;
    }

    public List<Double> getVector() {
        return vector;
    }

    public void setVector(List<Double> vector) {
        this.vector = vector;
    }

    public String getResponse() {
        return response;
    }

    public void setResponse(String response) {
        this.response = response;
    }
}