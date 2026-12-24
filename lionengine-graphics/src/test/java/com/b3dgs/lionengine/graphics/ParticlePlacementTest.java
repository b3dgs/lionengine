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

import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the calls that place particles from outside: the velocity of a {@link ParticleEmitter}, the burst in a
 * rectangle, the particles kept inside a rectangle and the reach of an image (REQ-PART-010, ADR-0510).
 */
final class ParticlePlacementTest
{
    /** Tolerance of the values written as {@code float}. */
    private static final float FLOAT_EPSILON = 1.0E-4F;
    /** Capacity of the emitters. */
    private static final int CAPACITY = 256;

    /**
     * Returns a builder of particles that appear at rest and live {@code 100} s.
     *
     * @return The builder.
     */
    private static ParticleDefinitionBuilder resting()
    {
        return new ParticleDefinitionBuilder().speed(ParticleRange.of(0.0)).life(ParticleRange.of(100.0));
    }

    /** The backend: texture store and recorder. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(320, 180, CAPACITY);
    /** The entry read. */
    private final RenderCommand command = new RenderCommand();
    /** An emitter of particles at rest, whose definition has an area of its own. */
    private ParticleEmitter emitter;

    /**
     * Creates the test.
     */
    ParticlePlacementTest()
    {
        super();
    }

    /**
     * Creates the emitter.
     */
    @BeforeEach
    void prepare()
    {
        emitter = create(resting().area(ParticleArea.CIRCLE, 50.0, 50.0).build());
    }

    /**
     * Closes the emitter.
     */
    @AfterEach
    void clean()
    {
        emitter.close();
    }

    /**
     * Creates an emitter of white squares.
     *
     * @param definition The definition.
     * @return The emitter.
     */
    private ParticleEmitter create(ParticleDefinition definition)
    {
        return new ParticleEmitter(definition, CAPACITY, new RandomSource(42L), backend);
    }

    /**
     * Reads the entry of a particle, one pixel per meter.
     *
     * @param source The emitter.
     * @param index The index of the particle.
     * @param factor The presentation factor.
     */
    private void read(ParticleEmitter source, int index, double factor)
    {
        commands.clear();
        source.render(commands, 1.0, 0.0, 0.0, factor);
        commands.readEntry(index, command);
    }

    /**
     * The velocity is added to the one the definition draws, for the next particles only.
     */
    @Test
    void testVelocity()
    {
        final ParticleDefinition definition = resting().direction(0.0, 0.0).speed(ParticleRange.of(1.0)).build();
        try (ParticleEmitter moving = create(definition))
        {
            assertEquals(0.0, moving.getVelocityX());
            assertEquals(0.0, moving.getVelocityY());
            moving.burst(1);
            moving.setVelocity(2.0, -3.0);
            assertEquals(2.0, moving.getVelocityX());
            assertEquals(-3.0, moving.getVelocityY());
            moving.burst(1);
            moving.update(1.0);

            read(moving, 0, 1.0);
            assertEquals(1.0F, command.getX(), FLOAT_EPSILON);
            assertEquals(0.0F, command.getY(), FLOAT_EPSILON);
            read(moving, 1, 1.0);
            assertEquals(3.0F, command.getX(), FLOAT_EPSILON);
            assertEquals(3.0F, command.getY(), FLOAT_EPSILON);
        }
    }

    /**
     * A burst in a rectangle takes it instead of the area of the definition, all over it.
     */
    @Test
    void testBurstRectangle()
    {
        emitter.setPosition(10.0, 20.0);
        emitter.burst(200, 4.0, 2.0);

        assertEquals(200, emitter.getCount());
        int left = 0;
        int low = 0;
        for (int i = 0; i < 200; i++)
        {
            read(emitter, i, 1.0);
            assertEquals(10.0, command.getX(), 2.0 + FLOAT_EPSILON);
            assertEquals(-20.0, command.getY(), 1.0 + FLOAT_EPSILON);
            left += command.getX() < 10.0 ? 1 : 0;
            low += command.getY() > -20.0 ? 1 : 0;
        }
        assertTrue(left > 70 && left < 130, "Left: " + left);
        assertTrue(low > 70 && low < 130, "Low: " + low);

        emitter.burst(100, 0.0, 0.0);
        assertEquals(CAPACITY, emitter.getCount());
        assertEquals(44L, emitter.getDropped());
        read(emitter, 200, 1.0);
        assertEquals(10.0F, command.getX(), FLOAT_EPSILON);
        assertEquals(-20.0F, command.getY(), FLOAT_EPSILON);
    }

