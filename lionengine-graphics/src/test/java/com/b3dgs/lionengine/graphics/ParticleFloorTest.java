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

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the floor of a {@link ParticleEmitter}: a slope and a hole, the particles stopped by it without a gap, those
 * that cross it with one, hidden for a way then shown again, their landings told once, the ground met besides the floor,
 * the numbers drawn and no allocation.
 */
final class ParticleFloorTest
{
    /** Seed of the random sources. */
    private static final long SEED = 42L;
    /** Seconds of a step: exact in binary, as the heights below. */
    private static final double STEP = 0.25;
    /** Capacity of the emitters. */
    private static final int CAPACITY = 100;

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
     * Returns a builder of particles that take the velocity of their emitter only and live {@code 100} s.
     *
     * @return The builder.
     */
    private static ParticleDefinitionBuilder still()
    {
        return falling().speed(ParticleRange.of(0.0));
    }

    /**
     * Returns a flat floor.
     *
     * @param height The height, in meters.
     * @return The floor.
     */
    private static ParticleFloor flat(double height)
    {
        return (x, fromY, toY) -> height <= fromY && height >= toY ? height : ParticleEmitter.NO_GROUND;
    }

    /**
     * Throws a particle at rest for its definition, with a velocity of its emitter.
     *
     * @param emitter The emitter.
     * @param x The horizontal place, in meters.
     * @param y The height, in meters.
     * @param velocityX The horizontal velocity, in meters per second.
     * @param velocityY The vertical velocity, in meters per second, Y up.
     */
    private static void launch(ParticleEmitter emitter, double x, double y, double velocityX, double velocityY)
    {
        emitter.setPosition(x, y);
        emitter.setVelocity(velocityX, velocityY);
        emitter.burst(1);
    }

    /** The backend: texture store and recorder. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(320, 180, CAPACITY);

    /**
     * Creates the test.
     */
    ParticleFloorTest()
    {
        super();
    }

    /**
     * Creates an emitter of white squares, two meters over the origin.
     *
     * @param definition The definition.
     * @return The emitter.
     */
    private ParticleEmitter create(ParticleDefinition definition)
    {
        final ParticleEmitter emitter = new ParticleEmitter(definition, CAPACITY, new RandomSource(SEED), backend);
        emitter.setPosition(0.0, 2.0);
        return emitter;
    }

    /**
     * Returns the number of particles drawn.
     *
     * @param emitter The emitter.
     * @return The number of entries.
     */
    private int drawn(ParticleEmitter emitter)
    {
        commands.clear();
        emitter.render(commands, 1.0, 0.0, 0.0, 1.0);
        return commands.size();
    }

    /**
     * Updates an emitter several times and counts the landings.
     *
     * @param emitter The emitter.
     * @param steps The number of steps.
     * @return The landings of all the steps.
     */
    private static int run(ParticleEmitter emitter, int steps)
    {
        int landings = 0;
        for (int i = 0; i < steps; i++)
        {
            emitter.update(STEP);
            landings += emitter.getLandingCount();
        }
        return landings;
    }

    /**
     * A particle that crosses the floor lands once, goes on hidden for the way of the gap, then is shown again.
     */
    @Test
    void testCross()
    {
        try (ParticleEmitter emitter = create(falling().build()))
        {
            emitter.setFloor(flat(1.0));
            emitter.setFloorGap(ParticleRange.of(0.5));
            emitter.burst(1);
            assertEquals(0, run(emitter, 3));
            assertEquals(1, drawn(emitter));
            assertEquals(Double.POSITIVE_INFINITY, emitter.getParticles().getWay(0));

            // It ends this step on the floor, and the next one starts there without crossing it again.
            assertEquals(1, run(emitter, 1));
            assertEquals(0.0, emitter.getLandingX(0), 1.0E-9);
            assertEquals(1.0, emitter.getLandingY(0));
            assertEquals(-0.5, emitter.getParticles().getWay(0));
            assertEquals(0, drawn(emitter));
            assertEquals(1, emitter.getCount());
            assertEquals(0, run(emitter, 1));
            assertEquals(-0.25, emitter.getParticles().getWay(0), 1.0E-9);
            assertEquals(0, drawn(emitter));

            assertEquals(0, run(emitter, 1));
            assertEquals(0.0, emitter.getParticles().getWay(0), 1.0E-9);
            assertEquals(0, run(emitter, 1));
            assertEquals(0.25, emitter.getParticles().getWay(0), 1.0E-9);
            assertEquals(1, drawn(emitter));
        }
    }

