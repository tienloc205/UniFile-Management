package com.unifile.core.repository;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VectorIndexRepositoryTest {

    @Test
    void formatsFloatArrayAsPgVectorLiteral() {
        float[] vec = new float[]{0.5f, -0.25f, 1.0f};
        assertEquals("[0.5,-0.25,1.0]", VectorIndexRepository.toPgVectorLiteral(vec));
    }
}
