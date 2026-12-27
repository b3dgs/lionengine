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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of what a {@link ParticleEmitter} does with the size of its particles: the velocity given by size, at the birth
 * and through the drag, the particles kept outside a rectangle it carries, the size of a landing, and the refusals.
 */
final class ParticleSizeVelocityTest
{
    /** Tolerance of the values. */
    private static final double EPSILON = 1.0E-9;
    /** Capacity of the emitters. */
    private static final int CAPACITY = 64;
    /** Seconds of a step. */
    private static final double STEP = 1.0 / 60.0;
    /** Smallest start size, in meters. */
    private static final double SMALL = 0.5;
    /** Largest start size, in meters. */
    private static final double LARGE = 1.5;

    /**
     * Returns a builder of particles of several sizes that appear at rest.
     *
     * @return The builder.
     */
    private static ParticleDefinitionBuilder resting()
    {
        return new ParticleDefinitionBuilder().speed(ParticleRange.of(0.0))
                                              .life(ParticleRange.of(100.0))
                                              .size(new ParticleRange(SMALL, LARGE), ParticleRange.of(1.0));
    }

    /**
     * Creates an emitter of white squares.
     *
     * @param definition The definition.
     * @return The emitter.
     */
    private static ParticleEmitter create(ParticleDefinition definition)
    {
        return new ParticleEmitter(definition, CAPACITY, new RandomSource(42L), new RecordingBackend());
    }

    /**
     * Checks the velocity of every particle: one part by size of a velocity more than a common one.
     *
     * @param emitter The emitter.
     * @param x The horizontal velocity by size, in meters per second.
     * @param fall The common vertical velocity, in meters per second.
     * @param y The vertical velocity by size, in meters per second.
     */
    private static void assertVelocities(ParticleEmitter emitter, double x, double fall, double y)
    {
        assertEquals(CAPACITY, emitter.getCount());
        for (int i = 0; i < CAPACITY; i++)
        {
            final double part = (emitter.getParticles().getSize(i) - 1.0) / SMALL;
            assertEquals(part * x, emitter.getParticles().getVelocityX(i), EPSILON);
            assertEquals(fall + part * y, emitter.getParticles().getVelocityY(i), EPSILON);
        }
    }

    /**
     * Creates the test.
     */
    ParticleSizeVelocityTest()
    {
        super();
    }

    /**
     * A particle is born with the velocity of its size, which a drag keeps around the velocity it tends to; one that
     * changes reaches the particles alive by the drag.
     */
    @Test
    void testDrag()
    {
        try (ParticleEmitter emitter = create(resting().gravity(0.0, -8.0).drag(2.0).build()))
        {
            emitter.setVelocity(0.0, -4.0);
            emitter.setSizeVelocity(0.25, -1.0);
            emitter.burst(CAPACITY);
            assertVelocities(emitter, 0.25, -4.0, -1.0);
            for (int i = 0; i < 60; i++)
            {
                emitter.update(STEP);
            }
            assertVelocities(emitter, 0.25, -4.0, -1.0);

            emitter.setSizeVelocity(0.0, 1.0);
            emitter.update(0.5);
            assertVelocities(emitter, 0.125, -4.0, 0.0);
        }
    }

    /**
     * Without drag, the velocity by size is the one of the birth only.
     */
    @Test
    void testWithoutDrag()
    {
        try (ParticleEmitter emitter = create(resting().build()))
        {
            emitter.setSizeVelocity(1.0, 2.0);
            emitter.burst(CAPACITY);
            emitter.setSizeVelocity(5.0, 5.0);
            emitter.update(STEP);
            assertVelocities(emitter, 1.0, 0.0, 2.0);
        }
    }

    /**
     * The particles of one start size have no velocity by size.
     */
    @Test
    void testOneSize()
    {
        final ParticleRange one = ParticleRange.of(1.0);
        try (ParticleEmitter emitter = create(resting().size(one, one).build()))
        {
            emitter.setSizeVelocity(1.0, 2.0);
            emitter.burst(CAPACITY);
            assertVelocities(emitter, 0.0, 0.0, 0.0);
        }
    }