    /**
     * The hidden way starts at the floor, not at the end of the step, and a gap of nothing hides nothing: the particle
     * is told once in the step all the same.
     */
    @Test
    void testCrossInsideStep()
    {
        try (ParticleEmitter emitter = create(falling().build()))
        {
            emitter.setFloor(flat(1.75));
            emitter.setFloorGap(ParticleRange.of(2.0));
            emitter.burst(1);
            emitter.update(1.0);
            assertEquals(-1.25, emitter.getParticles().getWay(0), 1.0E-9);

            emitter.clear();
            emitter.setFloorGap(ParticleRange.of(0.0));
            emitter.setGround(1.5);
            emitter.burst(1);
            emitter.update(1.0);
            assertEquals(1, emitter.getLandingCount());
            assertEquals(1.75, emitter.getLandingY(0));
            assertEquals(0, emitter.getCount());
        }
    }

    /**
     * On a slope, each particle lands at the height of its place.
     */
    @Test
    void testSlope()
    {
        try (ParticleEmitter emitter = create(falling().build()))
        {
            emitter.setFloor((x, fromY, toY) -> flat(x * 0.5).cross(x, fromY, toY));
            emitter.setFloorGap(new ParticleRange(0.5, 1.0));
            emitter.burst(CAPACITY, 2.0, 0.0);
            int landings = 0;
            for (int step = 0; step < 12; step++)
            {
                emitter.update(STEP);
                for (int i = 0; i < emitter.getLandingCount(); i++)
                {
                    assertEquals(emitter.getLandingX(i) * 0.5, emitter.getLandingY(i), 1.0E-9);
                    landings++;
                }
            }
            assertEquals(CAPACITY, landings);
        }
    }

    /**
     * A particle blown into a slope that rises over it lands where its step started, on the slope.
     */
    @Test
    void testRisingSlope()
    {
        try (ParticleEmitter emitter = create(still().build()))
        {
            emitter.setFloor((x, fromY, toY) -> x * 0.5);
            launch(emitter, 1.0, 0.55, 10.0, -1.0);
            emitter.update(0.1);
            assertEquals(1, emitter.getLandingCount());
            assertEquals(1.0, emitter.getLandingX(0));
            assertEquals(0.5, emitter.getLandingY(0));
            assertEquals(0, emitter.getCount());
        }
    }

    /**
     * Rain blown up a slope of 45 degrees, its fall faster than the wind: every drop lands on the slope and stays there.
     */
    @Test
    void testRainUpSlope()
    {
        final ParticleDefinition stay = still().ground(ParticleContact.STAY, 0, 0.5, 0.5).build();
        try (ParticleEmitter emitter = create(stay))
        {
            emitter.setFloor((x, fromY, toY) -> flat(x).cross(x, fromY, toY));
            emitter.setPosition(0.0, 6.0);
            emitter.setVelocity(9.0, -10.0);
            emitter.burst(CAPACITY, 8.0, 2.0);
            int landings = 0;
            for (int step = 0; step < 120; step++)
            {
                emitter.update(1.0 / 60.0);
                for (int i = 0; i < emitter.getLandingCount(); i++)
                {
                    assertEquals(emitter.getLandingX(i), emitter.getLandingY(i));
                    landings++;
                }
            }
            assertEquals(CAPACITY, landings);
            emitter.render(commands, 1.0, 0.0, 0.0, 1.0);
            final RenderCommand command = new RenderCommand();
            for (int i = 0; i < CAPACITY; i++)
            {
                commands.readEntry(i, command);
                assertEquals(command.getX(), -command.getY());
            }
        }
    }

