package com.omrix.gateway.util;

import java.util.List;

public class CosineSimilarity {

    public static double compute(List<Double> a, List<Double> b) {
        if (a.size() != b.size()) {
            return 0.0;
        }

        double dot = 0.0;
        double magA = 0.0;
        double magB = 0.0;

        for (int i = 0; i < a.size(); i++) {
            dot += a.get(i) * b.get(i);
            magA += a.get(i) * a.get(i);
            magB += b.get(i) * b.get(i);
        }

        if (magA == 0.0 || magB == 0.0) {
            return 0.0;
        }

        return dot / (Math.sqrt(magA) * Math.sqrt(magB));
    }
}