    /**
     * The particles inside a rectangle carried by the velocity of their size are removed, but the oldest ones, and
     * those kept stay in their order with their velocity.
     */
    @Test
    void testKeepOutside()
    {
        try (ParticleEmitter emitter = create(resting().build()))
        {
            emitter.setSizeVelocity(0.0, 2.0);
            emitter.burst(CAPACITY);
            int larger = 0;
            for (int i = 4; i < CAPACITY; i++)
            {
                larger += emitter.getParticles().getSize(i) >= 1.25 ? 1 : 0;
            }
            // All at the height 0: the rectangle passes it, half a second later, for the largest quarter only.
            emitter.keepOutside(CAPACITY, -1.0, -9.0, 1.0, 9.0, 0.5);
            emitter.keepOutside(0, -1.0, 0.0, 1.0, 0.0, 0.0);
            assertEquals(CAPACITY, emitter.getCount());
            emitter.keepOutside(4, -1.0, -9.0, 1.0, -0.5, 0.5);

            assertTrue(larger > 0);
            assertEquals(CAPACITY - larger, emitter.getCount());
            assertEquals(0L, emitter.getDropped());
            for (int i = 0; i < emitter.getCount(); i++)
            {
                final double size = emitter.getParticles().getSize(i);
                assertTrue(i < 4 || size < 1.25);
                assertEquals((size - 1.0) * 4.0, emitter.getParticles().getVelocityY(i), EPSILON);
            }
        }
    }

    /**
     * A landing has the size its particle has at that moment of its life, on the ground and through a floor.
     *
     * @param floor {@code true} for a floor that is crossed, {@code false} for the ground.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        true, false
    })
    void testLandingSize(boolean floor)
    {
        final ParticleDefinition falling = resting().gravity(0.0, -1.0)
                                                    .life(ParticleRange.of(4.0))
                                                    .size(new ParticleRange(SMALL, LARGE), ParticleRange.of(0.0))
                                                    .build();
        try (ParticleEmitter emitter = create(falling))
        {
            if (floor)
            {
                emitter.setFloor((x, fromY, toY) -> -0.5);
                emitter.setFloorGap(ParticleRange.of(100.0));
            }
            else
            {
                emitter.setGround(-0.5);
            }
            emitter.burst(2);
            final double first = emitter.getParticles().getSize(0);
            final double second = emitter.getParticles().getSize(1);
            emitter.update(1.0);

            assertEquals(2, emitter.getLandingCount());
            assertEquals(-0.5, emitter.getLandingY(1), EPSILON);
            assertEquals(first * 0.75, emitter.getLandingSize(0), EPSILON);
            assertEquals(second * 0.75, emitter.getLandingSize(1), EPSILON);
        }
    }

    /**
     * An index of no landing, a value that is not finite, a negative index and a closed emitter are refused.
     */
    @Test
    void testRefused()
    {
        final ParticleEmitter emitter = create(resting().build());
        assertThrows(IndexOutOfBoundsException.class, () -> emitter.getLandingSize(0));
        assertThrows(IndexOutOfBoundsException.class, () -> emitter.getLandingSize(-1));
        assertThrows(IllegalArgumentException.class, () -> emitter.setSizeVelocity(Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class, () -> emitter.setSizeVelocity(0.0, Double.NEGATIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> emitter.keepOutside(-1, 0.0, 0.0, 1.0, 1.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> emitter.keepOutside(0, 0.0, 0.0, 1.0, 1.0, Double.NaN));
        emitter.close();
        assertThrows(IllegalStateException.class, () -> emitter.setSizeVelocity(0.0, 0.0));
        assertThrows(IllegalStateException.class, () -> emitter.keepOutside(0, 0.0, 0.0, 1.0, 1.0, 0.0));
    }
}
