package com.olusegunlight.mockbank.support;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.random.RandomGenerator;

public class ScriptedRandom implements RandomGenerator {

    private final Deque<Double> doubles;

    public ScriptedRandom(Double... doubles) {
        this.doubles = new ArrayDeque<>(List.of(doubles));
    }

    @Override
    public double nextDouble() {
        return doubles.removeFirst();
    }

    @Override
    public long nextLong() {
        throw new UnsupportedOperationException("only nextDouble is scripted");
    }
}
