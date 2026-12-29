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
package com.b3dgs.lionengine.showcase.ridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests of the flight of the shots: their range, the wind, the water, the sides of the map and the cart that shoots.
 */
final class ShotTest
{
    /** The data. */
    private Fixtures fixtures;
    /** The match, on a flat ground, its first cart aiming at 2 m from the left. */
    private Match match;

    /**
     * Starts the match.
     */
    @BeforeEach
    void before()
    {
        fixtures = new Fixtures();
        match = fixtures.startFlat();
    }

    /**
     * Closes the data.
     */
    @AfterEach
    void after()
    {
        fixtures.close();
    }

    /**
     * Shoots from the first cart, alone on the flat ground of a new match, and returns where the shot bursts.
     *
     * @param crop The crop.
     * @param power The power, at 45 degrees.
     * @param wind The wind.
     * @return The horizontal place of the blast, in meters.
     */
    private double land(Crop crop, double power, int wind)
    {
        match = fixtures.startFlat();
        for (int i = 1; i < Tuning.CARTS; i++)
        {
            match.getField().getCarts().lose(match.getCart(i), true);
        }
        Fixtures.setWind(match, wind);
        fixtures.shoot(match, crop, 45.0, power);
        return match.getEvents().getX(fixtures.await(match, EventKind.BLAST));
    }

    /**
     * Test that an apple at 45 degrees lands within a meter of the range of its speed from the muzzle to the ground.
     *
     * @param power The power: a full one flies over the whole map.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0.6, 0.8, 0.9
    })
    void testRange(double power)
    {
        final double part = Math.sqrt(0.5) * power * 20.0;
        final double muzzle = Math.sqrt(0.5) * Tuning.BARREL;
        final double height = Tuning.CART_HEIGHT / 2.0 + Tuning.PIVOT + muzzle - Tuning.SHOT_RADIUS;
        final double time = (part + Math.sqrt(part * part + 2.0 * 9.81 * height)) / 9.81;

        assertEquals(2.0 + muzzle + part * time, land(Crop.APPLE, power, 0), 1.0);
    }

    /**
     * Test that the wind moves the landing its way, and a pumpkin of the same speed less than an apple, by its factor.
     */
    @Test
    void testWind()
    {
        final double calm = land(Crop.APPLE, 0.6, 0);
        final double right = land(Crop.APPLE, 0.6, 8) - calm;
        final double left = land(Crop.APPLE, 0.6, -8) - calm;
        final double heavy = land(Crop.PUMPKIN, 0.8, 8) - land(Crop.PUMPKIN, 0.8, 0);

        assertTrue(right > 2.0, "Right " + right);
        assertTrue(left < -2.0, "Left " + left);
        assertEquals(right * 0.4, heavy, 0.3);
    }

    /**
     * Test that a shot that falls in the water ends with a splash at its surface, without a blast.
     */
    @Test
    void testSplash()
    {
        Fixtures.level(match, 60, 90, 1.0);
        final int cells = Fixtures.countCells(match);
        fixtures.shoot(match, Crop.APPLE, 45.0, 0.6);
        final int splash = fixtures.await(match, EventKind.SPLASH);

        assertEquals(Tuning.WATER_REST, match.getEvents().getY(splash));
        assertEquals(Crop.APPLE, match.getEvents().getCrop(splash));
        assertEquals(20.0, match.getEvents().getX(splash), 3.0);
        assertEquals(0, match.getFlyingCount());
        assertEquals(-1, Fixtures.find(match, EventKind.BLAST));
        assertEquals(cells, Fixtures.countCells(match));
    }

    /**
     * Test that a shot beyond a side of the map is lost, without any event.
     */
    @Test
    void testSides()
    {
        fixtures.shoot(match, Crop.APPLE, 170.0, 1.0);

        assertEquals(1, match.getFlyingCount());
        assertEquals(0, Fixtures.find(match, EventKind.FIRE));
        int events = 0;
        while (match.getPhase() == Phase.FLIGHT)
        {
            fixtures.step(match);
            events += match.getEvents().getCount();
        }
        assertEquals(0, events);
        assertEquals(0, match.getFlyingCount());
        assertEquals(6, match.getField().getSite().space().getWorld().getObjectCount());
    }

    /**
     * Test that a shot does not hit the cart that fired it at the muzzle, but does when it falls back on it.
     */
    @Test
    void testOwner()
    {
        fixtures.shoot(match, Crop.APPLE, 90.0, 0.3);
        fixtures.play(match, 30);

        assertEquals(1, match.getFlyingCount());
        assertEquals(-1, Fixtures.find(match, EventKind.BLAST));
        final Flying shot = match.getFlying(0);
        assertEquals(Crop.APPLE, shot.getCrop());
        assertFalse(shot.isBerry());
        assertFalse(shot.isBoring());
        assertEquals(2.0, shot.getX(0.5), 0.01);
        assertTrue(shot.getY(1.0) > 6.5);
        assertEquals(90.0, shot.getAngle(), 0.01);
        fixtures.await(match, EventKind.BLAST);
        assertEquals(62.0F, (float) match.getCart(0).getHealth(), 1.0F);
    }

    /**
     * Test that a shot hits a cart on its way, at its box.
     */
    @Test
    void testCartHit()
    {
        match.getCart(1).put(8.0, 5.0);
        fixtures.shoot(match, Crop.APPLE, 0.0, 1.0);
        final int blast = fixtures.await(match, EventKind.BLAST);

        assertEquals(7.4, match.getEvents().getX(blast), 0.1);
        assertEquals(1, match.getEvents().getCart(Fixtures.find(match, EventKind.HURT)));
        assertEquals(62.0F, (float) match.getCart(1).getHealth(), 1.0F);
        assertEquals(Tuning.HEALTH, match.getCart(0).getHealth());
    }

    /**
     * Test that a barrel in the ground shoots into it at once.
     */
    @Test
    void testBlockedBarrel()
    {
        Fixtures.level(match, 11, 20, 8.0);
        fixtures.shoot(match, Crop.APPLE, 0.0, 1.0);
        final int blast = Fixtures.find(match, EventKind.BLAST);

        assertEquals(2.65, match.getEvents().getX(blast), 0.06);
        assertTrue(match.getCart(0).getHealth() < Tuning.HEALTH);
        assertEquals(0, match.getFlyingCount());
    }
}
