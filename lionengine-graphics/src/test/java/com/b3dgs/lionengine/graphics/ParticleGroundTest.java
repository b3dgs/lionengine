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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the ground of a {@link ParticleEmitter}: the particles that die, stay or bounce, where they land, those born
 * under it, the landings read by index, the ground and the definition that change, the same particles for the same seed
 * and no allocation (REQ-PART-006, ADR-0508). The ground with a depth is in {@link ParticleGroundDepthTest}.
 */
final class ParticleGroundTest
{
    /** Seed of the random source. */
    private static final long SEED = 42L;
    /** Tolerance of the values. */
    private static final double EPSILON = 1.0E-9;
    /** Tolerance of the values written as {@code float}. */
    private static final float FLOAT_EPSILON = 1.0E-4F;
    /** Diagonal down to the right, in degrees. */
    private static final double DOWN_RIGHT = -45.0;
    /** Speed of one meter per second on each axis of a diagonal. */
    private static final double DIAGONAL = Math.sqrt(2.0);

    /**
     * Returns a builder of particles that go down to the right, at {@code 1} m/s on each axis, and live {@code 100} s.
     *
     * @return The builder.
     */
    private static ParticleDefinitionBuilder falling()
    {
        return new ParticleDefinitionBuilder().direction(DOWN_RIGHT, 0.0)
                                              .speed(ParticleRange.of(DIAGONAL))
                                              .life(ParticleRange.of(100.0));
    }

    /** The backend: texture store and recorder. */
    private RecordingBackend backend;
    /** The commands. */
    private CommandBuffer commands;
    /** The entry read. */
    private RenderCommand command;

    /**
     * Creates the test.
     */
    ParticleGroundTest()
    {
        super();
    }

    /**
     * Creates the backend and the commands.
     */
    @BeforeEach
    void prepare()
    {
        backend = new RecordingBackend();
        commands = new CommandBuffer(320, 180, 8);
        command = new RenderCommand();
    }

    /**
     * Checks that every texture created was released.
     */
    @AfterEach
    void check()
    {
        assertFalse(backend.isAlive(1));
    }

    /**
     * Creates an emitter of white squares, one meter over the origin.
     *
     * @param definition The definition.
     * @return The emitter.
     */
    private ParticleEmitter create(ParticleDefinition definition)
    {
        final ParticleEmitter emitter = new ParticleEmitter(definition, 8, new RandomSource(SEED), backend);
        emitter.setPosition(0.0, 1.0);
        return emitter;
    }

    /**
     * Reads the entry of a particle, drawn at one pixel per meter where the last update left it.
     *
     * @param emitter The emitter.
     * @param index The index of the particle.
     * @param factor The presentation factor.
     */
    private void read(ParticleEmitter emitter, int index, double factor)
    {
        commands.clear();
        emitter.render(commands, 1.0, 0.0, 0.0, factor);
        commands.readEntry(index, command);
    }

    /**
     * Checks where a particle is.
     *
     * @param emitter The emitter.
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     */
    private void assertPlace(ParticleEmitter emitter, double x, double y)
    {
        read(emitter, 0, 1.0);
        assertEquals((float) x, command.getX(), FLOAT_EPSILON);
        assertEquals((float) -y, command.getY(), FLOAT_EPSILON);
    }

    /**
     * Without a ground, whatever the definition says, a particle falls for ever.
     */
    @Test
    void testNoGround()
    {
        try (ParticleEmitter emitter = create(falling().build()))
        {
            assertEquals(ParticleEmitter.NO_GROUND, emitter.getGround());
            emitter.burst(1);
            emitter.update(3.0);

            assertPlace(emitter, 3.0, -2.0);
            assertEquals(0, emitter.getLandingCount());

            emitter.setGround(-3.0);
            assertEquals(-3.0, emitter.getGround());
            emitter.setGround(ParticleEmitter.NO_GROUND);
            emitter.update(2.0);
            assertEquals(1, emitter.getCount());
            assertPlace(emitter, 5.0, -4.0);
        }
    }

