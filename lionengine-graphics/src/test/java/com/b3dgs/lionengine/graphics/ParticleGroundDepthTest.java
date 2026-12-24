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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the ground with a depth of a {@link ParticleEmitter}: the height each particle lands on, drawn between two
 * and spread over them, kept through its bounces, its rest and a ground that moves; the landing heights; the particles
 * left as they are by a ground of one height; the particles under their ground removed; the same particles for the same
 * seed and no allocation (REQ-PART-011, ADR-0512).
 */
final class ParticleGroundDepthTest
{
    /** Seed of the random sources. */
    private static final long SEED = 42L;
    /** Tolerance of the values written as {@code float}. */
    private static final double EPSILON = 1.0E-4;
    /** Seconds of a step. */
    private static final double STEP = 1.0 / 60.0;
    /** Capacity of the emitters. */
    private static final int CAPACITY = 1000;
    /** Lowest height of the ground. */
    private static final double LOW = -0.5;
    /** Highest height of the ground. */
    private static final double HIGH = 1.5;
    /** Parts of the band counted. */
    private static final int PARTS = 4;

    /**
     * Returns a builder of particles that fall straight down at {@code 1} m/s and live {@code 100} s.
     *
     * @return The builder.
     */
    private static ParticleDefinitionBuilder falling()
    {
        return new ParticleDefinitionBuilder().direction(-90.0, 0.0)
                                              .speed(ParticleRange.of(1.0))
                                              .life(ParticleRange.of(100.0));
    }

    /**
     * Returns a definition whose particles draw every value they can, bounce and land at every moment.
     *
     * @return The definition.
     */
    private static ParticleDefinition splinters()
    {
        return new ParticleDefinitionBuilder().area(ParticleArea.RECTANGLE, 2.0, 1.0)
                                              .speed(new ParticleRange(1.0, 4.0))
                                              .life(new ParticleRange(0.5, 1.0))
                                              .gravity(0.0, -15.0)
                                              .rotation(ParticleRange.of(0.0), new ParticleRange(-900.0, 900.0))
                                              .rate(120.0)
                                              .ground(ParticleContact.STAY, 1, 0.4, 0.6)
                                              .build();
    }

    /** The backend: texture store and recorder. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(320, 180, CAPACITY);
    /** The entry read. */
    private final RenderCommand command = new RenderCommand();

    /**
     * Creates the test.
     */
    ParticleGroundDepthTest()
    {
        super();
    }

    /**
     * Creates an emitter of white squares, two meters over the origin.
     *
     * @param definition The definition.
     * @param random The random source.
     * @return The emitter.
     */
    private ParticleEmitter create(ParticleDefinition definition, RandomSource random)
    {
        final ParticleEmitter emitter = new ParticleEmitter(definition, CAPACITY, random, backend);
        emitter.setPosition(0.0, 2.0);
        return emitter;
    }

    /**
     * Returns the heights of the particles, as the last update left them.
     *
     * @param emitter The emitter.
     * @return The heights, in meters, the oldest particle first.
     */
    private double[] heights(ParticleEmitter emitter)
    {
        commands.clear();
        emitter.render(commands, 1.0, 0.0, 0.0, 1.0);
        final double[] heights = new double[commands.size()];
        for (int i = 0; i < heights.length; i++)
        {
            commands.readEntry(i, command);
            heights[i] = -command.getY();
        }
        return heights;
    }

    /**
     * Checks that heights are between the two of the ground, and as many in each part of it.
     *
     * @param heights The heights, in meters.
     */
    private static void assertSpread(double[] heights)
    {
        final int[] counts = new int[PARTS];
        for (final double height : heights)
        {
            assertTrue(height >= LOW && height < HIGH, () -> "Height " + height);
            counts[(int) ((height - LOW) / (HIGH - LOW) * PARTS)]++;
        }
        final double expected = (double) heights.length / PARTS;
        for (final int count : counts)
        {
            assertEquals(expected, count, expected * 0.2);
        }
    }

    /**
     * The heights of the ground are read back, a ground of one height giving it for both.
     */
    @Test
    void testHeights()
    {
        try (ParticleEmitter emitter = create(falling().build(), new RandomSource(SEED)))
        {
            assertEquals(ParticleEmitter.NO_GROUND, emitter.getGroundHigh());
            emitter.setGround(LOW, HIGH);
            assertEquals(LOW, emitter.getGround());
            assertEquals(HIGH, emitter.getGroundHigh());
            emitter.setGround(3.0);
            assertEquals(3.0, emitter.getGround());
            assertEquals(3.0, emitter.getGroundHigh());
            emitter.setGround(ParticleEmitter.NO_GROUND, ParticleEmitter.NO_GROUND);
            assertEquals(ParticleEmitter.NO_GROUND, emitter.getGround());
            assertEquals(ParticleEmitter.NO_GROUND, emitter.getGroundHigh());
        }
    }

