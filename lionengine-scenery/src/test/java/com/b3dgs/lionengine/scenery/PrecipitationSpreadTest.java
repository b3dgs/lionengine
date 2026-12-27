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
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the spread of the fall of a {@link Precipitation}: the speeds in its range and tied to the size, with a drag
 * or not and under a wind, the same density for the slow and the fast particles everywhere in a view that stands or
 * moves, no birth in a view already filled, the refusals and no allocation (REQ-PART-010).
 */
final class PrecipitationSpreadTest
{
    /** Capacity of the emitters. */
    private static final int CAPACITY = 65536;
    /** Seconds of a step. */
    private static final double STEP = 1.0 / 60.0;
    /** Width of the view, in meters. */
    private static final double WIDTH = 16.0;
    /** Height of the view, in meters. */
    private static final double HEIGHT = 9.0;
    /** Density of the tests, in particles per square meter. */
    private static final double DENSITY = 120.0;
    /** Rows of cells of a view. */
    private static final int ROWS = 3;
    /** Classes of size. */
    private static final int SIZES = 3;
    /** Smallest size, in meters. */
    private static final double SMALL = 0.1;
    /** Largest size, in meters. */
    private static final double LARGE = 0.3;
    /** Spread of the tests. */
    private static final double SPREAD = 0.2;
    /** Speed of the fall, in meters per second. */
    private static final double FALL = 14.0;
    /** Tolerance of a speed. */
    private static final double EPSILON = 1.0E-9;

    /**
     * Returns a builder of a rain of several sizes that falls straight at {@value #FALL} m/s.
     *
     * @param drag The drag, per second; {@code 0} for a fall by the speed of the definition alone.
     * @return The definition.
     */
    private static ParticleDefinition rain(double drag)
    {
        return new ParticleDefinitionBuilder().direction(-90.0, 0.0)
                                              .speed(ParticleRange.of(FALL))
                                              .gravity(0.0, -FALL * drag)
                                              .drag(drag)
                                              .life(ParticleRange.of(100.0))
                                              .size(new ParticleRange(SMALL, LARGE), ParticleRange.of(SMALL))
                                              .build();
    }

    /** The commands, for the painter. */
    private final CommandBuffer commands = new CommandBuffer(320, 180, 1);
    /** The emitter. */
    private ParticleEmitter emitter;
    /** The precipitation. */
    private Precipitation fall;

    /**
     * Creates the test, with a rain of drag {@code 0.7}.
     */
    PrecipitationSpreadTest()
    {
        super();

        use(rain(0.7));
    }