    /**
     * A particle dies in the update in which it reaches the ground, by default, and the place where it met it is read
     * until the next update.
     */
    @Test
    void testDie()
    {
        try (ParticleEmitter emitter = create(falling().build()))
        {
            emitter.setGround(0.0);
            emitter.burst(1);
            emitter.update(0.75);
            assertEquals(1, emitter.getCount());
            assertEquals(0, emitter.getLandingCount());

            emitter.update(0.75);
            assertEquals(0, emitter.getCount());
            assertEquals(1, emitter.getLandingCount());
            assertEquals(1.0, emitter.getLandingX(0), EPSILON);
            assertEquals(0.0, emitter.getLandingY(0));

            emitter.update(0.0);
            assertEquals(0, emitter.getLandingCount());
        }
    }

    /**
     * A particle that stays rests where it met the ground, with the angle it had, whatever its gravity and its spin,
     * until its life ends; it lands once.
     */
    @Test
    void testStay()
    {
        final ParticleDefinition definition = falling().life(ParticleRange.of(4.0))
                                                       .rotation(ParticleRange.of(10.0), ParticleRange.of(90.0))
                                                       .ground(ParticleContact.STAY, 0, 0.5, 0.5)
                                                       .build();
        try (ParticleEmitter emitter = create(definition))
        {
            emitter.setGround(0.5);
            emitter.burst(1);
            emitter.update(1.0);

            assertEquals(1, emitter.getLandingCount());
            assertPlace(emitter, 0.5, 0.5);
            assertEquals(55.0F, command.getRotation(), FLOAT_EPSILON);
            read(emitter, 0, 0.0);
            assertEquals(-1.0F, command.getY(), FLOAT_EPSILON);

            emitter.update(1.0);
            assertEquals(0, emitter.getLandingCount());
            assertPlace(emitter, 0.5, 0.5);
            read(emitter, 0, 0.0);
            assertEquals(-0.5F, command.getY(), FLOAT_EPSILON);
            assertEquals(55.0F, command.getRotation(), FLOAT_EPSILON);

            emitter.setGround(-5.0);
            emitter.update(1.0);
            assertPlace(emitter, 0.5, 0.5);
            emitter.update(1.0);
            assertEquals(0, emitter.getCount());
            assertEquals(0, emitter.getLandingCount());
        }
    }

    /**
     * A bounce ends its update on the ground, gives back the restitution of the speed upwards and takes the friction of
     * the speed along the ground and of the spin from the next update; it is not a landing. The particle lands at its
     * next contact.
     */
    @Test
    void testBounce()
    {
        final ParticleDefinition definition = falling().gravity(0.0, -1.0)
                                                       .rotation(ParticleRange.of(0.0), ParticleRange.of(80.0))
                                                       .ground(ParticleContact.STAY, 1, 0.5, 0.25)
                                                       .build();
        try (ParticleEmitter emitter = create(definition))
        {
            emitter.setGround(0.0);
            emitter.burst(1);
            emitter.update(1.0);

            assertEquals(0, emitter.getLandingCount());
            assertPlace(emitter, 0.5, 0.0);
            assertEquals(40.0F, command.getRotation(), FLOAT_EPSILON);

            emitter.update(0.5);
            assertEquals(0, emitter.getLandingCount());
            assertPlace(emitter, 0.5 + 0.375, 0.25);
            assertEquals(70.0F, command.getRotation(), FLOAT_EPSILON);

            emitter.update(1.0);
            assertEquals(1, emitter.getLandingCount());
            assertEquals(0.875 + 0.375, emitter.getLandingX(0), EPSILON);
            emitter.update(1.0);
            assertPlace(emitter, 1.25, 0.0);
        }
    }