    /**
     * Heights that are not finite or not in order are refused, and change nothing.
     *
     * @param low The lowest height.
     * @param high The highest height.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "1.0, 0.5", "NaN, 1.0", "0.0, NaN", "-Infinity, 1.0", "0.0, Infinity", "0.0, -Infinity"
    })
    void testRefused(double low, double high)
    {
        try (ParticleEmitter emitter = create(falling().build(), new RandomSource(SEED)))
        {
            emitter.setGround(LOW, HIGH);
            assertThrows(IllegalArgumentException.class, () -> emitter.setGround(low, high));
            assertEquals(LOW, emitter.getGround());
            assertEquals(HIGH, emitter.getGroundHigh());
        }
    }

    /**
     * Particles thrown from one place rest at heights spread over the band, each on the one its landing gave.
     */
    @Test
    void testSpreadAndLandings()
    {
        final ParticleDefinition definition = falling().ground(ParticleContact.STAY, 0, 0.5, 0.5).build();
        try (ParticleEmitter emitter = create(definition, new RandomSource(SEED)))
        {
            emitter.setGround(LOW, HIGH);
            emitter.burst(CAPACITY);
            final double[] landed = new double[CAPACITY];
            int count = 0;
            for (int step = 0; step < 180; step++)
            {
                emitter.update(STEP);
                final double front = 2.0 - (step + 1) * STEP;
                for (int i = 0; i < emitter.getLandingCount(); i++)
                {
                    landed[count] = emitter.getLandingY(i);
                    assertEquals(0.0, emitter.getLandingX(i), EPSILON);
                    assertEquals(front, landed[count], STEP + EPSILON);
                    count++;
                }
            }
            assertEquals(CAPACITY, count);
            assertSpread(landed);

            final double[] heights = heights(emitter);
            Arrays.sort(landed);
            Arrays.sort(heights);
            assertArrayEquals(landed, heights, EPSILON);
        }
    }

    /**
     * The particles that die give the same landing heights as those that stay, and their index is checked.
     */
    @Test
    void testLandingsOfTheDead()
    {
        try (ParticleEmitter emitter = create(falling().build(), new RandomSource(SEED)))
        {
            emitter.setGround(LOW, HIGH);
            emitter.burst(CAPACITY);
            emitter.update(4.0);

            assertEquals(0, emitter.getCount());
            assertEquals(CAPACITY, emitter.getLandingCount());
            final double[] landed = new double[CAPACITY];
            for (int i = 0; i < CAPACITY; i++)
            {
                landed[i] = emitter.getLandingY(i);
            }
            assertSpread(landed);
            assertThrows(IndexOutOfBoundsException.class, () -> emitter.getLandingY(-1));
            assertThrows(IndexOutOfBoundsException.class, () -> emitter.getLandingY(CAPACITY));
        }
    }

    /**
     * A particle bounces on the height it lands on, and the particles removed before it leave it its own.
     */
    @Test
    void testBounceOnItsOwn()
    {
        final ParticleDefinition definition = falling().gravity(0.0, -10.0)
                                                       .ground(ParticleContact.STAY, 1, 0.5, 0.0)
                                                       .build();
        try (ParticleEmitter emitter = create(definition, new RandomSource(SEED)))
        {
            emitter.setGround(LOW, HIGH);
            emitter.burst(20);
            emitter.update(2.0);
            assertEquals(0, emitter.getLandingCount());
            final double[] contacts = heights(emitter);

            emitter.update(STEP);
            final double[] bounced = heights(emitter);
            emitter.keepInside(-1.0, bounced[0] + EPSILON, 1.0, 100.0);
            final int left = emitter.getCount();
            assertTrue(left > 0 && left < 20, () -> "Left " + left);
            emitter.update(4.0);
            assertEquals(left, emitter.getLandingCount());
            int landing = 0;
            for (int i = 0; i < contacts.length; i++)
            {
                assertTrue(bounced[i] > contacts[i]);
                if (bounced[i] > bounced[0] + EPSILON)
                {
                    assertEquals(contacts[i], emitter.getLandingY(landing), EPSILON);
                    landing++;
                }
            }
            assertEquals(left, landing);
        }
    }

    /**
     * A ground that moves keeps the place of each particle in flight between its heights, and leaves those that landed;
     * a particle born on a ground of one height has the lowest.
     */
    @Test
    void testGroundMoves()
    {
        final ParticleDefinition definition = falling().ground(ParticleContact.STAY, 0, 0.5, 0.5).build();
        try (ParticleEmitter moved = create(definition, new RandomSource(SEED));
             ParticleEmitter still = create(definition, new RandomSource(SEED)))
        {
            moved.setGround(LOW, HIGH);
            still.setGround(LOW, HIGH);
            moved.burst(10);
            still.burst(10);
            moved.setGround(LOW - 10.0, LOW - 10.0 + 2.0 * (HIGH - LOW));
            moved.update(50.0);
            still.update(50.0);
            final double[] heights = heights(moved);
            for (int i = 0; i < heights.length; i++)
            {
                assertEquals(LOW - 10.0 + 2.0 * (still.getLandingY(i) - LOW), heights[i], EPSILON);
            }

            moved.setGround(5.0, 6.0);
            moved.update(1.0);
            assertEquals(0, moved.getLandingCount());
            assertArrayEquals(heights, heights(moved));
        }
        try (ParticleEmitter emitter = create(definition, new RandomSource(SEED)))
        {
            emitter.setGround(0.0);
            emitter.burst(1);
            emitter.setGround(LOW, HIGH);
            emitter.update(50.0);
            assertEquals(LOW, emitter.getLandingY(0));
        }
    }

