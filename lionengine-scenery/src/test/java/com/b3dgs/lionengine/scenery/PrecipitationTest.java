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
package com.b3dgs.lionengine.scenery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.graphics.ParticleDefinition;
import com.b3dgs.lionengine.graphics.ParticleDefinitionBuilder;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleRange;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link Precipitation}: the same density everywhere in a view, at two zooms, under the wind and its gusts,
 * while the view moves and grows; nothing that appears in a view already filled; the ground, the density that changes,
 * the restart, the same particles for the same calls, the refusals and no allocation (REQ-PART-010, ADR-0510).
 */
final class PrecipitationTest
{
    /** Capacity of the emitters. */
    private static final int CAPACITY = 65536;
    /** Seconds of a step. */
    private static final double STEP = 1.0 / 60.0;
    /** Width of the view, in meters. */
    private static final double WIDTH = 16.0;
    /** Height of the view, in meters. */
    private static final double HEIGHT = 9.0;
    /** Density of the tests, in particles per square meter: enough for the counts of a cell to be steady. */
    private static final double DENSITY = 40.0;
    /**
     * Largest distance of the count of a cell to the one expected, as a part of it: over four times the deviation of a random
     * count.
     */
    private static final double TOLERANCE = 0.25;
    /** Columns and rows of cells of a view. */
    private static final int CELLS = 4;
    /** Seed of the random sources. */
    private static final long SEED = 7L;
    /** Factor of the hash of the values of the particles. */
    private static final long HASH = 31L;

    /**
     * Returns the definition of a rain that falls at {@code 14} m/s and leans in a second and a half.
     *
     * @return The definition.
     */
    private static ParticleDefinition rain()
    {
        return new ParticleDefinitionBuilder().direction(-90.0, 20.0)
                                              .speed(new ParticleRange(10.0, 14.0))
                                              .gravity(0.0, -9.8)
                                              .drag(0.7)
                                              .life(ParticleRange.of(100.0))
                                              .size(ParticleRange.of(0.125), ParticleRange.of(0.125))
                                              .build();
    }

    /**
     * Returns the definition of a snow that falls at {@code 1} m/s and follows the wind.
     *
     * @return The definition.
     */
    private static ParticleDefinition snow()
    {
        return new ParticleDefinitionBuilder().speed(new ParticleRange(0.0, 0.5))
                                              .gravity(0.0, -9.8)
                                              .drag(9.8)
                                              .life(ParticleRange.of(100.0))
                                              .build();
    }

    /** The backend: texture store and recorder. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(320, 180, CAPACITY);
    /** The entry read. */
    private final RenderCommand command = new RenderCommand();
    /** The emitter of the test. */
    private ParticleEmitter emitter;
    /** The precipitation. */
    private Precipitation fall;

    /**
     * Creates the test, with a rain.
     */
    PrecipitationTest()
    {
        super();

        use(rain());
    }

    /**
     * Creates an emitter.
     *
     * @param definition The definition.
     * @return The emitter.
     */
    private ParticleEmitter create(ParticleDefinition definition)
    {
        return new ParticleEmitter(definition, CAPACITY, new RandomSource(SEED), backend);
    }

    /**
     * Uses a precipitation of a definition, at the density of the tests.
     *
     * @param definition The definition.
     */
    private void use(ParticleDefinition definition)
    {
        clean();
        emitter = create(definition);
        fall = new Precipitation(emitter);
        fall.setDensity(DENSITY);
    }

    /**
     * Closes the emitter.
     */
    @AfterEach
    void clean()
    {
        if (emitter != null)
        {
            emitter.close();
        }
    }