    /**
     * The bounces are counted by particle, and a particle that dies may bounce first.
     */
    @Test
    void testBouncesThenDie()
    {
        final ParticleDefinition definition = falling().gravity(0.0, -10.0)
                                                       .ground(ParticleContact.DIE, 2, 1.0, 0.0)
                                                       .build();
        try (ParticleEmitter emitter = create(definition))
        {
            emitter.setGround(0.0);
            emitter.burst(1);
            int contacts = 0;
            int steps = 0;
            while (emitter.getCount() > 0 && steps < 1000)
            {
                emitter.update(0.01);
                steps++;
                if (emitter.getCount() > 0)
                {
                    read(emitter, 0, 1.0);
                    contacts += command.getY() == 0.0F ? 1 : 0;
                }
            }

            assertEquals(2, contacts);
            assertEquals(1, emitter.getLandingCount());
        }
    }

    /**
     * A particle under the ground goes up freely through it, and is put on it by the first update in which it goes
     * down.
     */
    @Test
    void testBornUnder()
    {
        final ParticleDefinitionBuilder builder = falling().ground(ParticleContact.STAY, 0, 0.5, 0.5);
        try (ParticleEmitter emitter = create(builder.build()))
        {
            emitter.setGround(2.0);
            emitter.burst(1);
            emitter.update(0.0);
            assertEquals(0, emitter.getLandingCount());
            assertPlace(emitter, 0.0, 1.0);
            emitter.update(0.5);

            assertEquals(1, emitter.getLandingCount());
            assertPlace(emitter, 0.0, 2.0);
        }
        try (ParticleEmitter emitter = create(builder.direction(90.0, 0.0).build()))
        {
            emitter.setGround(2.0);
            emitter.burst(1);
            emitter.update(0.5);
            emitter.update(0.5);

            assertEquals(0, emitter.getLandingCount());
            assertPlace(emitter, 0.0, 1.0 + DIAGONAL);
        }
    }

    /**
     * The landings of an update are read in the order of the particles, and the removals keep the order of the others.
     */
    @Test
    void testLandings()
    {
        try (ParticleEmitter emitter = create(falling().build()))
        {
            emitter.setGround(0.0);
            emitter.burst(1);
            emitter.setPosition(10.0, 9.0);
            emitter.burst(1);
            emitter.setPosition(20.0, 0.5);
            emitter.burst(1);
            emitter.update(1.5);

            assertEquals(2, emitter.getLandingCount());
            assertEquals(1.0, emitter.getLandingX(0), EPSILON);
            assertEquals(20.5, emitter.getLandingX(1), EPSILON);
            assertThrows(IndexOutOfBoundsException.class, () -> emitter.getLandingX(-1));
            assertThrows(IndexOutOfBoundsException.class, () -> emitter.getLandingX(2));
            assertEquals(1, emitter.getCount());
            assertPlace(emitter, 11.5, 7.5);

            emitter.burst(1);
            assertEquals(2, emitter.getLandingCount());
            emitter.clear();
            assertEquals(0, emitter.getLandingCount());
        }
        final ParticleEmitter closed = create(falling().build());
        closed.setGround(0.5);
        closed.burst(1);
        closed.update(1.0);
        assertEquals(1, closed.getLandingCount());
        closed.close();
        assertEquals(0, closed.getLandingCount());
    }

    /**
     * A place of the pool taken again after a landing holds a particle that did not land.
     */
    @Test
    void testPlaceTakenAgain()
    {
        final ParticleDefinition definition = falling().life(ParticleRange.of(1.5))
                                                       .ground(ParticleContact.STAY, 0, 0.5, 0.5)
                                                       .build();
        try (ParticleEmitter emitter = create(definition))
        {
            emitter.setGround(0.0);
            emitter.burst(1);
            emitter.update(1.0);
            assertEquals(1, emitter.getLandingCount());
            emitter.update(0.5);
            assertEquals(0, emitter.getCount());

            emitter.burst(1);
            emitter.update(0.5);
            assertPlace(emitter, 0.5, 0.5);
        }
    }

