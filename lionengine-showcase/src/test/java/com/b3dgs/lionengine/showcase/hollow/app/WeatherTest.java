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
package com.b3dgs.lionengine.showcase.hollow.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.showcase.hollow.Events;

/**
 * Tests of the weather: a still weather that stays clear and silent, and a changing one that passes through the rain,
 * the storm and the wind, tells their sounds and moves its leaves (REQ-DOC-001, ADR-0188).
 */
final class WeatherTest
{
    /** One update step at 60 steps per second, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps in ten minutes. */
    private static final int TEN_MINUTES = 10 * 60 * 60;
    /** Seed of the weather. */
    private static final long SEED = 11L;
    /** Hash of ten minutes of the weather of the seed. */
    private static final long SEQUENCE = -2897659183085317324L;
    /** Tolerance of the values. */
    private static final double DELTA = 1.0e-9;

    /** The weather. */
    private final Weather weather = new Weather();

    /**
     * Creates the test.
     */
    WeatherTest()
    {
        super();
    }

    /**
     * A still weather is clear and silent whatever the time: no rain, no wind, no drop, no leaf, no event, no time.
     */
    @Test
    void testStill()
    {
        weather.reset(SEED, false);

        for (int i = 0; i < TEN_MINUTES / 4; i++)
        {
            assertEquals(0, weather.update(STEP));
        }

        assertEquals(0.0, weather.getRain(), DELTA);
        assertEquals(0.0, weather.getWind(), DELTA);
        assertEquals(0.0, weather.getFlash(), DELTA);
        assertEquals(0, weather.getDropCount());
        assertEquals(0, weather.getLeafCount());
        assertEquals(0.0, weather.getTime(), DELTA);
    }

    /**
     * A changing weather starts under a clear sky with a light wind, and its leaves show while its drops do not.
     */
    @Test
    void testStart()
    {
        weather.reset(SEED, true);

        assertEquals(0.0, weather.getRain(), DELTA);
        assertEquals(0.0, weather.getFlash(), DELTA);
        assertEquals(0, weather.getDropCount());
        assertTrue(weather.getWind() > 0.0);
        assertTrue(weather.getLeafCount() > 0);
        assertTrue(weather.getLeafCount() <= Weather.LEAVES);
        for (int i = 0; i < Weather.LEAVES; i++)
        {
            assertInSquare(weather.getLeafX(i), weather.getLeafY(i));
        }
    }

    /**
     * The first seconds are clear: nothing falls and nothing is heard before the weather first changes.
     */
    @Test
    void testFirstSeconds()
    {
        weather.reset(SEED, true);

        for (int i = 0; i < 4 * 60; i++)
        {
            assertEquals(0, weather.update(STEP));
            assertEquals(0.0, weather.getRain(), DELTA);
        }
        assertEquals(4.0, weather.getTime(), 1.0e-6);
    }

    /**
     * Over ten minutes the weather goes through the rain, the storm and the wind: the rain and the wind stay in range,
     * every sound is heard, a lightning is bright and fades, and the leaves stay in the square.
     */
    @Test
    void testChanging()
    {
        weather.reset(SEED, true);
        int seen = 0;
        double maxRain = 0.0;
        double maxWind = 0.0;
        boolean fading = false;
        boolean bright = false;
        double before = 0.0;
        for (int i = 0; i < TEN_MINUTES; i++)
        {
            final int events = weather.update(STEP);
            seen |= events;
            maxRain = Math.max(maxRain, weather.getRain());
            maxWind = Math.max(maxWind, weather.getWind());
            assertTrue(weather.getRain() >= 0.0 && weather.getRain() <= 1.0);
            assertTrue(weather.getWind() >= 0.0 && weather.getWind() <= 1.0);
            assertTrue(weather.getFlash() >= 0.0 && weather.getFlash() <= 1.0);
            assertTrue(weather.getDropCount() <= Weather.DROPS);
            assertTrue(weather.getLeafCount() <= Weather.LEAVES);
            if (weather.getFlash() >= 1.0 - DELTA)
            {
                bright = true;
            }
            if (before > 0.0 && weather.getFlash() < before)
            {
                fading = true;
            }
            before = weather.getFlash();
            if (i % 600 == 0)
            {
                inSquare();
            }
        }

        assertEquals(Events.RAIN, seen & Events.RAIN);
        assertEquals(Events.WIND, seen & Events.WIND);
        assertEquals(Events.THUNDER, seen & Events.THUNDER);
        assertTrue(maxRain > 0.9);
        assertTrue(maxWind > 0.9);
        assertTrue(bright);
        assertTrue(fading);
        assertEquals(TEN_MINUTES * STEP, weather.getTime(), 1.0e-3);
    }