    /**
     * The particles inside a rectangle and on its edges stay, in their order, with their place before the last update;
     * the others are removed and not counted as dropped.
     */
    @Test
    void testKeepInside()
    {
        final ParticleDefinition definition = resting().direction(0.0, 0.0).speed(ParticleRange.of(1.0)).build();
        try (ParticleEmitter moving = create(definition))
        {
            for (int i = 0; i < 6; i++)
            {
                moving.setPosition(i, i % 2);
                moving.burst(1);
            }
            moving.update(1.0);

            moving.keepInside(2.0, 0.0, 5.0, 0.0);

            assertEquals(2, moving.getCount());
            assertEquals(0L, moving.getDropped());
            for (int i = 0; i < 2; i++)
            {
                read(moving, i, 1.0);
                assertEquals(3.0F + 2.0F * i, command.getX(), FLOAT_EPSILON);
                read(moving, i, 0.0);
                assertEquals(2.0F + 2.0F * i, command.getX(), FLOAT_EPSILON);
            }

            moving.keepInside(Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY, 3.0, Double.POSITIVE_INFINITY);
            assertEquals(1, moving.getCount());
            moving.keepInside(Double.NEGATIVE_INFINITY, 1.0, Double.POSITIVE_INFINITY, 2.0);
            assertEquals(0, moving.getCount());
        }
    }

    /**
     * The landings of the last update stay when their particles are removed.
     */
    @Test
    void testKeepInsideLandings()
    {
        final ParticleDefinition definition = resting().gravity(0.0, -10.0)
                                                       .ground(ParticleContact.STAY, 0, 0.0, 0.0)
                                                       .build();
        try (ParticleEmitter falling = create(definition))
        {
            falling.setGround(-1.0);
            falling.setPosition(3.0, 0.0);
            falling.burst(1);
            falling.update(1.0);
            falling.keepInside(0.0, -1.0, 2.0, 0.0);

            assertEquals(0, falling.getCount());
            assertEquals(1, falling.getLandingCount());
            assertEquals(3.0, falling.getLandingX(0));
        }
    }

    /**
     * The reach is half the diagonal of the image at the largest size.
     *
     * @param start The largest size at the start, in meters.
     * @param end The largest size at the end, in meters.
     * @param expected The reach, in meters.
     */
    @ParameterizedTest
    @CsvSource({"2.0, 1.0, 1.41421356", "0.5, 4.0, 2.82842712", "0.0, 0.0, 0.0"})
    void testReach(double start, double end, double expected)
    {
        final ParticleDefinition definition = resting().size(new ParticleRange(0.0, start), new ParticleRange(0.0, end))
                                                       .build();
        try (ParticleEmitter sized = create(definition))
        {
            assertEquals(expected, sized.getReach(), 1.0E-6);
        }
    }

    /**
     * The refused values.
     *
     * @return The calls.
     */
    private Stream<Executable> refusals()
    {
        return Stream.of(() -> emitter.setVelocity(Double.NaN, 0.0),
                         () -> emitter.setVelocity(0.0, Double.NEGATIVE_INFINITY),
                         () -> emitter.burst(-1, 1.0, 1.0),
                         () -> emitter.burst(1, -1.0, 1.0),
                         () -> emitter.burst(1, 1.0, Double.NaN),
                         () -> emitter.keepInside(1.0, 0.0, 0.0, 1.0),
                         () -> emitter.keepInside(0.0, 1.0, 1.0, 0.0),
                         () -> emitter.keepInside(Double.NaN, 0.0, 1.0, 1.0),
                         () -> emitter.keepInside(0.0, 0.0, 1.0, Double.NaN));
    }

    /**
     * Each value outside its range is refused and changes nothing.
     */
    @Test
    void testRefusals()
    {
        emitter.burst(2);
        refusals().forEach(call -> assertThrows(IllegalArgumentException.class, call));
        assertEquals(2, emitter.getCount());
        assertEquals(0.0, emitter.getVelocityX());
    }

    /**
     * A closed emitter refuses each call.
     */
    @Test
    void testClosed()
    {
        emitter.close();
        assertThrows(IllegalStateException.class, () -> emitter.setVelocity(0.0, 0.0));
        assertThrows(IllegalStateException.class, () -> emitter.burst(1, 1.0, 1.0));
        assertThrows(IllegalStateException.class, () -> emitter.keepInside(0.0, 0.0, 1.0, 1.0));
    }

    /**
     * Placing and removing particles allocates nothing.
     */
    @Test
    void testNoAllocation()
    {
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 200; i++)
            {
                emitter.setVelocity(i, -i);
                emitter.burst(8, 4.0, 2.0);
                emitter.keepInside(-1.0, -1.0, 1.0 + emitter.getReach(), 1.0);
                emitter.update(0.01);
            }
        }, 1024L);
        assertTrue(allocated < 1024L, () -> "Allocated bytes: " + allocated);
    }
}