    /**
     * Counts the particles by cell of a view, as the last update left them.
     *
     * @param left The left edge of the view, in meters.
     * @param bottom The bottom edge, in meters.
     * @param width The width, in meters.
     * @param height The height, in meters.
     * @return The counts, row by row from the bottom.
     */
    private int[] count(double left, double bottom, double width, double height)
    {
        final int[] cells = new int[CELLS * CELLS];
        commands.clear();
        emitter.render(commands, 1.0, 0.0, 0.0, 1.0);
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            final int column = (int) Math.floor((command.getX() - left) / width * CELLS);
            final int row = (int) Math.floor((-command.getY() - bottom) / height * CELLS);
            if (column >= 0 && column < CELLS && row >= 0 && row < CELLS)
            {
                cells[row * CELLS + column]++;
            }
        }
        return cells;
    }

    /**
     * Checks that every cell of a view has the density of the tests.
     *
     * @param left The left edge of the view, in meters.
     * @param bottom The bottom edge, in meters.
     * @param width The width, in meters.
     * @param height The height, in meters.
     */
    private void assertFilled(double left, double bottom, double width, double height)
    {
        final double expected = DENSITY * width * height / (CELLS * CELLS);
        final int[] cells = count(left, bottom, width, height);
        for (int i = 0; i < cells.length; i++)
        {
            final int cell = i;
            assertEquals(expected, cells[i], expected * TOLERANCE, () -> "Cell " + cell);
        }
    }

    /**
     * Counts the particles in the view of the tests at the origin.
     *
     * @return The count.
     */
    private int countAll()
    {
        int sum = 0;
        for (final int cell : count(0.0, 0.0, WIDTH, HEIGHT))
        {
            sum += cell;
        }
        return sum;
    }

    /**
     * Updates over the view of the tests at the origin.
     *
     * @param steps The number of steps.
     */
    private void run(int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            fall.update(STEP, 0.0, 0.0, WIDTH, HEIGHT);
        }
    }

    /**
     * The first update fills the whole view; it stays so, at the same density by area whatever the size of the view.
     *
     * @param zoom The zoom of the view.
     */
    @ParameterizedTest
    @ValueSource(doubles = {1.0, 0.5})
    void testDensityByZoom(double zoom)
    {
        final double width = WIDTH / zoom;
        final double height = HEIGHT / zoom;
        assertEquals(DENSITY, fall.getDensity());
        double sum = 0.0;
        for (int i = 0; i < 240; i++)
        {
            fall.update(STEP, -5.0, 3.0, width, height);
            if (i % 40 == 0)
            {
                assertFilled(-5.0, 3.0, width, height);
            }
            for (final int cell : count(-5.0, 3.0, width, height))
            {
                sum += cell;
            }
        }
        assertEquals(DENSITY, sum / 240.0 / width / height, DENSITY * 0.03);
        assertEquals(0L, emitter.getDropped());
    }

    /**
     * The view stays filled under a wind that blows from either side, starts, turns and stops at once, for heavy drops
     * and light flakes, whatever the height of the view the flakes cross.
     *
     * @param light {@code true} for the flakes, {@code false} for the drops.
     * @param wind The horizontal wind of the gust, in meters per second.
     */
    @ParameterizedTest
    @CsvSource({"false, 9.0", "false, -9.0", "true, 6.0", "true, -6.0"})
    void testGusts(boolean light, double wind)
    {
        use(light ? snow() : rain());
        for (int i = 0; i < 360; i++)
        {
            final double blow = switch (i / 90)
            {
                case 1 -> wind;
                case 2 -> -wind;
                default -> 0.0;
            };
            emitter.setWind(blow, 0.0);
            fall.update(STEP, 0.0, 0.0, WIDTH, HEIGHT);
            if (i % 10 == 0)
            {
                assertFilled(0.0, 0.0, WIDTH, HEIGHT);
            }
        }
    }

    /**
     * The drops lean with the wind from their birth: the first ones have the velocity of the wind and of the fall.
     */
    @Test
    void testSlant()
    {
        use(new ParticleDefinitionBuilder().direction(-90.0, 0.0)
                                           .speed(ParticleRange.of(3.0))
                                           .gravity(0.0, -9.8)
                                           .drag(0.7)
                                           .life(ParticleRange.of(100.0))
                                           .build());
        emitter.setWind(5.0, 1.0);
        fall.update(STEP, 0.0, 0.0, WIDTH, HEIGHT);
        commands.clear();
        emitter.render(commands, 1.0, 0.0, 0.0, 1.0);
        commands.readEntry(0, command);
        final double x = command.getX();
        final double y = -command.getY();
        emitter.update(0.5);
        commands.clear();
        emitter.render(commands, 1.0, 0.0, 0.0, 1.0);
        commands.readEntry(0, command);

        assertEquals(2.5, command.getX() - x, 1.0E-3);
        assertEquals(-6.5, -command.getY() - y, 1.0E-3);
    }

    /**
     * Without drag, the fall is the mean velocity of the definition, the spread included, and the view is filled.
     *
     * @param spread The spread of the direction, in degrees.
     */
    @ParameterizedTest
    @ValueSource(doubles = {0.0, 30.0})
    void testWithoutDrag(double spread)
    {
        use(new ParticleDefinitionBuilder().direction(-60.0, spread)
                                           .speed(new ParticleRange(9.0, 11.0))
                                           .life(ParticleRange.of(100.0))
                                           .build());
        emitter.setWind(50.0, 50.0);
        for (int i = 0; i < 240; i++)
        {
            fall.update(STEP, 0.0, 0.0, WIDTH, HEIGHT);
            if (i % 40 == 0)
            {
                assertFilled(0.0, 0.0, WIDTH, HEIGHT);
            }
        }
    }

    /**
     * While the view moves on both axes, comes back and grows, it stays filled, and no particle appears where the view
     * of the step before showed something.
     *
     * @param light {@code true} for the flakes, {@code false} for the drops.
     */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void testMovingView(boolean light)
    {
        use(light ? snow() : rain());
        emitter.setWind(2.0, 0.0);
        double left = 0.0;
        double bottom = 0.0;
        double width = WIDTH;
        for (int i = 0; i < 480; i++)
        {
            final double height = width * HEIGHT / WIDTH;
            fall.update(STEP, left, bottom, width, height);
            if (i % 20 == 0)
            {
                assertFilled(left, bottom, width, height);
            }
            final double nextWidth = Math.clamp(width + (i % 240 < 120 ? 0.1 : -0.1), WIDTH, 2.0 * WIDTH);
            final double nextLeft = left + (i % 160 < 80 ? 0.3 : -0.4);
            final double nextBottom = bottom + (i % 120 < 60 ? 0.2 : -0.35);
            fall.update(STEP, nextLeft, nextBottom, nextWidth, nextWidth * HEIGHT / WIDTH);
            assertNoBirth(left, bottom, width, height);
            left = nextLeft;
            bottom = nextBottom;
            width = nextWidth;
        }
    }

    /**
     * Checks that no particle born in the last update, whose two places are the same, shows in a view.
     *
     * @param left The left edge of the view, in meters.
     * @param bottom The bottom edge, in meters.
     * @param width The width, in meters.
     * @param height The height, in meters.
     */
    private void assertNoBirth(double left, double bottom, double width, double height)
    {
        final double reach = emitter.getReach() - 1.0E-4;
        commands.clear();
        emitter.render(commands, 1.0, 0.0, 0.0, 0.0);
        final int alive = commands.size();
        emitter.render(commands, 1.0, 0.0, 0.0, 1.0);
        for (int i = 0; i < alive; i++)
        {
            commands.readEntry(i, command);
            final float x = command.getX();
            final float y = command.getY();
            commands.readEntry(alive + i, command);
            final boolean born = Float.compare(x, command.getX()) == 0 && Float.compare(y, command.getY()) == 0;
            final boolean inWidth = x > left - reach && x < left + width + reach;
            final boolean inHeight = -y > bottom - reach && -y < bottom + height + reach;
            assertTrue(!born || !(inWidth && inHeight), "Born in the view");
        }
    }

    /**
     * A view that jumps is filled at once, as one that moves while the game is paused.
     */
    @Test
    void testJumpAndPause()
    {
        run(10);
        fall.update(STEP, 500.0, -200.0, WIDTH, HEIGHT);
        assertFilled(500.0, -200.0, WIDTH, HEIGHT);

        fall.update(0.0, 504.0, -202.0, WIDTH, HEIGHT);
        assertFilled(504.0, -202.0, WIDTH, HEIGHT);
        final int count = emitter.getCount();
        for (int i = 0; i < 10; i++)
        {
            fall.update(0.0, 504.0, -202.0, WIDTH, HEIGHT);
        }
        assertTrue(emitter.getCount() <= count);
        assertFilled(504.0, -202.0, WIDTH, HEIGHT);
    }

    /**
     * Nothing is thrown under the ground; the drops land on it all along the view, as many as fall there.
     */
    @Test
    void testGround()
    {
        emitter.setGround(4.5);
        run(1);
        final int[] cells = count(0.0, 0.0, WIDTH, HEIGHT);
        for (int i = 0; i < cells.length; i++)
        {
            assertEquals(i < cells.length / 2, cells[i] == 0);
        }
        int landings = 0;
        int left = 0;
        for (int i = 0; i < 120; i++)
        {
            run(1);
            for (int j = 0; j < emitter.getLandingCount(); j++)
            {
                final double x = emitter.getLandingX(j);
                landings += x >= 0.0 && x < WIDTH ? 1 : 0;
                left += x >= 0.0 && x < WIDTH / 2.0 ? 1 : 0;
            }
        }
        final double expected = DENSITY * WIDTH * 14.0 * 2.0;
        assertEquals(expected, landings, expected * 0.05);
        assertEquals(expected / 2.0, left, expected * 0.05);
    }

    /**
     * On a ground with a depth, nothing is born under the height it lands on, so that the first step makes no more
     * particles land than the others; they land uniformly across the band, as many as fall there, and the band fills as
     * they do: whole at its highest height, empty at its lowest.
     */
    @Test
    void testGroundWithDepth()
    {
        final double low = 2.25;
        final double high = 4.5;
        emitter.setGround(low, high);
        emitter.setWind(5.0, 0.0);
        run(1);
        assertBand(low, high);
        run(1);
        final double step = DENSITY * (WIDTH + 1.0) * 14.0 * STEP;
        assertTrue(emitter.getLandingCount() < step * 1.5, () -> "First landings: " + emitter.getLandingCount());

        final int[] rows = new int[CELLS];
        int landings = 0;
        for (int i = 0; i < 120; i++)
        {
            run(1);
            for (int j = 0; j < emitter.getLandingCount(); j++)
            {
                final double x = emitter.getLandingX(j);
                if (x >= 0.0 && x < WIDTH)
                {
                    rows[(int) ((emitter.getLandingY(j) - low) / (high - low) * CELLS)]++;
                    landings++;
                }
            }
        }
        final double expected = DENSITY * WIDTH * 14.0 * 2.0;
        assertEquals(expected, landings, expected * 0.05);
        for (final int row : rows)
        {
            assertEquals(expected / CELLS, row, expected / CELLS * 0.1);
        }
        assertBand(low, high);
    }

    /**
     * Checks a view cut in four rows by a ground between the first and the second row, from the bottom: empty under it,
     * half full across it, full above.
     *
     * @param low The lowest height of the ground, in meters.
     * @param high The highest height of the ground, in meters.
     */
    private void assertBand(double low, double high)
    {
        assertEquals(HEIGHT / CELLS, low);
        assertEquals(HEIGHT / CELLS * 2.0, high);
        final int[] cells = count(0.0, 0.0, WIDTH, HEIGHT);
        final double full = DENSITY * WIDTH * HEIGHT / CELLS;
        final double[] parts =
        {
            0.0, 0.5, 1.0, 1.0
        };
        for (int row = 0; row < CELLS; row++)
        {
            int sum = 0;
            for (int column = 0; column < CELLS; column++)
            {
                sum += cells[row * CELLS + column];
            }
            assertEquals(full * parts[row], sum, full * 0.1);
        }
    }

    /**
     * A view under the ground holds nothing, and is filled at once when it comes back over it.
     */
    @Test
    void testViewUnderGround()
    {
        emitter.setGround(50.0);
        run(5);
        assertEquals(0, emitter.getCount());

        emitter.setGround(ParticleEmitter.NO_GROUND);
        run(1);
        assertFilled(0.0, 0.0, WIDTH, HEIGHT);
    }

    /**
     * A shower that starts comes from above, and one that stops ends from above, without a particle removed in the
     * view.
     */
    @Test
    void testDensityChanges()
    {
        fall.setDensity(0.0);
        run(10);
        assertEquals(0, emitter.getCount());

        fall.setDensity(DENSITY);
        run(20);
        final int[] cells = count(0.0, 0.0, WIDTH, HEIGHT);
        assertEquals(0, cells[0]);
        assertTrue(cells[cells.length - 1] > 0);
        run(60);
        assertFilled(0.0, 0.0, WIDTH, HEIGHT);

        fall.setDensity(0.0);
        run(20);
        final int[] last = count(0.0, 0.0, WIDTH, HEIGHT);
        assertEquals(0, last[last.length - 1]);
        assertTrue(last[0] > 0);
        run(60);
        assertEquals(0, countAll());
    }

    /**
     * A restart removes everything, and the next update fills the view with drops that lean with the wind of the time.
     */
    @Test
    void testClear()
    {
        run(30);
        fall.clear();
        assertEquals(0, emitter.getCount());

        emitter.setWind(6.0, 0.0);
        run(1);
        assertFilled(0.0, 0.0, WIDTH, HEIGHT);
        assertEquals(6.0, emitter.getVelocityX(), 1.0E-9);
    }

    /**
     * What the emitter has no room for is dropped, and the precipitation goes on.
     */
    @Test
    void testFull()
    {
        clean();
        emitter = new ParticleEmitter(rain(), 100, new RandomSource(SEED), backend);
        fall = new Precipitation(emitter);
        fall.setDensity(DENSITY);
        run(60);
        assertEquals(100, emitter.getCount());
        assertTrue(emitter.getDropped() > 0L);
    }

    /**
     * The same seed and the same calls give the same particles.
     */
    @Test
    void testDeterminism()
    {
        try (ParticleEmitter other = create(rain()))
        {
            final Precipitation twin = new Precipitation(other);
            twin.setDensity(DENSITY);
            for (int i = 0; i < 100; i++)
            {
                emitter.setWind(i % 9, 0.0);
                other.setWind(i % 9, 0.0);
                fall.update(STEP, i * 0.1, 0.0, WIDTH, HEIGHT);
                twin.update(STEP, i * 0.1, 0.0, WIDTH, HEIGHT);
            }
            emitter.render(commands, 1.0, 0.0, 0.0, 1.0);
            final int count = commands.size();
            other.render(commands, 1.0, 0.0, 0.0, 1.0);
            assertEquals(2 * count, commands.size());
            final RenderCommand second = new RenderCommand();
            for (int i = 0; i < count; i++)
            {
                commands.readEntry(i, command);
                commands.readEntry(count + i, second);
                assertEquals(command.getX(), second.getX());
                assertEquals(command.getY(), second.getY());
            }
        }
    }

    /**
     * Without a spread of the fall, the particles are the same, to the last bit, as those of a precipitation that has
     * no such setting: the numbers of a seed do not depend on it.
     */
    @Test
    void testWithoutSpread()
    {
        use(rain());
        emitter.setGround(0.5, 1.5);
        final long[] hash = new long[1];
        for (int i = 0; i < 120; i++)
        {
            emitter.setWind(i % 9, 0.0);
            fall.update(STEP, i * 0.1, 0.0, WIDTH, HEIGHT);
        }
        emitter.render(commands, 1.0, 0.0, 0.0, 1.0, (buffer, source, index, x, y) ->
        {
            hash[0] = hash[0] * HASH + Double.doubleToLongBits(x);
            hash[0] = hash[0] * HASH + Double.doubleToLongBits(y);
            hash[0] = hash[0] * HASH + Double.doubleToLongBits(source.getParticles().getVelocityY(index));
        });
        assertEquals(5500, emitter.getCount());
        assertEquals(-1446359472304792086L, hash[0]);
    }

    /**
     * Checks that a call is refused for its argument.
     *
     * @param call The call.
     */
    private static void assertRefused(Executable call)
    {
        assertThrows(IllegalArgumentException.class, call);
    }

    /**
     * A value outside its range is refused and changes nothing; a closed emitter is refused.
     */
    @Test
    void testRefusals()
    {
        assertRefused(() -> new Precipitation(null));
        assertRefused(() -> fall.setDensity(-1.0));
        assertRefused(() -> fall.setDensity(Double.POSITIVE_INFINITY));
        assertRefused(() -> fall.update(-1.0, 0.0, 0.0, 1.0, 1.0));
        assertRefused(() -> fall.update(1.0, Double.NaN, 0.0, 1.0, 1.0));
        assertRefused(() -> fall.update(1.0, 0.0, Double.NaN, 1.0, 1.0));
        assertRefused(() -> fall.update(1.0, 0.0, 0.0, 0.0, 1.0));
        assertRefused(() -> fall.update(1.0, 0.0, 0.0, 1.0, -1.0));
        assertEquals(DENSITY, fall.getDensity());
        assertEquals(0, emitter.getCount());

        emitter.close();
        assertThrows(IllegalStateException.class, () -> fall.update(1.0, 0.0, 0.0, 1.0, 1.0));
        assertThrows(IllegalStateException.class, fall::clear);
    }

    /**
     * Updates over a view that moves and grows, under a wind that changes, and drawing allocate nothing.
     */
    @Test
    void testNoAllocation()
    {
        run(1);
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 60; i++)
            {
                emitter.setWind(i % 11, 0.0);
                emitter.setGround(0.5, i % 2 + 0.5);
                fall.setDensity(i % 5);
                fall.update(STEP, i % 13, i % 3, WIDTH + i % 7, HEIGHT);
                commands.clear();
                emitter.render(commands, 16.0, 0.0, 0.0, 0.5);
            }
        }, 1024L);
        assertTrue(allocated < 1024L, () -> "Allocated bytes: " + allocated);
    }
}