    /**
     * What stays over the floor, or passes under one that does not rise over it, does not land: a descending slope, an
     * edge left sideways, a bridge overhead, and a wall higher than the sideways move.
     *
     * @param name The floor.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "descending", "edge", "bridge", "wall"
    })
    void testSidewaysNotMet(String name)
    {
        final ParticleFloor floor = switch (name)
        {
            case "descending" -> (x, fromY, toY) -> -x * 0.5;
            case "edge" -> (x, fromY, toY) -> x > 1.5 ? -5.0 : -0.5;
            case "bridge" -> (x, fromY, toY) -> flat(2.0).cross(x, fromY, toY);
            default -> (x, fromY, toY) -> x > 1.5 ? 3.0 : -0.5;
        };
        try (ParticleEmitter emitter = create(still().build()))
        {
            emitter.setFloor(floor);
            launch(emitter, 1.0, -0.45, 10.0, -1.0);
            emitter.update(0.1);
            assertEquals(0, emitter.getLandingCount());
            assertEquals(1, emitter.getCount());
        }
    }

    /**
     * The floor is asked at the end of the step, then at its start if the particle moved sideways, then above it at the
     * end if the start met one; a vertical fall asks once.
     */
    @Test
    void testCalls()
    {
        final StringBuilder calls = new StringBuilder();
        try (ParticleEmitter emitter = create(still().build()))
        {
            emitter.setFloor((x, fromY, toY) ->
            {
                calls.append(x).append(' ').append(fromY).append(' ').append(toY).append(';');
                return x > 1.0 ? 4.0 : 1.75;
            });
            launch(emitter, 1.0, 2.0, 2.0, -0.5);
            emitter.update(1.0);
            assertEquals("3.0 2.0 1.5;1.0 2.0 1.5;3.0 4.0 2.0;", calls.toString());
            assertEquals(1, emitter.getLandingCount());

            calls.setLength(0);
            launch(emitter, 1.0, 3.0, 0.0, -0.5);
            emitter.update(1.0);
            assertEquals("1.0 3.0 2.5;", calls.toString());
        }
    }

    /**
     * With a gap, a particle blown into a slope is told on it once, and its hidden way starts there; hidden, it goes on
     * under the slope untold.
     */
    @Test
    void testCrossRisingSlope()
    {
        try (ParticleEmitter emitter = create(still().build()))
        {
            emitter.setFloor((x, fromY, toY) -> x);
            emitter.setFloorGap(ParticleRange.of(20.0));
            launch(emitter, 0.0, 2.0, 3.0, -4.0);
            emitter.update(1.0);
            assertEquals(1, emitter.getLandingCount());
            assertEquals(0.0, emitter.getLandingX(0));
            assertEquals(0.0, emitter.getLandingY(0));
            assertEquals(-17.5, emitter.getParticles().getWay(0), 1.0E-9);
            emitter.update(1.0);
            assertEquals(0, emitter.getLandingCount());
            assertEquals(-12.5, emitter.getParticles().getWay(0), 1.0E-9);
        }
    }

    /**
     * On a rising slope, a particle whose bounce goes up faster than the slope bounces from it and lands on it.
     */
    @Test
    void testBounceOnRisingSlope()
    {
        final ParticleDefinition bouncing = still().gravity(0.0, -10.0)
                                                   .ground(ParticleContact.STAY, 1, 0.5, 0.5)
                                                   .build();
        try (ParticleEmitter emitter = create(bouncing))
        {
            emitter.setFloor((x, fromY, toY) -> flat(x * 0.5).cross(x, fromY, toY));
            launch(emitter, 0.0, 3.0, 1.0, 0.0);
            int landings = 0;
            for (int step = 0; step < 180; step++)
            {
                emitter.update(1.0 / 60.0);
                for (int i = 0; i < emitter.getLandingCount(); i++)
                {
                    assertEquals(emitter.getLandingX(i) * 0.5, emitter.getLandingY(i), 1.0E-9);
                    // Farther than the first contact, about 0.75 m: it went on after its bounce.
                    assertTrue(emitter.getLandingX(i) > 0.9, "Landing " + emitter.getLandingX(i));
                    landings++;
                }
            }
            assertEquals(1, landings);
        }
    }