    /**
     * A ground of one height draws no number, whichever way it is given: the particles are those of an emitter without
     * ground. One with a depth draws one number by particle, after all the others.
     */
    @Test
    void testDraws()
    {
        final RandomSource freeRandom = new RandomSource(SEED);
        final RandomSource oneRandom = new RandomSource(SEED);
        final RandomSource bandRandom = new RandomSource(SEED);
        final RandomSource bornRandom = new RandomSource(SEED);
        try (ParticleEmitter free = create(splinters(), freeRandom);
             ParticleEmitter one = create(splinters(), oneRandom);
             ParticleEmitter band = create(splinters(), bandRandom);
             ParticleEmitter born = create(splinters(), bornRandom))
        {
            one.setGround(HIGH, HIGH);
            band.setGround(-100.0, -50.0);
            free.burst(50);
            one.burst(50);
            assertEquals(freeRandom.nextLong(), oneRandom.nextLong());

            for (int i = 0; i < 50; i++)
            {
                band.burst(1);
                born.burst(1);
                bornRandom.nextDouble();
            }
            assertEquals(bornRandom.nextLong(), bandRandom.nextLong());
            band.update(STEP);
            born.update(STEP);
            assertArrayEquals(heights(born), heights(band));
        }
    }

    /**
     * The particles in flight under the height they land on are removed, not those over it nor those at rest, and no
     * landing is counted; without a ground, none is.
     */
    @Test
    void testKeepAboveGround()
    {
        final ParticleDefinition definition = falling().area(ParticleArea.RECTANGLE, 1.0, 1.0)
                                                       .ground(ParticleContact.STAY, 0, 0.5, 0.5)
                                                       .build();
        try (ParticleEmitter emitter = create(definition, new RandomSource(SEED)))
        {
            emitter.setPosition(0.0, 0.5);
            emitter.burst(CAPACITY);
            emitter.keepAboveGround();
            assertEquals(CAPACITY, emitter.getCount());
            emitter.clear();

            emitter.setGround(0.0, 1.0);
            emitter.burst(CAPACITY);
            emitter.keepAboveGround();
            final int above = emitter.getCount();
            assertEquals(CAPACITY / 2.0, above, CAPACITY * 0.05);
            assertEquals(0, emitter.getDropped());
            emitter.update(0.001);
            assertTrue(emitter.getLandingCount() < CAPACITY * 0.01);

            emitter.update(2.0);
            assertEquals(above, emitter.getCount());
            emitter.setGround(2.0, 3.0);
            emitter.burst(1);
            final int landed = emitter.getLandingCount();
            emitter.keepAboveGround();
            assertEquals(above, emitter.getCount());
            assertEquals(landed, emitter.getLandingCount());
        }
        final ParticleEmitter closed = create(definition, new RandomSource(SEED));
        closed.close();
        assertThrows(IllegalStateException.class, closed::keepAboveGround);
        assertThrows(IllegalStateException.class, () -> closed.setGround(LOW, HIGH));
    }

    /**
     * The same seed and the same calls give the same landings, bit for bit.
     */
    @Test
    void testDeterminism()
    {
        try (ParticleEmitter first = create(splinters(), new RandomSource(SEED));
             ParticleEmitter second = create(splinters(), new RandomSource(SEED)))
        {
            first.setGround(LOW, HIGH);
            second.setGround(LOW, HIGH);
            first.start();
            second.start();
            int landings = 0;
            for (int step = 0; step < 240; step++)
            {
                first.update(STEP);
                second.update(STEP);
                assertEquals(first.getLandingCount(), second.getLandingCount());
                for (int i = 0; i < first.getLandingCount(); i++)
                {
                    assertEquals(first.getLandingX(i), second.getLandingX(i));
                    assertEquals(first.getLandingY(i), second.getLandingY(i));
                    landings++;
                }
            }
            assertTrue(landings > 0);
        }
    }

    /**
     * Particles that bounce, land across a band that moves, are read, removed and drawn allocate nothing.
     */
    @Test
    void testNoAllocation()
    {
        try (ParticleEmitter emitter = create(splinters(), new RandomSource(SEED)))
        {
            emitter.start();
            final double[] marks = new double[1];
            final long allocated = AllocationMeasure.steadyState(() ->
            {
                for (int i = 0; i < 1000; i++)
                {
                    commands.clear();
                    emitter.setGround(LOW, i % 2 == 0 ? HIGH : 1.0);
                    emitter.update(STEP);
                    for (int landing = 0; landing < emitter.getLandingCount(); landing++)
                    {
                        marks[0] += emitter.getLandingY(landing);
                    }
                    emitter.keepAboveGround();
                    emitter.render(commands, 16.0, 160.0, 90.0, 0.5);
                }
            }, 1024L);

            assertTrue(allocated < 1024L, () -> "Allocated bytes: " + allocated);
        }
    }
}