    /**
     * Uses a precipitation of a definition, with the density and the spread of the tests.
     *
     * @param definition The definition.
     */
    private void use(ParticleDefinition definition)
    {
        clean();
        emitter = new ParticleEmitter(definition, CAPACITY, new RandomSource(7L), new RecordingBackend());
        fall = new Precipitation(emitter);
        fall.setDensity(DENSITY);
        fall.setFallSpread(SPREAD);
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
     * Checks that every row of a view holds the density for each class of size.
     *
     * @param left The left edge of the view, in meters.
     * @param bottom The bottom edge, in meters.
     */
    private void assertFilled(double left, double bottom)
    {
        final int[] cells = new int[ROWS * SIZES];
        emitter.render(commands, 1.0, 0.0, 0.0, 1.0, (buffer, source, index, x, y) ->
        {
            final int row = (int) Math.floor((-y - bottom) / HEIGHT * ROWS);
            final int size = (int) ((source.getParticles().getSize(index) - SMALL) / (LARGE - SMALL) * SIZES);
            if (row >= 0 && row < ROWS && x >= left && x < left + WIDTH)
            {
                cells[row * SIZES + size]++;
            }
        });
        final double expected = DENSITY * WIDTH * HEIGHT / ROWS / SIZES;
        for (int i = 0; i < cells.length; i++)
        {
            final int cell = i;
            assertEquals(expected, cells[i], expected * 0.12, () -> "Row and size " + cell);
        }
    }

    /**
     * The largest drops fall faster by the spread, the smallest slower, the others in proportion; the wind is the same
     * for all, from the first step and once it changed.
     *
     * @param drag The drag, per second, {@code 0} for a rain that ignores the wind.
     * @param wind The vertical wind, in meters per second.
     */
    @ParameterizedTest
    @CsvSource({"0.7, 0.0", "0.7, -3.0", "0.0, 0.0"})
    void testSpeeds(double drag, double wind)
    {
        use(rain(drag));
        assertEquals(SPREAD, fall.getFallSpread());
        double slowest = FALL * 2.0;
        double fastest = 0.0;
        emitter.setWind(0.0, wind);
        for (int step = 0; step < 90; step++)
        {
            fall.update(STEP, 0.0, 0.0, WIDTH, HEIGHT);
            for (int i = 0; i < emitter.getCount(); i += 50)
            {
                final double part = (emitter.getParticles().getSize(i) - SMALL) / (LARGE - SMALL) * 2.0 - 1.0;
                final double speed = wind - emitter.getParticles().getVelocityY(i);
                assertEquals(FALL * (1.0 + part * SPREAD), speed, EPSILON);
                slowest = Math.min(slowest, speed);
                fastest = Math.max(fastest, speed);
            }
        }
        assertEquals(FALL * (1.0 - SPREAD), slowest, 0.1);
        assertEquals(FALL * (1.0 + SPREAD), fastest, 0.1);
    }

    /**
     * Every size keeps the density in every row of the view, the top one too, under a gust, in a wind that holds up the
     * drops of the middle size, and in a view that moves up and down.
     *
     * @param gust The horizontal wind, in meters per second.
     * @param lift The vertical wind, in meters per second.
     * @param pan The move of the view, in meters per step, up then down.
     */
    @ParameterizedTest
    @CsvSource({"0.0, 0.0, 0.0", "9.0, 0.0, 0.0", "0.0, 14.0, 0.0", "-3.0, 0.0, 0.3"})
    void testDensityBySize(double gust, double lift, double pan)
    {
        double bottom = 0.0;
        for (int step = 0; step < 300; step++)
        {
            emitter.setWind(step < 60 ? 0.0 : gust, lift);
            fall.update(STEP, 0.0, bottom, WIDTH, HEIGHT);
            if (step % 20 == 0)
            {
                assertFilled(0.0, bottom);
            }
            bottom += step % 100 < 50 ? pan : -pan;
        }
        assertEquals(0L, emitter.getDropped());
    }

    /**
     * No drop, slow or fast, is born where the view already showed something.
     *
     * @param spread The spread of the fall.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0.2, 1.0
    })
    void testNoBirthInView(double spread)
    {
        fall.setFallSpread(spread);
        emitter.setWind(4.0, 0.0);
        final int[] born = new int[2];
        for (int step = 0; step < 120; step++)
        {
            fall.update(STEP, 0.0, 0.0, WIDTH, HEIGHT);
            final boolean first = step == 0;
            emitter.render(commands, 1.0, 0.0, 0.0, 1.0, (buffer, source, index, x, y) ->
            {
                final boolean inView = x >= 0.0 && x <= WIDTH && y <= 0.0 && y >= -HEIGHT;
                if (!first && source.getParticles().getShare(index) <= 0.0)
                {
                    born[inView ? 1 : 0]++;
                }
            });
        }
        assertTrue(born[0] > 0);
        assertEquals(0, born[1]);
    }

    /**
     * A share outside its range is refused and changes nothing; there is no spread by default.
     */
    @Test
    void testRefused()
    {
        assertThrows(IllegalArgumentException.class, () -> fall.setFallSpread(-0.1));
        assertThrows(IllegalArgumentException.class, () -> fall.setFallSpread(1.1));
        assertThrows(IllegalArgumentException.class, () -> fall.setFallSpread(Double.NaN));
        assertEquals(SPREAD, fall.getFallSpread());
        assertEquals(0.0, new Precipitation(emitter).getFallSpread());
    }

    /**
     * Updates with a spread that changes allocate nothing.
     */
    @Test
    void testNoAllocation()
    {
        fall.setDensity(5.0);
        fall.update(STEP, 0.0, 0.0, WIDTH, HEIGHT);
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 60; i++)
            {
                fall.setFallSpread(i % 5 * 0.1);
                emitter.setWind(i % 11, 0.0);
                fall.update(STEP, i % 13, i % 3, WIDTH, HEIGHT);
            }
        }, 1024L);
        assertTrue(allocated < 1024L, () -> "Allocated bytes: " + allocated);
    }
}