    /**
     * Through a hole of the floor, particles go on, seen, as if there were none.
     */
    @Test
    void testHole()
    {
        try (ParticleEmitter emitter = create(falling().build()))
        {
            final ParticleFloor floor = flat(1.0);
            emitter.setFloor((x, fromY, toY) -> x > 5.0 ? ParticleEmitter.NO_GROUND : floor.cross(x, fromY, toY));
            emitter.setFloorGap(ParticleRange.of(10.0));
            emitter.burst(1);
            emitter.setPosition(10.0, 2.0);
            emitter.burst(1);
            assertEquals(1, run(emitter, 5));
            assertEquals(1, drawn(emitter));
            assertTrue(emitter.getParticles().getWay(0) < 0.0);
            assertEquals(Double.POSITIVE_INFINITY, emitter.getParticles().getWay(1));

            // The first one removed, the way of the second follows it.
            emitter.keepInside(5.0, Double.NEGATIVE_INFINITY, 15.0, 5.0);
            assertEquals(Double.POSITIVE_INFINITY, emitter.getParticles().getWay(0));
        }
    }

    /**
     * Under a floor that was crossed, a particle shown again lands on the ground; one still hidden dies there untold.
     */
    @Test
    void testGroundUnderFloor()
    {
        try (ParticleEmitter emitter = create(falling().build()))
        {
            emitter.setFloor(flat(1.0));
            emitter.setGround(0.0);
            emitter.setFloorGap(ParticleRange.of(0.5));
            emitter.burst(1);
            assertEquals(1, run(emitter, 7));
            assertEquals(1, run(emitter, 1));
            assertEquals(0.0, emitter.getLandingY(0));
            assertEquals(0, emitter.getCount());

            emitter.setFloorGap(ParticleRange.of(5.0));
            emitter.burst(1);
            assertEquals(1, run(emitter, 7));
            assertEquals(1, emitter.getCount());
            assertEquals(0, run(emitter, 1));
            assertEquals(0, emitter.getCount());
        }
    }

    /**
     * A floor under the ground is never met, and one at its height gives way to it.
     */
    @Test
    void testFloorUnderGround()
    {
        try (ParticleEmitter emitter = create(falling().build()))
        {
            emitter.setFloor(flat(1.0));
            emitter.setFloorGap(ParticleRange.of(5.0));
            emitter.setGround(1.0);
            emitter.burst(1);
            assertEquals(1, run(emitter, 5));
            assertEquals(0, emitter.getCount());
        }
    }

    /**
     * Without a gap, the contact of the definition applies on the floor as on the ground.
     */
    @Test
    void testContact()
    {
        final ParticleDefinition stay = falling().ground(ParticleContact.STAY, 1, 0.5, 0.5).build();
        try (ParticleEmitter dies = create(falling().build());
             ParticleEmitter stays = create(stay))
        {
            dies.setFloor(flat(1.0));
            dies.burst(1);
            assertEquals(1, run(dies, 4));
            assertEquals(1.0, dies.getLandingY(0));
            assertEquals(0, dies.getCount());

            stays.setFloor(flat(0.875));
            stays.burst(1);
            assertEquals(0, run(stays, 5));
            assertEquals(0.5, stays.getParticles().getVelocityY(0));
            assertEquals(0, run(stays, 3));
            assertEquals(1, stays.getCount());
        }
    }

    /**
     * A particle that a bounce left on the floor meets it again, instead of falling through it.
     */
    @Test
    void testRestAfterBounce()
    {
        final ParticleDefinition dead = falling().gravity(0.0, -1.0)
                                                 .ground(ParticleContact.STAY, 1, 0.0, 0.5)
                                                 .build();
        try (ParticleEmitter emitter = create(dead))
        {
            emitter.setFloor(flat(1.0));
            emitter.burst(1);
            assertEquals(1, run(emitter, 20));
            commands.clear();
            emitter.render(commands, 1.0, 0.0, 0.0, 1.0);
            final RenderCommand command = new RenderCommand();
            commands.readEntry(0, command);
            assertEquals(-1.0F, command.getY());
        }
    }

