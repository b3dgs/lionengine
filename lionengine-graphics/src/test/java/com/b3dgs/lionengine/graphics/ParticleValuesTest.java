/*
 * Copyright (C) 2013-2026 Byron 3D Games Studio (www.b3dgs.com) Pierre-Alexandre (contact@b3dgs.com)
 * 
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package com.b3dgs.lionengine.graphics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the {@link ParticleValues} of a {@link ParticleEmitter}: each value at its index, the same view for the life
 * of the emitter, and the indices refused.
 */
final class ParticleValuesTest
{
    /** Seed of the random sources. */
    private static final long SEED = 42L;
    /** Capacity of the emitters. */
    private static final int CAPACITY = 64;

    /**
     * Checks that every value refuses an index.
     *
     * @param values The values.
     * @param index The index.
     */
    private static void assertRefused(ParticleValues values, int index)
    {
        assertThrows(IndexOutOfBoundsException.class, () -> values.getVelocityX(index));
        assertThrows(IndexOutOfBoundsException.class, () -> values.getVelocityY(index));
        assertThrows(IndexOutOfBoundsException.class, () -> values.getSize(index));
        assertThrows(IndexOutOfBoundsException.class, () -> values.getShare(index));
        assertThrows(IndexOutOfBoundsException.class, () -> values.getWay(index));
    }

    /**
     * Creates an emitter of white squares at the origin.
     *
     * @param definition The definition.
     * @return The emitter.
     */
    private static ParticleEmitter create(ParticleDefinition definition)
    {
        return new ParticleEmitter(definition, CAPACITY, new RandomSource(SEED), new RecordingBackend());
    }

    /**
     * Creates the test.
     */
    ParticleValuesTest()
    {
        super();
    }

    /**
     * The values of a particle are those of its birth and of the last update, at its index.
     */
    @Test
    void testValues()
    {
        final ParticleDefinition definition = new ParticleDefinitionBuilder().speed(ParticleRange.of(0.0))
                                                                             .life(ParticleRange.of(4.0))
                                                                             .gravity(1.0, -10.0)
                                                                             .size(ParticleRange.of(0.25),
                                                                                   ParticleRange.of(8.0))
                                                                             .build();
        try (ParticleEmitter emitter = create(definition))
        {
            emitter.burst(1);
            emitter.update(1.0);
            emitter.burst(1);
            emitter.update(1.0);
            final ParticleValues values = emitter.getParticles();
            assertEquals(2.0, values.getVelocityX(0), 1.0E-9);
            assertEquals(-20.0, values.getVelocityY(0), 1.0E-9);
            assertEquals(1.0, values.getVelocityX(1), 1.0E-9);
            assertEquals(-10.0, values.getVelocityY(1), 1.0E-9);
            assertEquals(0.25, values.getSize(0));
            assertEquals(0.25, values.getSize(1));
            assertEquals(0.5, values.getShare(0));
            assertEquals(0.25, values.getShare(1));
            assertEquals(Double.POSITIVE_INFINITY, values.getWay(0));
            assertEquals(Double.POSITIVE_INFINITY, values.getWay(1));
        }
    }

    /**
     * An index of no particle is refused by every value.
     *
     * @param index The index.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        -1, 1
    })
    void testIndexRefused(int index)
    {
        try (ParticleEmitter emitter = create(new ParticleDefinitionBuilder().build()))
        {
            emitter.burst(1);
            assertRefused(emitter.getParticles(), index);
        }
    }

    /**
     * The view stays the same and follows the emitter: an index names the next particle once an older one is removed,
     * and no particle is left after the close.
     */
    @Test
    void testView()
    {
        final ParticleDefinition definition = new ParticleDefinitionBuilder().life(ParticleRange.of(4.0)).build();
        final ParticleEmitter emitter = create(definition);
        final ParticleValues values = emitter.getParticles();
        assertRefused(values, 0);

        emitter.burst(1);
        emitter.update(3.0);
        emitter.burst(1);
        assertEquals(0.75, values.getShare(0));
        emitter.update(1.0);
        assertEquals(1, emitter.getCount());
        assertEquals(0.25, values.getShare(0));
        assertSame(values, emitter.getParticles());

        emitter.close();
        assertSame(values, emitter.getParticles());
        assertRefused(values, 0);
    }
}