    /**
     * A thunder follows a lightning: the sky is white when the lightning strikes and has faded by the time the thunder
     * is heard, and the flash is gone a second after.
     */
    @Test
    void testThunder()
    {
        weather.reset(SEED, true);
        int thunders = 0;
        boolean checked = false;
        double lastFlash = 0.0;
        for (int i = 0; i < TEN_MINUTES && !checked; i++)
        {
            final int events = weather.update(STEP);
            if ((events & Events.THUNDER) != 0)
            {
                thunders++;
                checked = true;
                lastFlash = weather.getFlash();
            }
        }

        assertEquals(1, thunders);
        assertTrue(lastFlash < 1.0);
        for (int i = 0; i < 60 && weather.getFlash() > 0.0; i++)
        {
            weather.update(STEP);
        }
        assertEquals(0.0, weather.getFlash(), DELTA);
    }

    /**
     * The rain is heard only while it asks for drops, at least {@link Weather#HEARD_DROPS} of them: its sound is told
     * then only, at the volume of the rain, and the volume is none with fewer drops, as the rain eases in and out.
     */
    @Test
    void testRainHeard()
    {
        weather.reset(SEED, true);
        boolean loud = false;
        boolean quiet = false;
        for (int i = 0; i < TEN_MINUTES; i++)
        {
            final int events = weather.update(STEP);
            final boolean drawn = weather.getDropCount() >= Weather.HEARD_DROPS;
            if ((events & Events.RAIN) != 0)
            {
                assertTrue(drawn, "Step " + i);
            }
            if (drawn)
            {
                assertEquals(weather.getRain(), weather.getRainVolume(), DELTA);
                loud = true;
            }
            else
            {
                assertEquals(0.0, weather.getRainVolume(), DELTA);
                quiet |= weather.getRain() > 0.0;
            }
        }

        assertTrue(loud);
        assertTrue(quiet);
    }

    /**
     * Under a still weather the rain is never heard.
     */
    @Test
    void testRainStill()
    {
        weather.reset(SEED, false);

        for (int i = 0; i < TEN_MINUTES / 4; i++)
        {
            weather.update(STEP);
            assertEquals(0.0, weather.getRainVolume(), DELTA);
        }
    }

    /**
     * The same seed gives the same sounds at the same steps, and another seed gives another weather.
     */
    @Test
    void testSeed()
    {
        final List<Integer> first = events(SEED);
        final List<Integer> again = events(SEED);
        final List<Integer> other = events(SEED + 1L);

        assertEquals(first, again);
        assertNotEquals(first, other);
    }

    /**
     * The weather of a seed is a fixed sequence: the sounds, the rain, the wind and the lightnings of each step of ten
     * minutes, and the places where the leaves start, whatever draws the rain (its drops have a random source of their
     * own, see {@link Rain}).
     */
    @Test
    void testSequence()
    {
        weather.reset(SEED, true);
        long hash = 0L;
        for (int i = 0; i < Weather.LEAVES; i++)
        {
            hash = mix(mix(hash, weather.getLeafX(i)), weather.getLeafY(i));
        }
        for (int i = 0; i < TEN_MINUTES; i++)
        {
            hash = mix(hash, weather.update(STEP));
            hash = mix(mix(mix(hash, weather.getRain()), weather.getWind()), weather.getFlash());
            hash = mix(hash, weather.getRainVolume());
        }

        assertEquals(SEQUENCE, hash);
    }

    /**
     * The leaves drift: they move between two steps.
     */
    @Test
    void testMove()
    {
        weather.reset(SEED, true);
        final double leafY = weather.getLeafY(0);

        weather.update(STEP);

        assertNotEquals(leafY, weather.getLeafY(0), DELTA);
    }

    /**
     * Resetting a weather in the middle of a storm clears the rain, the flash and the time.
     */
    @Test
    void testReset()
    {
        weather.reset(SEED, true);
        for (int i = 0; i < TEN_MINUTES / 4; i++)
        {
            weather.update(STEP);
        }

        weather.reset(SEED, true);

        assertEquals(0.0, weather.getRain(), DELTA);
        assertEquals(0.0, weather.getFlash(), DELTA);
        assertEquals(0.0, weather.getTime(), DELTA);
    }

    /**
     * Adds a value to a hash of a sequence.
     *
     * @param hash The hash.
     * @param value The value.
     * @return The hash with the value.
     */
    private static long mix(long hash, double value)
    {
        return RandomSource.mix64(hash ^ Double.doubleToLongBits(value));
    }

    /**
     * Records the events of ten minutes of a weather.
     *
     * @param seed The seed.
     * @return The events of each step.
     */
    private List<Integer> events(long seed)
    {
        final Weather other = new Weather();
        other.reset(seed, true);
        final List<Integer> events = new ArrayList<>();
        for (int i = 0; i < TEN_MINUTES; i++)
        {
            events.add(other.update(STEP));
        }
        return events;
    }

    /**
     * Checks that every leaf is in the square.
     */
    private void inSquare()
    {
        for (int i = 0; i < Weather.LEAVES; i++)
        {
            assertInSquare(weather.getLeafX(i), weather.getLeafY(i));
        }
    }

    /**
     * Checks that a point is in the square, from zero included to one excluded.
     *
     * @param x The horizontal coordinate.
     * @param y The vertical coordinate.
     */
    private static void assertInSquare(double x, double y)
    {
        assertTrue(x >= 0.0 && x < 1.0, "x " + x);
        assertTrue(y >= 0.0 && y < 1.0, "y " + y);
    }
}