    /**
     * A hidden particle that crosses another floor is not told, and stays hidden for the longest of its two ways.
     */
    @Test
    void testCrossHidden()
    {
        try (ParticleEmitter emitter = create(falling().build()))
        {
            emitter.setFloor(flat(1.0));
            emitter.setFloorGap(ParticleRange.of(3.0));
            emitter.burst(1);
            assertEquals(1, run(emitter, 4));
            emitter.setFloor(flat(0.75));
            emitter.setFloorGap(ParticleRange.of(1.0));
            assertEquals(0, run(emitter, 1));
            assertEquals(-2.75, emitter.getParticles().getWay(0), 1.0E-9);
            emitter.setFloor(flat(0.5));
            emitter.setFloorGap(ParticleRange.of(4.0));
            assertEquals(0, run(emitter, 1));
            assertEquals(-4.0, emitter.getParticles().getWay(0), 1.0E-9);

            // Without floor any more, it goes on hidden until the end of its way.
            emitter.setFloor(null);
            emitter.setFloorGap(null);
            run(emitter, 15);
            assertEquals(0, drawn(emitter));
            run(emitter, 2);
            assertEquals(1, drawn(emitter));
        }
    }

    /**
     * A height outside the way of the particle is no floor, and a particle that goes up is not asked for.
     *
     * @param height The height given.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, 3.0, 1.0
    })
    void testOutside(double height)
    {
        final ParticleDefinition rising = falling().direction(90.0, 0.0).build();
        try (ParticleEmitter emitter = create(falling().build());
             ParticleEmitter up = create(rising))
        {
            emitter.setFloor((x, fromY, toY) -> height);
            emitter.burst(1);
            assertEquals(0, run(emitter, 1));
            assertEquals(1, emitter.getCount());

            up.setFloor((x, fromY, toY) -> fromY);
            up.burst(1);
            assertEquals(0, run(up, 1));
            assertEquals(1, up.getCount());
        }
    }

    /**
     * The gap draws one number by crossing, and none before.
     */
    @Test
    void testNumbersDrawn()
    {
        final RandomSource random = new RandomSource(SEED);
        final RandomSource expected = new RandomSource(SEED);
        final ParticleDefinition definition = falling().build();
        try (ParticleEmitter emitter = new ParticleEmitter(definition, 1, random, backend);
             ParticleEmitter same = new ParticleEmitter(definition, 1, expected, backend))
        {
            emitter.setFloor(flat(-1.0));
            emitter.setFloorGap(new ParticleRange(1.0, 2.0));
            emitter.burst(1);
            same.burst(1);
            emitter.update(0.5);
            same.update(0.5);
            emitter.update(0.5);
            final double way = 1.0 + expected.nextDouble();
            assertEquals(-way, emitter.getParticles().getWay(0));
            assertEquals(expected.nextLong(), random.nextLong());
        }
    }

    /**
     * A gap under {@code 0} and any change after the close are refused.
     */
    @Test
    void testRefused()
    {
        final ParticleEmitter emitter = create(falling().build());
        final ParticleRange negative = new ParticleRange(-0.5, 1.0);
        final ParticleRange gap = ParticleRange.of(1.0);
        final ParticleFloor floor = flat(0.0);
        assertThrows(IllegalArgumentException.class, () -> emitter.setFloorGap(negative));
        emitter.close();
        assertThrows(IllegalStateException.class, () -> emitter.setFloor(floor));
        assertThrows(IllegalStateException.class, () -> emitter.setFloorGap(gap));
    }

    /**
     * Particles that cross a floor, are hidden, shown again and drawn allocate nothing.
     */
    @Test
    void testNoAllocation()
    {
        final ParticleDefinition definition = falling().life(new ParticleRange(1.0, 3.0)).rate(30.0).build();
        final ParticlePainter painter = (buffer, emitter, index, x, y) -> buffer.add(1, 0, 0, 1, 1)
                                                                              .position((float) x, (float) y);
        try (ParticleEmitter emitter = create(definition))
        {
            // Blown up a slope: the three questions are asked.
            emitter.setFloor((x, fromY, toY) -> x);
            emitter.setVelocity(0.75, 0.0);
            emitter.setFloorGap(new ParticleRange(0.25, 0.75));
            emitter.start();
            final long allocated = AllocationMeasure.steadyState(() ->
            {
                for (int i = 0; i < 1000; i++)
                {
                    commands.clear();
                    emitter.update(1.0 / 60.0);
                    emitter.render(commands, 16.0, 160.0, 90.0, 0.5, painter);
                }
            }, 1024L);

            assertTrue(allocated < 1024L, () -> "Allocated bytes: " + allocated);
        }
    }
}
