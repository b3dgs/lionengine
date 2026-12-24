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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the wind and of the scale of the rate of a {@link ParticleEmitter}, and of the images turned to the velocity
 * of their particle: the velocity reached, the definition without drag, the gusts, the particles at rest, the same
 * particles for the same calls, the refusals and no allocation (REQ-PART-007 to REQ-PART-009, ADR-0509).
 */
final class ParticleWindTest
{
    /** Tolerance of the values. */
    private static final double EPSILON = 1.0E-9;
    /** Tolerance of the values written as {@code float}. */
    private static final float FLOAT_EPSILON = 1.0E-4F;
    /** Seconds of a step. */
    private static final double STEP = 1.0 / 60.0;

    /**
     * Returns a builder of particles that appear at rest and live {@code 1000} s.
     *
     * @return The builder.
     */
    private static ParticleDefinitionBuilder resting()
    {
        return new ParticleDefinitionBuilder().speed(ParticleRange.of(0.0)).life(ParticleRange.of(1000.0));
    }

    /**
     * Updates an emitter several times.
     *
     * @param emitter The emitter.
     * @param steps The number of steps.
     */
    private static void run(ParticleEmitter emitter, int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            emitter.update(STEP);
        }
    }

    /** The backend: texture store and recorder. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(320, 180, 64);
    /** The entry read. */
    private final RenderCommand command = new RenderCommand();

    /**
     * Creates the test.
     */
    ParticleWindTest()
    {
        super();
    }

    /**
     * Creates an emitter of white squares.
     *
     * @param definition The definition.
     * @return The emitter.
     */
    private ParticleEmitter create(ParticleDefinition definition)
    {
        return new ParticleEmitter(definition, 64, new RandomSource(42L), backend);
    }

    /**
     * Reads the entry of the first particle, one pixel per meter, where the last update left it.
     *
     * @param emitter The emitter.
     * @return The entry.
     */
    private RenderCommand read(ParticleEmitter emitter)
    {
        commands.clear();
        emitter.render(commands, 1.0, 0.0, 0.0, 1.0);
        commands.readEntry(0, command);
        return command;
    }

    /**
     * Checks the velocity of the first particle, from the place of two updates.
     *
     * @param emitter The emitter.
     * @param x The horizontal velocity, in meters per second.
     * @param y The vertical velocity, in meters per second.
     */
    private void assertVelocity(ParticleEmitter emitter, double x, double y)
    {
        commands.clear();
        // Drawn at the scale of the step around its previous place: the move of a second.
        emitter.render(commands, 1.0 / STEP, 0.0, 0.0, 0.0);
        emitter.render(commands, 1.0 / STEP, 0.0, 0.0, 1.0);
        commands.readEntry(0, command);
        final double fromX = command.getX();
        final double fromY = command.getY();
        commands.readEntry(emitter.getCount(), command);
        assertEquals(x, command.getX() - fromX, 1.0E-2);
        assertEquals(-y, command.getY() - fromY, 1.0E-2);
    }

    /**
     * The air is at rest by default; the wind divides the difference of velocity as the drag alone divides the
     * velocity: a first step of one second at a drag of {@code 1} gives half of the wind.
     */
    @Test
    void testFirstStep()
    {
        try (ParticleEmitter emitter = create(resting().drag(1.0).build()))
        {
            assertEquals(0.0, emitter.getWindX());
            assertEquals(0.0, emitter.getWindY());
            emitter.setWind(4.0, -2.0);
            assertEquals(4.0, emitter.getWindX());
            assertEquals(-2.0, emitter.getWindY());

            emitter.burst(1);
            emitter.update(1.0);
            assertEquals(2.0F, read(emitter).getX(), FLOAT_EPSILON);
            assertEquals(1.0F, command.getY(), FLOAT_EPSILON);

            emitter.update(1.0);
            assertEquals(5.0F, read(emitter).getX(), FLOAT_EPSILON);
            assertEquals(2.5F, command.getY(), FLOAT_EPSILON);
        }
    }

    /**
     * With a drag, a particle reaches the velocity of the wind plus the gravity divided by the drag; the calm brings it
     * back to its straight fall.
     *
     * @param drag The drag, per second.
     * @param fall The velocity of the fall, in meters per second.
     */
    @ParameterizedTest
    @CsvSource({"1.0, -9.8", "4.9, -2.0"})
    void testReached(double drag, double fall)
    {
        try (ParticleEmitter emitter = create(resting().gravity(0.0, -9.8).drag(drag).build()))
        {
            emitter.setWind(3.0, 0.5);
            emitter.burst(1);
            run(emitter, 1200);
            assertVelocity(emitter, 3.0, fall + 0.5);

            emitter.setWind(0.0, 0.0);
            run(emitter, 1200);
            assertVelocity(emitter, 0.0, fall);
        }
    }

    /**
     * A definition without drag ignores the wind.
     */
    @Test
    void testWithoutDrag()
    {
        try (ParticleEmitter emitter = create(resting().gravity(0.0, -1.0).build()))
        {
            emitter.setWind(100.0, 100.0);
            emitter.burst(1);
            emitter.update(2.0);
            assertEquals(0.0F, read(emitter).getX(), FLOAT_EPSILON);
            assertEquals(4.0F, command.getY(), FLOAT_EPSILON);
        }
    }

    /**
     * A particle that landed does not move with the wind, and the new definition of an emitter keeps its wind, its
     * velocity and its scale.
     */
    @Test
    void testLandedAndDefinition()
    {
        final ParticleDefinition definition = resting().gravity(0.0, -9.8)
                                                       .drag(1.0)
                                                       .ground(ParticleContact.STAY, 0, 0.5, 0.5)
                                                       .build();
        try (ParticleEmitter emitter = create(definition))
        {
            emitter.setGround(-1.0);
            emitter.burst(1);
            run(emitter, 120);
            emitter.setWind(5.0, 5.0);
            emitter.setVelocity(6.0, 7.0);
            emitter.setRateScale(0.25);
            run(emitter, 60);
            assertEquals(0.0F, read(emitter).getX(), FLOAT_EPSILON);
            assertEquals(1.0F, command.getY(), FLOAT_EPSILON);

            emitter.setDefinition(resting().build());
            assertEquals(5.0, emitter.getWindX());
            assertEquals(5.0, emitter.getWindY());
            assertEquals(6.0, emitter.getVelocityX());
            assertEquals(7.0, emitter.getVelocityY());
            assertEquals(0.25, emitter.getRateScale());
        }
    }

    /**
     * The scale multiplies the rate: over ten seconds, its share of the particles, none at {@code 0}.
     *
     * @param scale The scale.
     */
    @ParameterizedTest
    @ValueSource(doubles = {0.0, 0.5, 1.0, 2.0})
    void testRateScale(double scale)
    {
        try (ParticleEmitter emitter = create(resting().rate(2.5).build()))
        {
            assertEquals(1.0, emitter.getRateScale());
            emitter.setRateScale(scale);
            emitter.start();
            run(emitter, 600);

            assertEquals(25.0 * scale, emitter.getCount(), 1.0);
            assertTrue(emitter.isEmitting());
        }
    }

    /**
     * A scale of {@code 0} keeps the particles alive and the fraction carried, and does not scale a burst.
     */
    @Test
    void testRateScaleStopped()
    {
        try (ParticleEmitter emitter = create(resting().rate(1.0).build()))
        {
            emitter.start();
            emitter.update(1.75);
            assertEquals(1, emitter.getCount());

            emitter.setRateScale(0.0);
            emitter.update(10.0);
            assertEquals(1, emitter.getCount());
            emitter.burst(3);
            assertEquals(4, emitter.getCount());

            emitter.setRateScale(1.0);
            emitter.update(0.25);
            assertEquals(5, emitter.getCount());
        }
    }

    /**
     * An aligned image points where its particle goes, its rotation added; it follows the wind and keeps, once landed,
     * the direction it had.
     */
    @Test
    void testAligned()
    {
        final ParticleDefinition definition = new ParticleDefinitionBuilder().direction(-90.0, 0.0)
                                                                             .speed(ParticleRange.of(2.0))
                                                                             .life(ParticleRange.of(100.0))
                                                                             .gravity(0.0, -2.0)
                                                                             .drag(1.0)
                                                                             .ground(ParticleContact.STAY, 0, 0.0, 0.0)
                                                                             .rotation(ParticleRange.of(10.0),
                                                                                       ParticleRange.of(0.0))
                                                                             .aligned(true)
                                                                             .build();
        try (ParticleEmitter emitter = create(definition))
        {
            emitter.burst(1);
            assertEquals(-80.0F, read(emitter).getRotation(), FLOAT_EPSILON);

            emitter.setWind(2.0, 0.0);
            run(emitter, 1200);
            assertEquals(-35.0F, read(emitter).getRotation(), 1.0E-2F);

            emitter.setGround(0.0);
            emitter.update(STEP);
            emitter.setWind(0.0, 0.0);
            run(emitter, 60);
            assertEquals(-35.0F, read(emitter).getRotation(), 1.0E-2F);
        }
    }

    /**
     * An image that is not aligned only takes its rotation.
     */
    @Test
    void testNotAligned()
    {
        try (ParticleEmitter emitter = create(resting().speed(ParticleRange.of(3.0)).build()))
        {
            emitter.burst(1);
            assertEquals(0.0F, read(emitter).getRotation(), FLOAT_EPSILON);
        }
    }

    /**
     * The same seed and the same gusts give the same particles; the wind draws no number, so that a calm gives as many.
     */
    @Test
    void testDeterminism()
    {
        final ParticleDefinition definition = new ParticleDefinitionBuilder().rate(30.0)
                                                                             .life(new ParticleRange(0.5, 2.0))
                                                                             .speed(new ParticleRange(0.0, 3.0))
                                                                             .drag(2.0)
                                                                             .build();
        try (ParticleEmitter first = create(definition);
             ParticleEmitter second = create(definition);
             ParticleEmitter calm = create(definition))
        {
            first.start();
            second.start();
            calm.start();
            for (int i = 0; i < 300; i++)
            {
                final double gust = i % 50 / 10.0;
                first.setWind(gust, -gust);
                second.setWind(gust, -gust);
                first.update(STEP);
                second.update(STEP);
                calm.update(STEP);
                assertEquals(first.getCount(), calm.getCount());
            }
            first.render(commands, 1.0, 0.0, 0.0, 1.0);
            final int count = commands.size();
            assertEquals(first.getCount(), count);
            second.render(commands, 1.0, 0.0, 0.0, 1.0);
            final RenderCommand other = new RenderCommand();
            for (int i = 0; i < count; i++)
            {
                commands.readEntry(i, command);
                commands.readEntry(count + i, other);
                assertEquals(command.getX(), other.getX());
                assertEquals(command.getY(), other.getY());
            }
        }
    }

    /**
     * A value outside its range is refused and changes nothing; a closed emitter refuses every change.
     */
    @Test
    void testRefusals()
    {
        final ParticleEmitter emitter = create(resting().build());
        assertThrows(IllegalArgumentException.class, () -> emitter.setWind(Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class, () -> emitter.setWind(0.0, Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> emitter.setRateScale(-0.5));
        assertThrows(IllegalArgumentException.class, () -> emitter.setRateScale(Double.NaN));
        assertEquals(0.0, emitter.getWindX(), EPSILON);
        assertEquals(0.0, emitter.getWindY(), EPSILON);
        assertEquals(1.0, emitter.getRateScale(), EPSILON);

        emitter.close();
        assertThrows(IllegalStateException.class, () -> emitter.setWind(0.0, 0.0));
        assertThrows(IllegalStateException.class, () -> emitter.setRateScale(1.0));
    }

    /**
     * Changing the wind and the scale at every step, and drawing aligned images, allocates nothing.
     */
    @Test
    void testNoAllocation()
    {
        final ParticleDefinition definition = new ParticleDefinitionBuilder().rate(60.0)
                                                                             .life(new ParticleRange(0.2, 0.8))
                                                                             .drag(3.0)
                                                                             .aligned(true)
                                                                             .build();
        try (ParticleEmitter emitter = create(definition))
        {
            emitter.start();
            final long allocated = AllocationMeasure.steadyState(() ->
            {
                for (int i = 0; i < 200; i++)
                {
                    emitter.setWind(i % 7, -i % 5);
                    emitter.setRateScale(i % 3);
                    emitter.update(STEP);
                    commands.clear();
                    emitter.render(commands, 32.0, 160.0, 90.0, 0.5);
                }
            }, 1024L);
            assertTrue(allocated < 1024L, () -> "Allocated bytes: " + allocated);
        }
    }
}