    /**
     * A new definition gives the contacts of the particles alive, and those that landed stay.
     */
    @Test
    void testNewDefinition()
    {
        final ParticleDefinition stay = falling().ground(ParticleContact.STAY, 0, 0.5, 0.5).build();
        final ParticleDefinition bounce = falling().ground(ParticleContact.DIE, 1, 1.0, 0.0).build();
        try (ParticleEmitter emitter = create(stay))
        {
            emitter.setGround(0.0);
            emitter.setTint(0xFF808080);
            emitter.burst(1);
            emitter.update(1.0);
            emitter.setPosition(5.0, 1.0);
            emitter.burst(1);
            emitter.setDefinition(bounce);
            assertEquals(0.0, emitter.getGround());
            assertEquals(0xFF808080, emitter.getTint());
            emitter.update(1.0);
            emitter.update(0.5);

            assertEquals(2, emitter.getCount());
            assertPlace(emitter, 1.0, 0.0);
            read(emitter, 1, 1.0);
            assertEquals(6.5F, command.getX(), FLOAT_EPSILON);
            assertEquals(-0.5F, command.getY(), FLOAT_EPSILON);
        }
    }

    /**
     * A height that is neither finite nor the one of no ground is refused, and changes nothing.
     *
     * @param height The height.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        Double.NaN, Double.POSITIVE_INFINITY
    })
    void testGroundRefused(double height)
    {
        try (ParticleEmitter emitter = create(falling().build()))
        {
            emitter.setGround(1.0);
            assertThrows(IllegalArgumentException.class, () -> emitter.setGround(height));
            assertEquals(1.0, emitter.getGround());
        }
    }

    /**
     * Returns a definition whose particles bounce and land at every moment.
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

    /**
     * The same seed and the same calls give the same particles and the same landings, bit for bit; the ground draws no
     * number, so that the particles of an emitter that has one are born as those of an emitter that has none.
     */
    @Test
    void testSameSeedSameLandings()
    {
        final RandomSource random = new RandomSource(SEED);
        final RandomSource otherRandom = new RandomSource(SEED);
        final RandomSource freeRandom = new RandomSource(SEED);
        try (ParticleEmitter first = new ParticleEmitter(splinters(), 256, random, backend);
             ParticleEmitter second = new ParticleEmitter(splinters(), 256, otherRandom, backend);
             ParticleEmitter free = new ParticleEmitter(splinters(), 256, freeRandom, backend))
        {
            first.setGround(-0.5);
            second.setGround(-0.5);
            first.start();
            second.start();
            free.start();
            int landings = 0;
            for (int step = 0; step < 120; step++)
            {
                first.update(1.0 / 60.0);
                second.update(1.0 / 60.0);
                free.update(1.0 / 60.0);
                assertEquals(first.getLandingCount(), second.getLandingCount());
                for (int i = 0; i < first.getLandingCount(); i++)
                {
                    assertEquals(first.getLandingX(i), second.getLandingX(i));
                    landings++;
                }
            }
            assertTrue(landings > 0);
            assertEquals(free.getCount(), first.getCount());
            assertEquals(freeRandom.nextLong(), random.nextLong());
        }
    }

    /**
     * Particles that bounce, land and are drawn under a tint that changes at each frame allocate nothing.
     */
    @Test
    void testNoAllocation()
    {
        try (ParticleEmitter emitter = new ParticleEmitter(splinters(), 256, new RandomSource(SEED), backend))
        {
            emitter.start();
            final double[] marks = new double[1];
            final long allocated = AllocationMeasure.steadyState(() ->
            {
                for (int i = 0; i < 1000; i++)
                {
                    commands.clear();
                    emitter.setGround(i % 2 == 0 ? -0.5 : -0.25);
                    emitter.setTint(0xFF000000 | i);
                    emitter.update(1.0 / 60.0);
                    for (int landing = 0; landing < emitter.getLandingCount(); landing++)
                    {
                        marks[0] += emitter.getLandingX(landing);
                    }
                    emitter.render(commands, 16.0, 160.0, 90.0, 0.5);
                }
            }, 1024L);

            assertTrue(allocated < 1024L, () -> "Allocated bytes: " + allocated);
        }
    }
}
